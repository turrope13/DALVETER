#!/usr/bin/env python3
"""Offline ordered Git patch rehearsal against a verified ZIP; never exports a merged tree."""
import argparse
import hashlib
import json
import os
import re
import shutil
import stat
import subprocess
import sys
import tempfile
import unicodedata
import zipfile
from pathlib import Path
from dalveter_qa import scan_zip, scan_patch, check_hash, safe_name, sha256, MAX_TOTAL, MAX_ENTRIES

class Blocked(Exception):
    pass

def portable(name):
    if not safe_name(name): return False
    for part in name.rstrip('/').split('/'):
        folded=unicodedata.normalize('NFC',part).casefold()
        if folded in ('.git','.gitmodules') or part.endswith((' ','.')) or any(c in part for c in ':<>"|?*'):
            return False
        if folded.split('.')[0] in {'con','prn','aux','nul',*(f'com{i}' for i in range(1,10)),*(f'lpt{i}' for i in range(1,10))}: return False
    return True

def snapshot(tree):
    result={}; total=0; seen=set()
    for p in sorted(tree.rglob('*')):
        rel=p.relative_to(tree).as_posix()
        if rel=='.git' or rel.startswith('.git/'): continue
        key=unicodedata.normalize('NFC',rel).casefold()
        if not portable(rel) or key in seen or p.is_symlink(): raise Blocked(f'Unsafe tree path: {rel}')
        seen.add(key)
        if len(seen)>MAX_ENTRIES: raise Blocked('Tree entry limit exceeded')
        if p.is_dir(): continue
        st=p.stat()
        if not stat.S_ISREG(st.st_mode): raise Blocked(f'Nonregular file: {rel}')
        total+=st.st_size
        if total>MAX_TOTAL: raise Blocked('Tree size limit exceeded')
        result[rel]={'sha256':sha256(p),'bytes':st.st_size,'executable':bool(st.st_mode & stat.S_IXUSR)}
    return result

def changes(before,after):
    return {'added':sorted(after.keys()-before.keys()),'deleted':sorted(before.keys()-after.keys()),'modified':sorted(k for k in before.keys() & after.keys() if before[k]!=after[k])}

def git_runner(root,home):
    git=shutil.which('git')
    if not git: raise Blocked('Git executable unavailable')
    env={'PATH':os.defpath,'HOME':str(home),'XDG_CONFIG_HOME':str(home),'GIT_CONFIG_NOSYSTEM':'1','GIT_CONFIG_GLOBAL':os.devnull,'GIT_TERMINAL_PROMPT':'0','LC_ALL':'C','GIT_OPTIONAL_LOCKS':'0'}
    if os.name=='nt':
        for name in ('SystemRoot','WINDIR','TEMP','TMP'):
            if name in os.environ: env[name]=os.environ[name]
    def run(*args):
        try:
            p=subprocess.run([git,'-c','core.hooksPath='+str(home/'no-hooks'),'-c','core.autocrlf=false','-c','core.filemode=true','-c','core.protectNTFS=true','-c','core.protectHFS=true',*args],cwd=root,env=env,stdout=subprocess.PIPE,stderr=subprocess.PIPE,timeout=60,check=False)
        except (OSError,subprocess.TimeoutExpired) as e: raise Blocked(f'Git execution failed: {e}') from e
        if p.returncode: raise Blocked(f'git {args[0]} failed ({p.returncode}): '+p.stderr.decode('utf-8','replace')[:2000])
        return p.stdout
    return run

def validated(path,kind,require_hash,report):
    meta,findings,contents=(scan_zip if kind=='zip' else scan_patch)(path)
    findings.extend(check_hash(path,meta['sha256']))
    report['preflight'].append({'artifact':meta,'findings':findings})
    if any(f['level']=='error' or (require_hash and f['code']=='CHECKSUM_ABSENT') for f in findings): raise Blocked(f'Preflight rejected {path.name}')
    return meta,contents

def extract_base(path,root,entries,strip_root):
    prefixes={k.split('/')[0] for k in entries}
    if strip_root and (len(prefixes)!=1 or any('/' not in k for k in entries)): raise Blocked('Expected exactly one enclosing directory')
    if not entries: raise Blocked('Base ZIP contains no files')
    with zipfile.ZipFile(path) as z:
        for name,digest in sorted(entries.items()):
            target=name.split('/',1)[1] if strip_root else name
            if not portable(name) or not portable(target): raise Blocked(f'Unsafe or unsupported base path: {name}')
            p=root/target; p.parent.mkdir(parents=True,exist_ok=True)
            with z.open(name) as src,p.open('xb') as out: shutil.copyfileobj(src,out,1024**2)
            if sha256(p)!=digest: raise Blocked(f'Base entry changed during extraction: {name}')
            p.chmod(0o755 if (z.getinfo(name).external_attr>>16)&stat.S_IXUSR else 0o644)

def patch_precheck(path,targets):
    if any(not portable(t) for t in targets): raise Blocked('Unsafe or unsupported patch target')
    data=path.read_bytes()
    # Conservative subset: mode changes may create symlinks/submodules; never permit these.
    for line in data.splitlines():
        if re.match(rb'^(?:old mode|new mode|new file mode|deleted file mode) (?!100(?:644|755)$)',line): raise Blocked('Unsupported patch file mode')
        if re.match(rb'^index [a-fA-F0-9]+\.\.[a-fA-F0-9]+ (?!100(?:644|755)$)',line): raise Blocked('Unsupported index file mode')
        if line.startswith((b'rename from ',b'rename to ',b'copy from ',b'copy to ')):
            try: name=line.split(b' ',2)[2].decode('utf-8')
            except UnicodeError: raise Blocked('Unsupported rename/copy path')
            if not portable(name): raise Blocked('Unsafe rename/copy path')
    return data

def rehearse(base,patches,*,strip_root=False,require_hash=False,expected_base=None,_inspect_final=None):
    report={'schema':1,'result':'BLOCKED','base':str(base),'strip_root':strip_root,'require_hash':require_hash,'preflight':[],'steps':[],'overlaps':[],'limitations':['ZIP content identity, not original Git commit identity','Ordered rehearsal only; no source export or merge commit','No Android compilation, device tests, or signature verification']}
    try:
        if not patches: raise Blocked('At least one patch is required')
        if len(patches)>100: raise Blocked('At most 100 patches per rehearsal')
        base=base.resolve(strict=True); patches=[p.resolve(strict=True) for p in patches]
        if len(set(patches))!=len(patches): raise Blocked('Repeated patch input')
        if base.suffix.lower()!='.zip' or any(p.suffix.lower() not in ('.patch','.diff') for p in patches): raise Blocked('Expected base ZIP and Git patches')
        meta,entries=validated(base,'zip',require_hash,report)
        if expected_base and meta['sha256']!=expected_base.lower(): raise Blocked('Expected base SHA-256 does not match')
        # Copy checked patch bytes to private files before Git consumes them.
        with tempfile.TemporaryDirectory(prefix='dalveter-rehearsal-') as tmp:
            work=Path(tmp); root=work/'tree'; root.mkdir(); home=work/'home'; home.mkdir(); (home/'no-hooks').mkdir(); (home/'template').mkdir()
            payloads=[]; owners={}; total_patch_bytes=0
            for i,p in enumerate(patches):
                pm,targets=validated(p,'patch',require_hash,report)
                data=patch_precheck(p,targets)
                total_patch_bytes+=len(data)
                if total_patch_bytes>128*1024**2: raise Blocked('Combined patch input exceeds 128 MiB')
                if hashlib.sha256(data).hexdigest()!=pm['sha256']: raise Blocked('Patch changed during validation')
                pp=work/f'{i:03}.patch'; pp.write_bytes(data); payloads.append((p,pp,pm,targets))
                for t in sorted(targets): owners.setdefault(t,[]).append(p.name)
            report['overlaps']=[{'path':k,'patches':v} for k,v in sorted(owners.items()) if len(v)>1]
            extract_base(base,root,entries,strip_root)
            if sha256(base)!=meta['sha256']: raise Blocked('Base ZIP changed during extraction')
            initial=snapshot(root); report['base_files']=len(initial)
            git=git_runner(root,home); git('init','--quiet','--template='+str(home/'template')); git('add','--force','--all','--','.'); git('write-tree')
            before=initial
            for source,patch,pm,targets in payloads:
                step={'patch':source.name,'sha256':pm['sha256'],'status':'BLOCKED'}; report['steps'].append(step)
                try:
                    stats=git('apply','--numstat','-z','--',str(patch))
                    actual_targets=set()
                    for record in stats.rstrip(b'\0').split(b'\0'):
                        parts=record.split(b'\t',2)
                        if len(parts)!=3: raise Blocked('Unsupported Git numstat output')
                        name=parts[2].decode('utf-8','strict')
                        if not portable(name) or name not in targets: raise Blocked('Git parsed an undeclared or unsafe target: '+name)
                        actual_targets.add(name)
                    step['git_targets']=sorted(actual_targets)
                    git('apply','--check','--index','--',str(patch)); git('apply','--index','--',str(patch))
                    after=snapshot(root); git('write-tree'); delta=changes(before,after)
                    if not set().union(*delta.values()) <= targets: raise Blocked('Patch changed an undeclared path')
                    step['changes']=delta; step['status']='APPLIED_IN_TEMP'; before=after
                except Blocked as e: step['reason']=str(e); raise
            report['net_changes']=changes(initial,before); report['final_files']=len(before)
            report['final_inventory_sha256']=hashlib.sha256(json.dumps(before,sort_keys=True,ensure_ascii=True,separators=(',',':')).encode()).hexdigest()
            if _inspect_final is not None:
                report['final_audit']=_inspect_final(root,before)
                if snapshot(root)!=before: raise Blocked('Final inspection changed the temporary tree')
            report['result']='REHEARSAL_PASS'
    except (Blocked,OSError,ValueError,RuntimeError,zipfile.BadZipFile,NotImplementedError) as e:
        report['reason']=str(e)
    return report

def main():
    ap=argparse.ArgumentParser(description=__doc__); ap.add_argument('base',type=Path); ap.add_argument('patches',nargs='+',type=Path); ap.add_argument('--strip-root',action='store_true'); ap.add_argument('--require-hash',action='store_true'); ap.add_argument('--expected-base-sha256'); ap.add_argument('--json',type=Path); a=ap.parse_args()
    if a.expected_base_sha256 and not re.fullmatch('[a-fA-F0-9]{64}',a.expected_base_sha256): ap.error('Expected a 64-digit SHA-256')
    report=rehearse(a.base,a.patches,strip_root=a.strip_root,require_hash=a.require_hash,expected_base=a.expected_base_sha256)
    out=json.dumps(report,indent=2,ensure_ascii=True)
    if a.json:
        try:
            with a.json.open('x',encoding='utf-8') as f: f.write(out+'\n')
        except OSError as e: print(e,file=sys.stderr); return 2
    print(out); return 0 if report['result']=='REHEARSAL_PASS' else 2
if __name__=='__main__': sys.exit(main())
