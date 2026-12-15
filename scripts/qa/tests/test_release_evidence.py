import json
import os
from unittest.mock import patch
import tempfile
import unittest
import zipfile
from pathlib import Path
from release_evidence import CHECKS, digest, evaluate, template, safe_file, strict_json

class EvidenceTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(); self.addCleanup(self.tmp.cleanup)
        self.root=Path(self.tmp.name); self.apk=self.root/'test.apk'; self.make_apk(b'SYNTHETIC NOT APK')
        self.gate=self.root/'gate.json'; self.mpath=self.root/'evidence.json'
        self.g={'schema':1,'scope':'offline_source_gate','release_ready':False,'result':'STATIC_CHECKS_PASS','audit':{'sha256':'a'*64},'stage_status':{k:'STATIC_CHECKS_PASS' for k in ('preflight','android','security','performance')}}
        self.g['stage_status']['rehearsal']='NOT_APPLICABLE'; self.savegate()
        self.m=template(); self.m.update(apk_sha256=digest(self.apk),source_gate_sha256=digest(self.gate),source_snapshot_sha256='a'*64)
        for k in CHECKS:
            p=self.root/(k+'.txt'); p.write_text('Synthetic declaration '+k)
            self.m['checks'][k]={'status':'PASS','reviewer':'Synthetic reviewer','summary':'Not real testing','file':p.name,'sha256':digest(p)}
    def make_apk(self, content):
        with zipfile.ZipFile(self.apk,'w') as z: z.writestr('AndroidManifest.xml',content)
    def savegate(self): self.gate.write_text(json.dumps(self.g))
    def runcheck(self):
        self.mpath.write_text(json.dumps(self.m)); return evaluate(self.apk,self.gate,self.mpath)
    def blocked(self,code):
        r=self.runcheck(); self.assertEqual(r['result'],'BLOCKED'); self.assertFalse(r['release_ready']); self.assertIn(code,[f['code'] for f in r['findings']])
    def test_complete_never_ready(self):
        r=self.runcheck(); self.assertEqual(r['result'],'EVIDENCE_COMPLETE_REVIEW_REQUIRED'); self.assertFalse(r['release_ready']); self.assertTrue(all(c['verified_bytes'] for c in r['checks'].values()))
    def test_template(self): self.assertTrue(all(c['status']=='NOT_RUN' for c in template()['checks'].values()))
    def test_missing(self): del self.m['checks']['P01']; self.blocked('CHECK_NOT_PASSED')
    def test_failure(self): self.m['checks']['P02']['status']='FAIL'; self.blocked('CHECK_NOT_PASSED')
    def test_not_run(self): self.m['checks']['P03']['status']='NOT_RUN'; self.blocked('CHECK_NOT_PASSED')
    def test_unknown(self): self.m['checks']['extra']={}; self.blocked('UNKNOWN_CHECK')
    def test_apk_changed(self): self.make_apk(b'changed'); self.blocked('BINDING_MISMATCH')
    def test_gate_changed(self): self.g['extra']=1; self.savegate(); self.blocked('BINDING_MISMATCH')
    def test_snapshot_changed(self): self.m['source_snapshot_sha256']='b'*64; self.blocked('BINDING_MISMATCH')
    def test_gate_review(self): self.g['result']='REVIEW'; self.savegate(); self.m['source_gate_sha256']=digest(self.gate); self.blocked('SOURCE_GATE_NOT_CLEAR')
    def test_gate_blocked(self): self.g['result']='BLOCKED'; self.savegate(); self.blocked('SOURCE_GATE_NOT_CLEAR')
    def test_gate_stage_missing(self): del self.g['stage_status']['android']; self.savegate(); self.blocked('SOURCE_STAGES_INCOMPLETE')
    def test_gate_stage_review(self): self.g['stage_status']['security']='REVIEW'; self.savegate(); self.blocked('SOURCE_STAGES_INCOMPLETE')
    def test_gate_missing_snapshot(self): self.g['audit']=None; self.savegate(); self.blocked('SOURCE_SNAPSHOT_MISSING')
    def test_changed_evidence(self): (self.root/'build.txt').write_text('modified'); self.blocked('EVIDENCE_INVALID')
    def test_missing_evidence(self): (self.root/'build.txt').unlink(); self.blocked('EVIDENCE_INVALID')
    def test_empty_evidence(self): (self.root/'build.txt').write_bytes(b''); self.blocked('EVIDENCE_INVALID')
    def test_bad_path(self):
        for name in ('../outside','/etc/passwd','a\\b','a//b','./build.txt','C:bad','a/../b'):
            with self.subTest(name=name):
                self.m['checks']['build']['file']=name; self.blocked('EVIDENCE_INVALID')
    def test_symlink(self):
        p=self.root/'alias.txt'; p.symlink_to(self.root/'build.txt'); self.m['checks']['build']['file']=p.name; self.blocked('EVIDENCE_INVALID')
    def test_reused(self): self.m['checks']['signature']=dict(self.m['checks']['build']); self.blocked('EVIDENCE_INVALID')
    def test_copied_evidence_bytes(self):
        p=self.root/'copy.txt'; p.write_bytes((self.root/'build.txt').read_bytes())
        self.m['checks']['signature']=dict(self.m['checks']['build'],file=p.name)
        self.blocked('EVIDENCE_INVALID')
    def test_copied_gate_bytes_as_evidence(self):
        p=self.root/'copy.txt'; p.write_bytes(self.gate.read_bytes())
        self.m['checks']['build'].update(file=p.name,sha256=digest(p))
        self.blocked('EVIDENCE_INVALID')
    def test_hardlinked_evidence(self):
        p=self.root/'alias.txt'; os.link(self.root/'build.txt',p)
        self.m['checks']['signature']=dict(self.m['checks']['build'],file=p.name)
        self.blocked('EVIDENCE_INVALID')
    def test_hardlinked_input_as_evidence(self):
        p=self.root/'alias.txt'; os.link(self.apk,p)
        self.m['checks']['build'].update(file=p.name,sha256=digest(p))
        self.blocked('EVIDENCE_INVALID')
    def test_symlink_input(self):
        p=self.root/'alias.apk'; p.symlink_to(self.apk); self.apk=p
        self.blocked('INPUT_INVALID')
    def test_evidence_mutation_after_first_read(self):
        target=self.root/'build.txt'; changed=False
        def mutate(path):
            nonlocal changed
            value=digest(path)
            if path==target and not changed:
                changed=True; path.write_text('mutated after reading')
            return value
        with patch('release_evidence.digest',side_effect=mutate):
            self.blocked('EVIDENCE_INVALID')
    def test_manifest_mutation(self):
        def mutate(path):
            value=digest(path)
            if path==self.root/'build.txt': self.mpath.write_text('{}')
            return value
        with patch('release_evidence.digest',side_effect=mutate):
            self.blocked('INPUT_CHANGED')
    def test_reserved(self): self.m['checks']['build'].update(file=self.apk.name,sha256=digest(self.apk)); self.blocked('EVIDENCE_INVALID')
    def test_reviewer(self): self.m['checks']['build']['reviewer']=' '; self.blocked('EVIDENCE_INVALID')
    def test_summary(self): self.m['checks']['build']['summary']=''; self.blocked('EVIDENCE_INVALID')
    def test_bad_schema(self): self.m['schema']=True; self.blocked('INPUT_INVALID')
    def test_duplicate_json(self):
        self.mpath.write_text('{"schema":1,"schema":1}'); self.assertEqual(evaluate(self.apk,self.gate,self.mpath)['result'],'BLOCKED')
    def test_nonfinite_json(self):
        self.mpath.write_text('{"schema":NaN}'); self.assertEqual(evaluate(self.apk,self.gate,self.mpath)['result'],'BLOCKED')
    def test_invalid_apk(self): self.apk.write_bytes(b'not a zip'); self.blocked('INPUT_INVALID')
    def test_missing_manifest(self):
        with zipfile.ZipFile(self.apk,'w') as z: z.writestr('other','test')
        self.blocked('INPUT_INVALID')
    def test_no_apk(self): self.apk.unlink(); self.blocked('INPUT_INVALID')
    def test_invalid_checks_object(self): self.m['checks']=[]; self.blocked('INPUT_INVALID')
    def test_invalid_record(self): self.m['checks']['build']=[]; self.blocked('CHECK_NOT_PASSED')

if __name__=='__main__': unittest.main()
