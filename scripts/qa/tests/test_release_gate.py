import json
import shutil
import subprocess
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch
from dalveter_qa import sha256
from integration import Blocked
from release_gate import gate, summary, copy_verified, audit_all

MANIFEST='<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application android:allowBackup="false" android:usesCleartextTraffic="false"/></manifest>'
SOURCE='package example\nfun sample() = 1\n'
TARGET='app/src/main/java/example/Main.kt'
class GateTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(); self.root=Path(self.tmp.name)
    def tearDown(self): self.tmp.cleanup()
    def base(self,entries=None,wrapped=False):
        p=self.root/'base.zip'
        if entries is None: entries={'settings.gradle.kts':'include(":app")','app/build.gradle.kts':'android { compileSdk = 35; defaultConfig { minSdk = 24; targetSdk = 35; versionCode = 1 } }','app/src/main/AndroidManifest.xml':MANIFEST,TARGET:SOURCE}
        with zipfile.ZipFile(p,'w') as z:
            for k,v in entries.items(): z.writestr(('repo/' if wrapped else '')+k,v)
        return p
    def delta(self,name='a.patch',old='fun sample() = 1',new='fun sample() = 2',target=TARGET):
        p=self.root/name; p.write_text(f'diff --git a/{target} b/{target}\n--- a/{target}\n+++ b/{target}\n@@ -2 +2 @@\n-{old}\n+{new}\n'); return p
    def side(self,p): Path(str(p)+'.sha256').write_text(sha256(p)+'  '+p.name+'\n')
    def test_base_audit(self):
        r=gate(self.base()); self.assertNotEqual(r['result'],'BLOCKED',r); self.assertEqual(set(r['audit']['stages']),{'android','security','performance'}); self.assertFalse(r['release_ready'])
    def test_missing_hash_review(self): self.assertEqual(gate(self.base())['result'],'REVIEW')
    def test_required_hash(self): self.assertEqual(gate(self.base(),require_hash=True)['result'],'BLOCKED')
    def test_hash_present(self):
        p=self.base(); self.side(p); r=gate(p,require_hash=True); self.assertNotEqual(r['result'],'BLOCKED',r)
    def test_bad_hash(self):
        p=self.base(); Path(str(p)+'.sha256').write_text('0'*64); self.assertEqual(gate(p)['result'],'BLOCKED')
    def test_expected_hash(self):
        p=self.base(); self.assertNotEqual(gate(p,expected_base=sha256(p))['result'],'BLOCKED')
    def test_wrong_expected(self): self.assertEqual(gate(self.base(),expected_base='0'*64)['result'],'BLOCKED')
    def test_invalid_expected(self): self.assertEqual(gate(self.base(),expected_base='xyz')['result'],'BLOCKED')
    def test_missing(self): self.assertEqual(gate(self.root/'none.zip')['result'],'BLOCKED')
    def test_wrong_extension(self): self.assertEqual(gate(self.root/'base.txt')['result'],'BLOCKED')
    def test_empty(self): self.assertEqual(gate(self.base({}))['result'],'BLOCKED')
    def test_unsafe(self): self.assertEqual(gate(self.base({'../x':'x'}))['result'],'BLOCKED')
    def test_strip_root(self): self.assertNotEqual(gate(self.base(wrapped=True),strip_root=True)['result'],'BLOCKED')
    def test_ambiguous_root(self): self.assertEqual(gate(self.base(),strip_root=True)['result'],'BLOCKED')
    def test_invalid_budgets(self): self.assertEqual(gate(self.base(),budgets={'asset_bytes':0})['result'],'BLOCKED')
    def test_summary(self): self.assertIn('Release ready: NOT VERIFIED',summary(gate(self.base())))
    def test_never_certifies(self): self.assertFalse(gate(self.base())['release_ready'])
    def test_snapshot_identity(self):
        p=self.base(); r=gate(p); self.assertEqual(r['audit']['sha256'],sha256(p))
    def test_no_rehearsal(self): self.assertEqual(gate(self.base())['stage_status']['rehearsal'],'NOT_APPLICABLE')
    def test_copy_wrong_digest(self):
        with self.assertRaises(Blocked): copy_verified(self.base(),self.root/'copy.zip','0'*64)
    def test_analyzer_invalid_result(self):
        with patch('release_gate.android_audit.audit',return_value={}): self.assertEqual(gate(self.base())['result'],'BLOCKED')
    def test_audit_changed(self):
        p=self.base()
        def mutate(*a,**k): p.write_bytes(b'changed'); return {'result':'STATIC_CHECKS_PASS'}
        with patch('release_gate.android_audit.audit',side_effect=mutate):
            with self.assertRaises(Blocked): audit_all(p)
    def test_audit_error_blocks(self):
        with patch('release_gate.security_audit.audit',return_value={'result':'BLOCKED','counts':{'error':1}}): self.assertEqual(gate(self.base())['result'],'BLOCKED')
    def test_counts_not_total_defects(self): self.assertIn('Raw finding counts per stage',summary(gate(self.base())))
    def cli(self,*args): return subprocess.run([sys.executable,str(Path(__file__).resolve().parents[1]/'release_gate.py'),*map(str,args)],capture_output=True,text=True)
    def test_cli_json(self):
        p=self.root/'report.json'; c=self.cli(self.base(),'--json',p); self.assertEqual(c.returncode,0,c.stderr); self.assertFalse(json.loads(p.read_text())['release_ready'])
    def test_cli_strict(self): self.assertEqual(self.cli(self.base(),'--strict').returncode,1)
    def test_cli_blocked(self): self.assertEqual(self.cli(self.root/'missing.zip').returncode,2)
    def test_cli_no_overwrite(self):
        p=self.root/'report.json'; p.write_text('keep'); self.assertEqual(self.cli(self.base(),'--json',p).returncode,2); self.assertEqual(p.read_text(),'keep')
    @unittest.skipUnless(shutil.which('git'),'Git required')
    def test_merged_new_finding(self):
        b,p=self.base(),self.delta(new='fun sample() = Thread.sleep(500)'); r=gate(b,[p]); self.assertEqual(r['stage_status']['rehearsal'],'REHEARSAL_PASS',r); self.assertIn('BLOCKING_SLEEP',[f['code'] for f in r['audit']['stages']['performance']['findings']]); self.assertNotEqual(r['audit']['sha256'],sha256(b))
    @unittest.skipUnless(shutil.which('git'),'Git required')
    def test_merged_removed_finding(self):
        b=self.base({TARGET:'package example\nfun sample() = Thread.sleep(500)\n','app/src/main/AndroidManifest.xml':MANIFEST}); p=self.delta(old='fun sample() = Thread.sleep(500)'); r=gate(b,[p]); self.assertEqual(r['stage_status']['rehearsal'],'REHEARSAL_PASS',r); self.assertNotIn('BLOCKING_SLEEP',[f['code'] for f in r['audit']['stages']['performance']['findings']])
    @unittest.skipUnless(shutil.which('git'),'Git required')
    def test_conflict(self):
        r=gate(self.base(),[self.delta(old='no such line')]); self.assertEqual(r['result'],'BLOCKED'); self.assertIsNone(r['audit'])
    @unittest.skipUnless(shutil.which('git'),'Git required')
    def test_order_and_overlap(self):
        r=gate(self.base(),[self.delta(),self.delta('b.patch',old='fun sample() = 2',new='fun sample() = 3')]); self.assertEqual(r['result'],'REVIEW'); self.assertEqual(r['stage_status']['rehearsal'],'REHEARSAL_PASS'); self.assertTrue(r['rehearsal']['overlaps'])
    @unittest.skipUnless(shutil.which('git'),'Git required')
    def test_originals_unchanged(self):
        b,p=self.base(),self.delta(); h=[sha256(b),sha256(p)]; gate(b,[p]); self.assertEqual(h,[sha256(b),sha256(p)])
    @unittest.skipUnless(shutil.which('git'),'Git required')
    def test_final_reproducibility(self):
        b,p=self.base(),self.delta(); r,s=gate(b,[p]),gate(b,[p]); self.assertEqual(r['audit']['sha256'],s['audit']['sha256']); self.assertEqual(r['rehearsal']['final_inventory_sha256'],s['rehearsal']['final_inventory_sha256'])
    @unittest.skipUnless(shutil.which('git'),'Git required')
    def test_patch_hash_required(self):
        b,p=self.base(),self.delta(); self.side(b); self.assertEqual(gate(b,[p],require_hash=True)['result'],'BLOCKED'); self.side(p); self.assertNotEqual(gate(b,[p],require_hash=True)['result'],'BLOCKED')
    def test_duplicate(self):
        p=self.delta(); self.assertEqual(gate(self.base(),[p,p])['result'],'BLOCKED')
    @unittest.skipUnless(shutil.which('git'),'Git required')
    def test_wrapped_patch(self):
        r=gate(self.base(wrapped=True),[self.delta()],strip_root=True); self.assertEqual(r['stage_status']['rehearsal'],'REHEARSAL_PASS',r)
    @unittest.skipUnless(shutil.which('git'),'Git required')
    def test_final_malformed_manifest_blocks(self):
        target='app/src/main/AndroidManifest.xml'; b=self.base({target:MANIFEST+'\n',TARGET:SOURCE}); p=self.root/'manifest.patch'; p.write_text(f'diff --git a/{target} b/{target}\n--- a/{target}\n+++ b/{target}\n@@ -1 +1 @@\n-{MANIFEST}\n+<manifest\n'); r=gate(b,[p]); self.assertEqual(r['stage_status']['rehearsal'],'REHEARSAL_PASS',r); self.assertEqual(r['result'],'BLOCKED',r)
