#!/usr/bin/env python3
"""Read-only static Android source audit for a validated ZIP. No Gradle execution."""
import argparse
import collections
import hashlib
import json
import re
import sys
import zipfile
from pathlib import Path, PurePosixPath
from xml.etree import ElementTree as ET
from dalveter_qa import ANDROID, scan_zip, sha256, issue

MAX_TEXT = 2 * 1024**2
MAX_READ = 64 * 1024**2
GRADLE_NAMES = {'build.gradle', 'build.gradle.kts', 'settings.gradle', 'settings.gradle.kts'}
SENSITIVE_PERMISSIONS = {'ACCESS_FINE_LOCATION','ACCESS_BACKGROUND_LOCATION','CAMERA','RECORD_AUDIO','READ_CONTACTS','READ_PHONE_STATE','MANAGE_EXTERNAL_STORAGE','BLUETOOTH_SCAN','BLUETOOTH_CONNECT','POST_NOTIFICATIONS'}
RESOURCE = re.compile(r'^@(?:(\w+(?:\.\w+)*):)?([a-z][a-z0-9_]*)/([A-Za-z_][A-Za-z0-9_.]*)$')
RES_PATH = re.compile(r'^(.*?)(?:^|/)src/([^/]+)/res/([^/]+)/([^/]+)$')
MANIFEST_PATH = re.compile(r'^(.*?)(?:^|/)src/([^/]+)/AndroidManifest\.xml$')

def strip_comments(s):
    # Preserve quoted strings and newlines; not a full Kotlin/Groovy parser.
    pattern = r'''"""[\s\S]*?"""|\'\'\'[\s\S]*?\'\'\'|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|/\*[\s\S]*?\*/|//[^\n]*'''
    return re.sub(pattern, lambda m: re.sub(r'[^\n]', ' ', m[0]) if m[0].startswith(('//','/*')) else m[0], s)

def literal_int(text,key):
    matches = re.findall(r'(?m)^\s*'+key+r'\s*(?:=\s*|\(\s*|\s+)(\d+)\s*\)?\s*;?\s*(?://.*)?$',text)
    return int(matches[0]) if len(set(matches)) == 1 and len(matches[0]) <= 9 else None

def audit(path, strip_root=False):
    path=Path(path); findings=[]; modules={}; resources=collections.defaultdict(set); refs=[]; declarations=collections.defaultdict(list)
    manifests=[]; builds=[]; tests=collections.Counter(); skipped=[]; parsed=0; total_read=0; source_files=0; settings=[]; wrapper=False
    def add(level,code,name,detail): findings.append(issue(level,code,name,detail))
    def finish():
        counts=collections.Counter(f['level'] for f in findings)
        return {'schema':1,'result':'BLOCKED' if counts['error'] else 'REVIEW' if counts['warning'] or skipped else 'STATIC_CHECKS_PASS', 'archive':path.name,'counts':{k:counts[k] for k in ('error','warning','info')},'inventory':{'modules':sorted(modules),'manifests':manifests,'build_files':builds,'settings':settings,'wrapper_properties':wrapper,'resource_keys':sum(map(len,resources.values())),'xml_parsed':parsed,'test_source_files':dict(sorted(tests.items())),'production_source_files':source_files,'skipped':skipped},'findings':findings,'not_verified':['Gradle configuration or build','dependency resolution and vulnerabilities','merged manifests and resource linking','runtime permissions','actual test execution on Android','APK signing and RuStore acceptance']}
    try:
        meta,pre,entries=scan_zip(path); findings.extend(pre)
        if any(f['level']=='error' for f in pre): return finish()
        if not entries: add('error','EMPTY_PROJECT',path.name,'No files in archive'); return finish()
        root=''
        if strip_root:
            roots={n.split('/')[0] for n in entries}
            if len(roots)!=1 or any('/' not in n for n in entries):
                add('error','ROOT_AMBIGUOUS',path.name,'Expected exactly one enclosing directory'); return finish()
            root=next(iter(roots))+'/'
        with zipfile.ZipFile(path) as z:
            for raw in sorted(entries):
                name=raw[len(root):]; p=PurePosixPath(name); parts=p.parts; base=p.name
                if any(x in ('.git','.gradle','build','node_modules') for x in parts[:-1]): continue
                if base=='gradle-wrapper.properties' and name.endswith('gradle/wrapper/gradle-wrapper.properties'): wrapper=True
                if p.suffix in ('.kt','.java') and 'src' in parts:
                    idx=parts.index('src'); ss=parts[idx+1] if idx+1<len(parts) else ''
                    if ss in ('test','androidTest'): tests[ss]+=1
                    elif ss=='main': source_files+=1
                res=RES_PATH.fullmatch(name); man=MANIFEST_PATH.fullmatch(name)
                if res:
                    module,ss,folder,filename=res.groups(); typ=folder.split('-')[0]; modules.setdefault(module or '.',{})
                    if typ!='values':
                        key=filename.split('.')[0] if filename.endswith('.9.png') else PurePosixPath(filename).stem
                        if not re.fullmatch('[a-z][a-z0-9_]*',key): add('warning','RESOURCE_FILENAME',name,'Invalid file-based Android resource name')
                        resources[module].add((typ,key))
                relevant=bool(man or (res and p.suffix=='.xml') or base in GRADLE_NAMES or base=='gradle-wrapper.properties' or base=='libs.versions.toml')
                if not relevant: continue
                info=z.getinfo(raw)
                if info.file_size>MAX_TEXT or total_read+info.file_size>MAX_READ:
                    skipped.append(name); add('warning','SOURCE_LIMIT',name,'Text inspection size limit reached'); continue
                data=z.read(info); total_read+=len(data)
                if hashlib.sha256(data).hexdigest()!=entries[raw]:
                    add('error','INPUT_CHANGED',name,'Content changed during audit'); return finish()
                if man or res:
                    if b'<!DOCTYPE' in data.upper().replace(b'\x00',b'') or b'<!ENTITY' in data.upper().replace(b'\x00',b''):
                        add('error','XML_DTD',name,'DTD/entity declaration not allowed'); continue
                    try: xml=ET.fromstring(data); parsed+=1
                    except ET.ParseError: add('error','XML_INVALID',name,'Malformed XML'); continue
                    if man:
                        module,ss=man.groups(); modules.setdefault(module or '.',{}); app=xml.find('application')
                        if xml.tag!='manifest': add('error','MANIFEST_ROOT',name,'Expected manifest root')
                        perms=[]
                        for tag in ('uses-permission','uses-permission-sdk-23'):
                            for perm in xml.findall(tag):
                                v=perm.get(ANDROID+'name',''); perms.append(v)
                                if not v: add('error','PERMISSION_NAME',name,'Permission without name')
                        for v in sorted(set(perms)):
                            if v.removeprefix('android.permission.') in SENSITIVE_PERMISSIONS: add('info','PERMISSION_REVIEW',name,v)
                        components=[]
                        if app is not None:
                            for c in app:
                                if c.tag not in ('activity','activity-alias','service','receiver','provider'): continue
                                component=c.get(ANDROID+'name',''); components.append((c.tag,component))
                                if not component: add('error','COMPONENT_NAME',name,'Component without name: '+c.tag)
                                if c.get(ANDROID+'exported')=='true' and c.tag in ('activity','activity-alias') and not any('android.intent.category.LAUNCHER'==x.get(ANDROID+'name') for x in c.findall('intent-filter/category')) and not (c.get(ANDROID+'permission') or app.get(ANDROID+'permission')):
                                    add('warning','EXPORTED_ACTIVITY_REVIEW',name,component)
                                if c.tag=='provider' and not c.get(ANDROID+'authorities'): add('warning','PROVIDER_AUTHORITIES',name,component)
                            for (tag,component),count in collections.Counter(components).items():
                                if component and count>1: add('warning','COMPONENT_DUPLICATE',name,tag+': '+component)
                        manifests.append({'path':name,'module':module or '.', 'source_set':ss,'permissions':sorted(set(perms)),'components':len(components),'application':app is not None})
                    elif res:
                        module,ss,folder,_=res.groups()
                        if folder.split('-')[0]=='values':
                            if xml.tag!='resources': add('error','VALUES_ROOT',name,'Expected resources root'); continue
                            for child in xml:
                                typ=child.get('type') if child.tag=='item' else child.tag
                                key=child.get('name')
                                if not key or not typ or typ in ('public','eat-comment','skip'): continue
                                if typ in ('string-array','integer-array'): typ='array'
                                resources[module].add((typ,key))
                                if typ!='declare-styleable': declarations[(module,ss,folder,typ,key)].append(name)
                    module= (man or res).group(1)
                    for el in xml.iter():
                        for val in list(el.attrib.values())+[el.text or '']:
                            val=val.strip()
                            if val.startswith('@+id/'):
                                resources[module].add(('id',val[5:])); continue
                            m=RESOURCE.fullmatch(val)
                            if m and m[1] is None: refs.append((module,name,m[2],m[3]))
                    continue
                try: txt=data.decode('utf-8-sig')
                except UnicodeError: add('warning','TEXT_ENCODING',name,'Not UTF-8'); skipped.append(name); continue
                if base.startswith('settings.gradle'): settings.append(name)
                if base=='gradle-wrapper.properties':
                    url=re.search(r'(?m)^\s*distributionUrl\s*=\s*(.+)$',txt)
                    if not url: add('warning','WRAPPER_URL_MISSING',name,'distributionUrl not found')
                    elif not url[1].replace('\\:',':').startswith('https://'): add('warning','WRAPPER_URL_REVIEW',name,'Distribution URL is not HTTPS')
                    if not re.search(r'(?m)^\s*distributionSha256Sum\s*=\s*[a-fA-F0-9]{64}\s*$',txt): add('warning','WRAPPER_HASH_MISSING',name,'No literal distribution SHA-256 pin')
                if base in GRADLE_NAMES or base=='libs.versions.toml':
                    clean=strip_comments(txt) if base!='libs.versions.toml' else re.sub(r'(?m)^\s*#.*$','',txt)
                    for pattern,code,detail in [(r'''['"](?:[\w.-]+:){2}(?:[^'"\s]*\+|latest\.(?:release|integration))['"]''','DYNAMIC_DEPENDENCY','Dynamic Maven version; review reproducibility'),(r'\bmavenLocal\s*\(','MAVEN_LOCAL','Local Maven repository; review reproducibility'),(r'''['"]http://[^'"\s]+['"]''','HTTP_REPOSITORY_REVIEW','HTTP literal; review repository configuration')]:
                        if re.search(pattern,clean): add('warning',code,name,detail)
                    if base.startswith('build.gradle'):
                        module=str(p.parent); is_android=bool(re.search(r'com\.android\.(?:application|library)|\bandroid\s*\{',clean))
                        vals={k:literal_int(clean,k) for k in ('compileSdk','minSdk','targetSdk','versionCode')}
                        if is_android:
                            modules.setdefault(module or '.',{})
                            for lo,hi in [('minSdk','targetSdk'),('minSdk','compileSdk'),('targetSdk','compileSdk')]:
                                if vals[lo] is not None and vals[hi] is not None and vals[lo]>vals[hi]: add('warning','SDK_ORDER_REVIEW',name,lo+' exceeds '+hi+' in literal declarations')
                            if vals['versionCode'] is not None and vals['versionCode']<1: add('warning','VERSION_CODE_REVIEW',name,'Literal versionCode below 1')
                        builds.append({'path':name,'android_literal_detected':is_android,'literals':vals})
        if sha256(path)!=meta['sha256']: add('error','INPUT_CHANGED',path.name,'Archive changed during inspection')
        for (module,ss,folder,typ,key),names in sorted(declarations.items()):
            if len(names)>1: add('warning','RESOURCE_DUPLICATE_REVIEW',', '.join(sorted(set(names))),f'{module}:{ss}:{folder}:{typ}/{key}')
        all_keys=set().union(*resources.values()) if resources else set()
        for module,name,typ,key in sorted(set(refs)):
            if (typ,key) not in all_keys: add('info','RESOURCE_REFERENCE_UNRESOLVED',name,f'@{typ}/{key}: may be supplied by a dependency, generated source or overlay')
        if not manifests: add('warning','MANIFEST_NOT_FOUND',path.name,'No conventional src/<sourceSet>/AndroidManifest.xml found')
        if not settings: add('warning','SETTINGS_NOT_FOUND',path.name,'Gradle settings file not found')
        if not builds: add('warning','BUILD_NOT_FOUND',path.name,'No build.gradle(.kts) found')
        if not wrapper: add('warning','WRAPPER_NOT_FOUND',path.name,'Gradle wrapper properties not found')
        if not tests: add('warning','TEST_SOURCES_NOT_FOUND',path.name,'No conventional test/androidTest Java or Kotlin source files found')
    except (OSError,ValueError,RuntimeError,zipfile.BadZipFile,NotImplementedError) as e: add('error','AUDIT_FAILURE',path.name,str(e))
    return finish()

def main():
    ap=argparse.ArgumentParser(description=__doc__); ap.add_argument('archive',type=Path); ap.add_argument('--strip-root',action='store_true'); ap.add_argument('--strict',action='store_true'); ap.add_argument('--json',type=Path); a=ap.parse_args()
    r=audit(a.archive,a.strip_root); out=json.dumps(r,ensure_ascii=True,indent=2)
    if a.json:
        try:
            with a.json.open('x',encoding='utf-8') as f: f.write(out+'\n')
        except OSError as e: print(e,file=sys.stderr); return 2
    print(out); return 2 if r['result']=='BLOCKED' else 1 if a.strict and r['result']=='REVIEW' else 0
if __name__=='__main__': sys.exit(main())
