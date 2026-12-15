#!/usr/bin/env python3
"""Unified offline source gate. Never executes project code or certifies a release."""
import argparse
import collections
import json
import hashlib
import re
import shutil
import sys
import tempfile
import zipfile
from pathlib import Path
import android_audit
import security_audit
import performance_audit
from dalveter_qa import run, sha256, issue, MAX_TOTAL, MAX_ENTRY
from integration import rehearse, Blocked, snapshot

MAX_INPUT_BYTES=MAX_TOTAL+64*1024**2
NOT_VERIFIED=[
    'Trusted source provenance and dependency CVEs',
    'Gradle build, merged manifest, Android Lint and resource linking',
    'Unit/instrumentation tests of the actual Android app',
    'Physical device, Garmin, GPS, offline and battery tests',
    'Signed APK/AAB, privacy/legal review and current RuStore acceptance',
]

def copy_verified(source,dest,digest):
    h=hashlib.sha256(); n=0
    with source.open('rb') as src,dest.open('xb') as dst:
        for chunk in iter(lambda:src.read(1024**2),b''):
            n+=len(chunk)
            if n>MAX_INPUT_BYTES: raise Blocked('Input exceeds staging limit')
            h.update(chunk); dst.write(chunk)
    if h.hexdigest()!=digest: raise Blocked('Input changed during staging')
    # This sidecar binds the private copy to the preflight digest, not a signature.
    Path(str(dest)+'.sha256').write_text(digest+'  '+dest.name+'\n',encoding='utf-8')

def audit_all(archive,strip_root=False,budgets=None):
    digest=sha256(archive); stages={}
    for name,fn in [('android',lambda:android_audit.audit(archive,strip_root)),('security',lambda:security_audit.audit(archive,strip_root)),('performance',lambda:performance_audit.audit(archive,strip_root,budgets))]:
        if sha256(archive)!=digest: raise Blocked('Audit input changed')
        result=fn()
        if not isinstance(result,dict) or result.get('result') not in ('BLOCKED','REVIEW','STATIC_CHECKS_PASS'):
            raise Blocked('Invalid analyzer result: '+name)
        stages[name]=result
    if sha256(archive)!=digest: raise Blocked('Audit input changed')
    return {'scope':'source_snapshot','sha256':digest,'stages':stages}

def audit_tree(root,inventory,budgets=None):
    # Store rather than compress: avoid compression-ratio false positives.
    # Do not include .git or execute any project scripts.
    if snapshot(root)!=inventory: raise Blocked('Final inventory changed before auditing')
    with tempfile.TemporaryDirectory(prefix='dalveter-final-audit-') as tmp:
        p=Path(tmp)/'merged-source.zip'
        with zipfile.ZipFile(p,'x',compression=zipfile.ZIP_STORED) as z:
            for name,meta in sorted(inventory.items()):
                if meta['bytes']>MAX_ENTRY: raise Blocked('Final file exceeds audit size limit')
                info=zipfile.ZipInfo(name); info.create_system=3
                info.external_attr=(0o100755 if meta['executable'] else 0o100644)<<16
                h=hashlib.sha256(); count=0
                with (root/name).open('rb') as src,z.open(info,'w') as dst:
                    for chunk in iter(lambda:src.read(1024**2),b''):
                        count+=len(chunk)
                        if count>meta['bytes']: raise Blocked('Final file grew during snapshot')
                        h.update(chunk); dst.write(chunk)
                if count!=meta['bytes'] or h.hexdigest()!=meta['sha256']: raise Blocked('Final file changed during snapshot')
        return audit_all(p,budgets=budgets)

def gate(base,patches=(),*,strip_root=False,require_hash=False,expected_base=None,budgets=None):
    report={'schema':1,'result':'BLOCKED','release_ready':False,'scope':'offline_source_gate','preflight':None,'rehearsal':None,'audit':None,'gate_findings':[],'stage_status':{},'not_verified':NOT_VERIFIED.copy()}
    def add(level,code,detail): report['gate_findings'].append(issue(level,code,'gate',detail))
    def finish():
        states=report['stage_status']; findings=report['gate_findings']
        levels=collections.Counter(f['level'] for f in findings)
        # Raw counts by stage (not a count of unique defects).
        report['counts_by_stage']={'gate':dict(levels)}
        if report['preflight']: report['counts_by_stage']['preflight']=report['preflight']['counts']
        if report['audit']:
            for name,r in report['audit']['stages'].items(): report['counts_by_stage'][name]=r['counts']
        required=['preflight','android','security','performance']+(['rehearsal'] if patches else [])
        if levels['error'] or any(states.get(k) not in ('STATIC_CHECKS_PASS','REVIEW','REHEARSAL_PASS') for k in required): report['result']='BLOCKED'
        elif levels['warning'] or 'REVIEW' in states.values(): report['result']='REVIEW'
        else: report['result']='STATIC_CHECKS_PASS'
        return report
    try:
        base=Path(base); patches=[Path(p) for p in patches]; paths=[base,*patches]
        if len(patches)>100: raise Blocked('At most 100 patches')
        if base.suffix.lower()!='.zip' or any(p.suffix.lower() not in ('.patch','.diff') for p in patches): raise Blocked('Expected ZIP base and ordered Git patches')
        if expected_base is not None and not re.fullmatch('[a-fA-F0-9]{64}',expected_base): raise Blocked('Expected base SHA-256 must contain 64 hex digits')
        paths=[p.resolve(strict=True) for p in paths]
        if len(set(paths))!=len(paths): raise Blocked('Duplicate inputs')
        if any(not p.is_file() for p in paths): raise Blocked('Inputs must be regular files')
        if any(p.stat().st_size>MAX_INPUT_BYTES for p in paths): raise Blocked('Input exceeds staging limit')
        if sum(p.stat().st_size for p in paths[1:])>128*1024**2: raise Blocked('Combined patch input exceeds 128 MiB')
        pre=run(paths); report['preflight']=pre; report['stage_status']['preflight']=pre['result']
        if pre['result']=='BLOCKED': return finish()
        if require_hash and any(f['code']=='CHECKSUM_ABSENT' for f in pre['findings']): raise Blocked('Required original checksum absent')
        if len(pre['artifacts'])!=len(paths): raise Blocked('Incomplete preflight')
        if expected_base and pre['artifacts'][0]['sha256']!=expected_base.lower(): raise Blocked('Expected base SHA-256 does not match')
        with tempfile.TemporaryDirectory(prefix='dalveter-gate-') as tmp:
            staged=[]
            for i,(p,meta) in enumerate(zip(paths,pre['artifacts'])):
                folder=Path(tmp)/str(i); folder.mkdir(); dest=folder/p.name
                copy_verified(p,dest,meta['sha256']); staged.append(dest)
            if patches:
                r=rehearse(staged[0],staged[1:],strip_root=strip_root,require_hash=True,expected_base=pre['artifacts'][0]['sha256'],_inspect_final=lambda root,inv:audit_tree(root,inv,budgets))
                # Avoid reporting random temporary locations; map staged artifacts back to original input names.
                r['base']=paths[0].name
                for entry in r['preflight']:
                    entry['artifact']['path']=Path(entry['artifact']['path']).name
                    for f in entry['findings']:
                        if f.get('artifact'): f['artifact']=Path(f['artifact']).name
                report['audit']=r.pop('final_audit',None); report['rehearsal']=r; report['stage_status']['rehearsal']=r['result']
                if r['result']!='REHEARSAL_PASS': return finish()
                if r['overlaps']: add('warning','PATCH_OVERLAP_REVIEW','Sequentially applicable patches overlap; logical review still required.')
            else:
                report['audit']=audit_all(staged[0],strip_root,budgets)
                report['stage_status']['rehearsal']='NOT_APPLICABLE'
            if not report['audit']: raise Blocked('Missing final source audit')
            for name,result in report['audit']['stages'].items(): report['stage_status'][name]=result['result']
            for p,meta in zip(paths,pre['artifacts']):
                if sha256(p)!=meta['sha256']: raise Blocked('Original input changed during gate')
    except (OSError,ValueError,RuntimeError,zipfile.BadZipFile,NotImplementedError,Blocked) as e:
        add('error','GATE_FAILURE',str(e))
    return finish()

def summary(report):
    lines=['DALVETER OFFLINE SOURCE GATE',f"Result: {report['result']}",'Release ready: NOT VERIFIED','', 'Stages:']
    lines.extend(f'- {k}: {v}' for k,v in report['stage_status'].items())
    lines.append('\nRaw finding counts per stage (may overlap):')
    lines.extend(f'- {k}: '+', '.join(f'{a}={b}' for a,b in v.items()) for k,v in report['counts_by_stage'].items())
    lines.append('\nGate findings:'); lines.extend(f"- {f['level']} {f['code']}: {f['detail']}" for f in report['gate_findings'])
    lines.append('\nNot verified:'); lines.extend('- '+s for s in report['not_verified'])
    return '\n'.join(lines)+'\n'

def main():
    ap=argparse.ArgumentParser(description=__doc__); ap.add_argument('base',type=Path); ap.add_argument('patches',nargs='*',type=Path); ap.add_argument('--strip-root',action='store_true'); ap.add_argument('--require-hash',action='store_true'); ap.add_argument('--expected-base-sha256'); ap.add_argument('--budgets',type=Path); ap.add_argument('--strict',action='store_true'); ap.add_argument('--json',type=Path); a=ap.parse_args()
    try:
        b=None
        if a.budgets:
            if a.budgets.stat().st_size>65536: raise ValueError('Budget file exceeds limit')
            b=json.loads(a.budgets.read_text(encoding='utf-8'))
            if not isinstance(b,dict): raise ValueError('Budget file must contain an object')
        r=gate(a.base,a.patches,strip_root=a.strip_root,require_hash=a.require_hash,expected_base=a.expected_base_sha256,budgets=b)
        if a.json:
            with a.json.open('x',encoding='utf-8') as f: json.dump(r,f,ensure_ascii=True,indent=2); f.write('\n')
        print(summary(r),end=''); return 2 if r['result']=='BLOCKED' else 1 if a.strict and r['result']=='REVIEW' else 0
    except (OSError,ValueError) as e: print(str(e),file=sys.stderr); return 2
if __name__=='__main__': sys.exit(main())
