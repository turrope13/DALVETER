#!/usr/bin/env python3
"""Offline release evidence inventory; verifies bytes and declarations, not authenticity."""
import argparse
import hashlib
import json
import re
import sys
import zipfile
from pathlib import Path, PurePosixPath

CHECKS = {
    'build': 'Successful release build and source-to-APK linkage',
    'signature': 'APK signature and expected signing certificate verification',
    'android_lint': 'Android lint and merged manifest review',
    'app_tests': 'Actual app unit and instrumentation test results',
    'dependency_review': 'Dependency vulnerability and license review',
    'privacy_review': 'Privacy, data handling and permissions review',
    'store_card': 'RuStore listing, assets and rights review',
    'store_rules': 'Current RuStore rules and permission declarations review',
    'functional_acceptance': 'End-to-end feature acceptance, including install/update',
    **{f'P{i:02}': f'Device scenario P{i:02} in RUNTIME_SCENARIOS.md' for i in range(1,16)},
}
MAX_JSON=4*1024**2
MAX_FILE=2*1024**3
HEX=re.compile(r'[0-9a-f]{64}\Z')


def digest(path):
    h=hashlib.sha256(); size=0
    with path.open('rb') as f:
        for chunk in iter(lambda:f.read(1024**2),b''):
            size+=len(chunk)
            if size>MAX_FILE: raise ValueError('File exceeds size limit')
            h.update(chunk)
    if not size: raise ValueError('Empty file')
    return h.hexdigest()


def strict_json(path):
    def pairs(xs):
        d={}
        for k,v in xs:
            if k in d: raise ValueError('Duplicate JSON key')
            d[k]=v
        return d
    with path.open('rb') as f: data=f.read(MAX_JSON+1)
    if len(data)>MAX_JSON: raise ValueError('JSON exceeds limit')
    def invalid(_): raise ValueError('Nonfinite JSON number')
    obj=json.loads(data,object_pairs_hook=pairs,parse_constant=invalid)
    if not isinstance(obj,dict): raise ValueError('Expected JSON object')
    return obj,hashlib.sha256(data).hexdigest()


def valid_hash(s): return isinstance(s,str) and HEX.fullmatch(s) is not None


def safe_file(root,name):
    if not isinstance(name,str) or not name or len(name)>512 or '\\' in name or ':' in name or any(ord(c)<32 for c in name): raise ValueError('Invalid evidence path')
    if any(x in ('','.','..') for x in name.split('/')): raise ValueError('Unsafe evidence path')
    p=root
    for part in PurePosixPath(name).parts:
        p=p/part
        if p.is_symlink(): raise ValueError('Symlink forbidden in evidence path')
    if not p.is_file() or not p.resolve().is_relative_to(root): raise ValueError('Evidence file missing or outside root')
    return p


def file_identity(path):
    st=path.stat()
    return (st.st_dev, st.st_ino)


def template():
    return {'schema':1,'apk_sha256':None,'source_gate_sha256':None,'source_snapshot_sha256':None,'checks':{k:{'status':'NOT_RUN'} for k in CHECKS}}


def evaluate(apk,gate_path,manifest):
    report={'schema':1,'result':'BLOCKED','release_ready':False,'scope':'evidence_inventory_only','findings':[],'checks':{},'apk_sha256':None,'source_gate_sha256':None,'source_snapshot_sha256':None,'limitations':['Checks verify presence, hashes and self-reported statuses, not truth or authenticity.','Source-to-APK linkage, signatures, test results and reviews require independent human verification.','Does not guarantee RuStore moderation or publication.']}
    def fail(code,detail): report['findings'].append({'code':code,'detail':detail})
    try:
        apk=Path(apk); gate_path=Path(gate_path); manifest=Path(manifest)
        if apk.suffix.lower()!='.apk' or not apk.is_file(): raise ValueError('Expected APK file')
        inputs=(apk,gate_path,manifest)
        if any(p.is_symlink() or not p.is_file() for p in inputs): raise ValueError('Inputs must be regular files, not symlinks')
        ordered_identities=tuple(file_identity(p) for p in inputs)
        identities=set(ordered_identities)
        if len(identities)!=len(inputs): raise ValueError('Inputs must be distinct physical files')
        report['apk_sha256']=digest(apk)
        # Only a superficial container check, never a signature or binary XML validation.
        with zipfile.ZipFile(apk) as z:
            manifests=[i for i in z.infolist() if i.filename=='AndroidManifest.xml' and not i.is_dir()]
            if len(manifests)!=1 or not manifests[0].file_size: raise ValueError('APK manifest missing or duplicated')
        gate,gd=strict_json(gate_path); report['source_gate_sha256']=gd
        audit=gate.get('audit'); stages=gate.get('stage_status')
        if type(gate.get('schema')) is not int or gate.get('schema')!=1 or gate.get('scope')!='offline_source_gate' or gate.get('release_ready') is not False or gate.get('result')!='STATIC_CHECKS_PASS': fail('SOURCE_GATE_NOT_CLEAR','Strict source gate must pass without unresolved warnings')
        if not isinstance(stages,dict) or any(stages.get(k)!='STATIC_CHECKS_PASS' for k in ('preflight','android','security','performance')) or stages.get('rehearsal') not in ('NOT_APPLICABLE','REHEARSAL_PASS'): fail('SOURCE_STAGES_INCOMPLETE','Missing or nonpassing source stages')
        if not isinstance(audit,dict) or not valid_hash(audit.get('sha256')): fail('SOURCE_SNAPSHOT_MISSING','Missing source snapshot hash')
        else: report['source_snapshot_sha256']=audit['sha256']
        m,md=strict_json(manifest)
        if type(m.get('schema')) is not int or m['schema']!=1: raise ValueError('Unsupported evidence schema')
        for k in ('apk_sha256','source_gate_sha256','source_snapshot_sha256'):
            if not valid_hash(m.get(k)) or m[k]!=report[k]: fail('BINDING_MISMATCH',k)
        checks=m.get('checks')
        if not isinstance(checks,dict): raise ValueError('Missing checks object')
        if set(checks)-set(CHECKS): fail('UNKNOWN_CHECK','Unexpected check identifiers')
        root=manifest.resolve().parent; used=set(); reserved=identities; verified=[]
        used_hashes={report['apk_sha256'], gd, md}
        for k in CHECKS:
            rec=checks.get(k,{}); state='MISSING'
            if isinstance(rec,dict): state=rec.get('status','MISSING')
            if state not in ('PASS','FAIL','NOT_RUN','MISSING'): state='INVALID'
            report['checks'][k]={'status':state,'verified_bytes':False}
            if state!='PASS': fail('CHECK_NOT_PASSED',k); continue
            try:
                if not isinstance(rec.get('reviewer'),str) or not rec['reviewer'].strip() or len(rec['reviewer'])>200: raise ValueError('Reviewer declaration required')
                if not isinstance(rec.get('summary'),str) or not rec['summary'].strip() or len(rec['summary'])>2000: raise ValueError('Result summary required')
                p=safe_file(root,rec.get('file'))
                identity=file_identity(p)
                if identity in used or identity in reserved: raise ValueError('Evidence must be distinct from inputs and other checks')
                if not valid_hash(rec.get('sha256')) or digest(p)!=rec['sha256']: raise ValueError('Evidence hash mismatch')
                if file_identity(p)!=identity: raise ValueError('Evidence file replaced during verification')
                if rec['sha256'] in used_hashes: raise ValueError('Evidence content duplicates another input or check')
                used_hashes.add(rec['sha256'])
                used.add(identity); verified.append((k,rec['file'],identity,rec['sha256'])); report['checks'][k]['verified_bytes']=True
            except (OSError,ValueError) as e: fail('EVIDENCE_INVALID',f'{k}: {e}')
        for k,name,identity,expected in verified:
            try:
                p=safe_file(root,name)
                if file_identity(p)!=identity or digest(p)!=expected or file_identity(p)!=identity: raise ValueError('Evidence changed during verification')
            except (OSError,ValueError) as e:
                report['checks'][k]['verified_bytes']=False
                fail('EVIDENCE_INVALID',f'{k}: {e}')
        if (any(p.is_symlink() for p in inputs) or tuple(file_identity(p) for p in inputs)!=ordered_identities or digest(apk)!=report['apk_sha256'] or digest(gate_path)!=gd or digest(manifest)!=md): fail('INPUT_CHANGED','APK, source gate or evidence manifest changed during verification')
    except (OSError,ValueError,TypeError,RecursionError,zipfile.BadZipFile) as e: fail('INPUT_INVALID',str(e))
    if not report['findings'] and len(report['checks'])==len(CHECKS): report['result']='EVIDENCE_COMPLETE_REVIEW_REQUIRED'
    return report


def main():
    p=argparse.ArgumentParser(description=__doc__); sub=p.add_subparsers(dest='command',required=True)
    t=sub.add_parser('template'); t.add_argument('output',type=Path)
    e=sub.add_parser('check'); e.add_argument('apk',type=Path); e.add_argument('source_gate',type=Path); e.add_argument('manifest',type=Path); e.add_argument('--json',type=Path)
    a=p.parse_args()
    try:
        r=template() if a.command=='template' else evaluate(a.apk,a.source_gate,a.manifest)
        output=a.output if a.command=='template' else a.json
        if output:
            with output.open('x',encoding='utf-8') as f: json.dump(r,f,indent=2,ensure_ascii=True); f.write('\n')
        else: print(json.dumps(r,indent=2,ensure_ascii=True))
        return 2 if r.get('result')=='BLOCKED' else 0
    except (OSError,ValueError) as exc: print(str(exc),file=sys.stderr); return 2

if __name__=='__main__': sys.exit(main())
