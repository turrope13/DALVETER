#!/usr/bin/env python3
"""Import the pinned Gradle distribution from a local ZIP; no network or execution."""
import argparse
import hashlib
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import stat
import zipfile

ROOT = Path(__file__).resolve().parents[2]
MAX_BYTES = 1024**3
MAX_ENTRIES = 10000


def pin(properties):
    p = dict(line.split('=', 1) for line in properties.splitlines() if '=' in line and not line.startswith('#'))
    url=p['distributionUrl'].replace('\\:', ':')
    m=re.fullmatch(r'https://services\.gradle\.org/distributions/(gradle-\d+\.\d+(?:\.\d+)?)-bin\.zip',url)
    digest=p.get('distributionSha256Sum','')
    if not m or not re.fullmatch('[a-f0-9]{64}',digest): raise ValueError('Unsupported or unpinned Gradle distribution')
    return m.group(1),digest


def extract_verified(archive, target, root_name, expected):
    target=Path(target)
    if not re.fullmatch(r'gradle-\d+\.\d+(?:\.\d+)?',root_name) or not re.fullmatch('[a-f0-9]{64}',expected):
        raise ValueError('Invalid distribution pin')
    if not target.parent.is_dir() or target.exists() or target.is_symlink():
        raise ValueError('Destination must be new, under an existing private directory')
    with Path(archive).open('rb') as f:
        if os.fstat(f.fileno()).st_size>MAX_BYTES: raise ValueError('Archive size limit')
        if hashlib.file_digest(f,'sha256').hexdigest()!=expected: raise ValueError('SHA-256 mismatch')
        f.seek(0)
        with zipfile.ZipFile(f) as z:
            entries=z.infolist()
            if not entries or len(entries)>MAX_ENTRIES or sum(i.file_size for i in entries)>MAX_BYTES:
                raise ValueError('ZIP limits exceeded')
            seen=set(); names=set()
            for i in entries:
                name=i.filename.rstrip('/') if i.is_dir() else i.filename
                p=PurePosixPath(name)
                mode=(i.external_attr>>16)&0xffff
                kind=stat.S_IFMT(mode)
                if (not name or p.is_absolute() or p.as_posix()!=name or '\\' in name or ':' in name or
                    '..' in p.parts or not p.parts or p.parts[0]!=root_name or len(p.parts)>24 or
                    kind not in (0,stat.S_IFDIR if i.is_dir() else stat.S_IFREG) or i.flag_bits & 1):
                    raise ValueError('Unsafe ZIP entry')
                folded=name.casefold()
                if folded in seen: raise ValueError('Duplicate ZIP entry')
                seen.add(folded)
                if not i.is_dir(): names.add(name)
            if root_name+'/bin/gradle' not in names or not any(n.startswith(root_name+'/lib/') and n.endswith('.jar') for n in names):
                raise ValueError('Missing Gradle executable or libraries')
            for n in names:
                if any('/'.join(n.split('/')[:j]) in names for j in range(1,len(n.split('/')))):
                    raise ValueError('File/directory collision')
            # mkdir is exclusive: never overwrite an existing cache. Cleanup only our new directory.
            target.mkdir(mode=0o700)
            try:
                for i in entries:
                    dest=target.joinpath(*PurePosixPath(i.filename).parts)
                    if i.is_dir(): dest.mkdir(parents=True,exist_ok=True); continue
                    dest.parent.mkdir(parents=True,exist_ok=True)
                    with z.open(i) as src,dest.open('xb') as out: shutil.copyfileobj(src,out,1024*1024)
                    dest.chmod(0o700 if ((i.external_attr>>16)&0o111 or i.filename==root_name+'/bin/gradle') else 0o600)
                # Verify the same archive again to detect changes during extraction.
                f.seek(0)
                if hashlib.file_digest(f,'sha256').hexdigest()!=expected: raise ValueError('Archive changed during import')
            except BaseException:
                shutil.rmtree(target)
                raise
    return target/root_name/'bin/gradle'


def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('archive',type=Path);p.add_argument('destination',type=Path);a=p.parse_args()
    name,digest=pin((ROOT/'gradle/wrapper/gradle-wrapper.properties').read_text())
    executable=extract_verified(a.archive,a.destination,name,digest)
    print('Verified distribution imported:',executable)
    print('Not executed; Android SDK and dependency cache must be checked separately.')

if __name__=='__main__': main()
