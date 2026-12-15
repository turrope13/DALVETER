#!/usr/bin/env python3
"""Offline, read-only DALVETER artifact preflight. Python 3.10+, standard library."""
import argparse
import collections
import hashlib
import json
import re
import stat
import sys
import unicodedata
import zipfile
from pathlib import Path, PurePosixPath
from xml.etree import ElementTree as ET

MAX_ENTRY = 128 * 1024**2
MAX_TOTAL = 512 * 1024**2
MAX_ENTRIES = 20000
MAX_RATIO = 500
ANDROID = '{http://schemas.android.com/apk/res/android}'

def issue(level, code, artifact, detail):
    return dict(level=level, code=code, artifact=str(artifact), detail=detail)

def sha256(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest() if hasattr(hashlib, 'file_digest') else _digest(f)

def _digest(f):
    h = hashlib.sha256()
    for chunk in iter(lambda: f.read(1024**2), b''):
        h.update(chunk)
    return h.hexdigest()

def safe_name(name):
    if not name or '\\' in name or any(ord(c)<32 for c in name) or re.match(r'^[A-Za-z]:',name):
        return False
    p = PurePosixPath(name)
    return not p.is_absolute() and all(x not in ('','.', '..') for x in name.rstrip('/').split('/'))

def scan_zip(path):
    findings=[]; entries={}; info={"path":str(path),"kind":"zip","sha256":sha256(path)}
    def add(l,c,d): findings.append(issue(l,c,path,d))
    try:
        with zipfile.ZipFile(path) as z:
            items=z.infolist(); info['entries']=len(items); info['uncompressed_bytes']=sum(i.file_size for i in items)
            if len(items)>MAX_ENTRIES or info['uncompressed_bytes']>MAX_TOTAL:
                add('error','ARCHIVE_LIMIT','Archive exceeds safe inspection limits'); return info,findings,entries
            seen=set(); files=set(); invalid=False
            for i in items:
                name=i.filename; key=unicodedata.normalize('NFC',name.rstrip('/')).casefold()
                if i.orig_filename != name or not safe_name(i.orig_filename):
                    add('error','UNSAFE_PATH',repr(i.orig_filename)); invalid=True
                if key in seen: add('error','DUPLICATE_PATH',name); invalid=True
                seen.add(key)
                if not i.is_dir(): files.add(key)
                mode=i.external_attr>>16
                if stat.S_ISLNK(mode): add('error','SYMLINK',name); invalid=True
                elif i.create_system == 3 and stat.S_IFMT(mode) not in (0, stat.S_IFDIR if i.is_dir() else stat.S_IFREG):
                    add('error','UNSUPPORTED_FILE_TYPE',name); invalid=True
                if i.flag_bits & 1: add('error','ENCRYPTED_ENTRY',name); invalid=True
                if i.file_size>MAX_ENTRY or (i.file_size>1024**2 and i.file_size/max(1,i.compress_size)>MAX_RATIO):
                    add('error','ENTRY_LIMIT',name); invalid=True
            for key in seen:
                parts=key.split('/')
                if any('/'.join(parts[:j]) in files for j in range(1,len(parts))):
                    add('error','PATH_PREFIX_COLLISION',key); invalid=True
            if invalid: return info,findings,entries
            # Read every member in bounded chunks; zipfile validates CRC at EOF.
            for i in items:
                if i.is_dir(): continue
                h=hashlib.sha256(); actual=0
                with z.open(i) as f:
                    for chunk in iter(lambda:f.read(1024**2),b''):
                        actual+=len(chunk)
                        if actual>i.file_size or actual>MAX_ENTRY: raise ValueError('Entry exceeded declared size')
                        h.update(chunk)
                if actual!=i.file_size: raise ValueError('Entry size mismatch')
                entries[i.filename]=h.hexdigest()
                base=PurePosixPath(i.filename).name
                if base in ('.env','local.properties','keystore.properties') or base.endswith(('.jks','.keystore','.p12','.pfx')):
                    add('warning','SENSITIVE_FILE',i.filename)
                if base=='AndroidManifest.xml' and i.file_size<=1024**2:
                    scan_manifest(z.read(i),i.filename,add)
            info['files_verified']=len(entries)
    except (OSError,ValueError,RuntimeError,zipfile.BadZipFile,NotImplementedError,EOFError) as e:
        add('error','INVALID_ZIP',str(e)); entries={}
    return info,findings,entries

def scan_manifest(data,name,add):
    # Avoid DTD/entity expansion, and never evaluate external XML resources.
    if b'<!DOCTYPE' in data.upper().replace(b'\x00',b'') or b'<!ENTITY' in data.upper().replace(b'\x00',b''):
        add('error','XML_DTD',name); return
    try: root=ET.fromstring(data)
    except ET.ParseError: add('warning','MANIFEST_UNPARSED',name); return
    app=root.find('application')
    if app is None: return
    for attr in ('debuggable','usesCleartextTraffic'):
        if app.get(ANDROID+attr)=='true': add('warning','MANIFEST_'+attr.upper(),name)
    for tag in ('activity','activity-alias','service','receiver','provider'):
        for c in app.findall(tag):
            label=name+': '+str(c.get(ANDROID+'name','?'))
            if c.get(ANDROID+'exported')=='true' and tag!='activity' and not (c.get(ANDROID+'permission') or app.get(ANDROID+'permission')):
                add('warning','EXPORTED_COMPONENT_REVIEW',label)
            if c.find('intent-filter') is not None and c.get(ANDROID+'exported') is None:
                add('warning','EXPORTED_UNSPECIFIED',label)

def scan_patch(path):
    findings=[]; targets=set(); meta={'path':str(path),'kind':'patch','sha256':sha256(path)}
    if path.stat().st_size>32*1024**2:
        return meta,[issue('error','PATCH_LIMIT',path,'Patch exceeds 32 MiB')],targets
    lines=path.read_text(encoding='utf-8',errors='replace').splitlines()
    # Only inspect conventional Git diff headers; quoted or ambiguous paths require manual review.
    for line in lines:
        if line.startswith('diff --git '):
            m=re.fullmatch(r'diff --git a/(\S+) b/(\S+)',line)
            if not m:
                findings.append(issue('error','PATCH_HEADER_UNSUPPORTED',path,line[:250])); continue
            for target in m.groups():
                if not safe_name(target): findings.append(issue('error','PATCH_UNSAFE_PATH',path,target))
                else: targets.add(target)
    if not targets: findings.append(issue('error','PATCH_NO_TARGETS',path,'No supported Git diff headers'))
    meta['targets']=sorted(targets)
    return meta,findings,targets

def check_hash(path,actual):
    side=Path(str(path)+'.sha256')
    if not side.is_file() and path.suffix.lower()=='.zip': side=path.with_suffix('.sha256')
    if not side.is_file(): return [issue('warning','CHECKSUM_ABSENT',path,'No matching .sha256 sidecar')]
    if side.stat().st_size>65536: return [issue('error','CHECKSUM_FORMAT',path,'Oversized checksum file')]
    lines=side.read_text(encoding='utf-8',errors='replace').splitlines()
    matches=[]
    for l in lines:
        m=re.fullmatch(r'([A-Fa-f0-9]{64})(?:[ \t]+\*?(.+))?',l.strip())
        if m and (m.group(2)==path.name or (m.group(2) is None and len(lines)==1)): matches.append(m.group(1).lower())
    if len(matches)!=1: return [issue('error','CHECKSUM_FORMAT',path,'Missing or ambiguous checksum for this filename')]
    if matches[0]!=actual: return [issue('error','CHECKSUM_MISMATCH',path,'SHA-256 differs from sidecar')]
    return []

def run(paths):
    artifacts=[]; findings=[]; patch_owners=collections.defaultdict(list); zip_owners=collections.defaultdict(list)
    for p in paths:
        try:
            if p.suffix.lower()=='.zip':
                meta,f,entries=scan_zip(p)
                for name,digest in entries.items(): zip_owners[name].append((str(p),digest))
            elif p.suffix.lower() in ('.patch','.diff'):
                meta,f,targets=scan_patch(p)
                for name in targets: patch_owners[name].append(str(p))
            else: findings.append(issue('error','UNSUPPORTED_INPUT',p,'Expected ZIP or Git patch')); continue
            artifacts.append(meta); findings.extend(f); findings.extend(check_hash(p,meta['sha256']))
        except OSError as e: findings.append(issue('error','READ_FAILURE',p,str(e)))
    for name,owners in sorted(patch_owners.items()):
        if len(owners)>1: findings.append(issue('warning','PATCH_OVERLAP',name,'; '.join(owners)))
    for name,owners in sorted(zip_owners.items()):
        if len({d for _,d in owners})>1: findings.append(issue('warning','ZIP_CONTENT_OVERLAP',name,'; '.join(p for p,_ in owners)))
    counts=collections.Counter(f['level'] for f in findings)
    return {'schema':1,'result':'BLOCKED' if counts['error'] else 'REVIEW' if counts['warning'] else 'STATIC_CHECKS_PASS', 'artifacts':artifacts,'counts':{'error':counts['error'],'warning':counts['warning']},'findings':findings,'not_verified':['Android compilation','APK signature','device behavior','patch applicability to actual base','merged manifest','dependency vulnerabilities']}

def main():
    ap=argparse.ArgumentParser(description=__doc__); ap.add_argument('inputs',nargs='+',type=Path); ap.add_argument('--json',type=Path); ap.add_argument('--strict',action='store_true',help='Warnings also fail the gate'); args=ap.parse_args()
    report=run(args.inputs); out=json.dumps(report,ensure_ascii=False,indent=2)
    if args.json:
        # Exclusive create prevents accidental input or previous report overwrite.
        try:
            with args.json.open('x',encoding='utf-8') as f: f.write(out+'\n')
        except OSError as e: print(f'Cannot write report: {e}',file=sys.stderr); return 2
    print(out)
    return 2 if report['counts']['error'] else 1 if args.strict and report['counts']['warning'] else 0
if __name__=='__main__': sys.exit(main())
