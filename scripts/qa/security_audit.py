#!/usr/bin/env python3
"""Bounded, offline Android security/privacy source review; never execute project code."""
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
from android_audit import strip_comments, MAX_TEXT, MAX_READ

SENSITIVE = {'ACCESS_FINE_LOCATION','ACCESS_BACKGROUND_LOCATION','ACCESS_COARSE_LOCATION','BLUETOOTH_SCAN','BLUETOOTH_CONNECT','READ_CONTACTS','READ_PHONE_STATE','RECORD_AUDIO','CAMERA','MANAGE_EXTERNAL_STORAGE','READ_SMS','SEND_SMS','READ_CALL_LOG','BODY_SENSORS','READ_MEDIA_IMAGES','READ_MEDIA_VIDEO','READ_MEDIA_AUDIO'}
TEXT = {'.kt','.java','.kts','.gradle','.properties','.toml','.json','.xml','.yaml','.yml','.js','.ts','.env','.ini','.cfg','.txt'}
KEY = re.compile(r'''(?i)\b(?:api[_-]?key|client[_-]?secret|access[_-]?token|refresh[_-]?token|password|storePassword|keyPassword|secret[_-]?key)["']?\s*[:=]\s*["']([^"'\r\n]{4,})["']''')
PLACEHOLDER = re.compile(r'(?i)^(?:\$|\{|<|your[_ -]|example|sample|dummy|placeholder|changeme|replace[_ -]|test[_ -]|redacted|none|null|xxxx)')
RULES = [
 ('CLEARTEXT_URL',r'http://(?!schemas\.android\.com/|www\.w3\.org/|localhost\b|127\.0\.0\.1\b)','Cleartext URL literal; verify data and transport.'),
 ('WEBVIEW_FILE_ACCESS',r'\b(?:setAllowFileAccess(?:FromFileURLs)?|setAllowUniversalAccessFromFileURLs)\s*\(\s*true\s*\)|\ballow(?:FileAccess(?:FromFileURLs)?|UniversalAccessFromFileURLs)\s*=\s*true\b','WebView file access enabled; review content origin.'),
 ('WEBVIEW_JS_BRIDGE',r'\baddJavascriptInterface\s*\(','JavaScript bridge; review untrusted pages and exposed methods.'),
 ('WEBVIEW_SSL_PROCEED',r'\b(?:handler|sslErrorHandler)\s*\.\s*proceed\s*\(','Possible SSL error bypass; inspect callback.'),
 ('TLS_CUSTOM_TRUST',r'\b(?:X509TrustManager|HostnameVerifier)\b','Custom TLS trust/hostname logic; inspect implementation.'),
 ('WEAK_CRYPTO',r'\b(?:Cipher|MessageDigest)\s*\.\s*getInstance\s*\(\s*"(?:DES(?:ede)?(?:/[^"\n]*)?|RC4|ARCFOUR|AES/ECB[^"\n]*|MD5|SHA-?1)"','Legacy primitive or ECB; verify purpose (not necessarily security use).'),
 ('STATIC_IV',r'\bIvParameterSpec\s*\(\s*(?:byteArrayOf|ByteArray|new\s+byte\s*\[)','Potential fixed IV; review randomness and uniqueness.'),
 ('UNSAFE_RANDOM',r'\b(?:java\.util\.Random|kotlin\.random\.Random|Math\.random\s*\()','Non-cryptographic RNG; verify not used for secrets.'),
 ('WORLD_ACCESS',r'\bMODE_WORLD_(?:READABLE|WRITEABLE)\b','World-accessible file/preference mode; review.'),
 ('EXTERNAL_STORAGE',r'\b(?:getExternalStorageDirectory|getExternalStoragePublicDirectory|getExternalFilesDir)\s*\(','External storage use; review sensitive files and sharing.'),
 ('SENSITIVE_LOG',r'\b(?:Log\.[vdiewtf]|Timber\.[vdiew]|println|printStackTrace)\s*\([^\n]*(?:password|token|secret|latitude|longitude|location|coordinates|authorization)','Possible sensitive logging; review arguments.'),
 ('SQL_RAW',r'\b(?:rawQuery|execSQL)\s*\(','Raw SQL call; verify parameter binding.'),
 ('IMMUTABILITY_REVIEW',r'\bFLAG_MUTABLE\b','Mutable PendingIntent; verify necessity and explicit destination.'),
 ('DYNAMIC_CODE',r'\b(?:DexClassLoader|InMemoryDexClassLoader)\b','Dynamic code loading; review trust and integrity.'),
 ('CLIPBOARD',r'\b(?:setPrimaryClip|getPrimaryClip)\s*\(','Clipboard access; avoid sensitive data.'),
 ('TRACKING_SDK',r'\b(?:firebase-analytics|play-services-ads|appmetrica|adjust-android|appsflyer)\b','Possible analytics/advertising dependency; review disclosures and controls.'),
 ('UNENCRYPTED_PREFS',r'\b(?:getSharedPreferences|PreferenceManager\.getDefaultSharedPreferences)\s*\(','Preferences use; inspect whether secrets are stored without protection.'),
]
RULES = [(c,re.compile(p,re.I),d) for c,p,d in RULES]


def audit(path, strip_root=False):
    path=Path(path); findings=[]; skipped=[]; counts=collections.Counter(); permissions=set(); refs=[]; seen_xml=set(); total=0
    def add(level,code,name,detail,line=None):
        entry=issue(level,code,name,detail)
        if line is not None: entry['line']=line
        findings.append(entry)
    def finish():
        levels=collections.Counter(f['level'] for f in findings)
        return {'schema':1,'result':'BLOCKED' if levels['error'] else 'REVIEW' if levels['warning'] or skipped else 'STATIC_CHECKS_PASS', 'archive':path.name,'counts':{k:levels[k] for k in ('error','warning','info')},'coverage':dict(counts),'permissions':sorted(permissions),'skipped':skipped,'findings':findings,'not_verified':['merged manifest and build variants','runtime network traffic and TLS validation','actual data collection, consent, deletion and storage','dependency CVEs and transitive SDKs','hardware and Android OS behavior','legal compliance and RuStore acceptance']}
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
                name=raw[len(root):]; p=PurePosixPath(name); base=p.name.lower()
                if any(x in ('.git','.gradle','build','node_modules') for x in p.parts[:-1]):
                    counts['excluded_generated_or_vcs']+=1; continue
                if base in ('google-services.json','agconnect-services.json','.npmrc','.netrc','credentials.json','secrets.properties','id_rsa','id_ed25519') or base.endswith(('.pem','.key','.jks','.keystore','.p12','.pfx')) or base.startswith('.env') and base not in ('.env.example','.env.sample'):
                    add('warning','SENSITIVE_ARTIFACT_REVIEW',name,'Potential configuration, credentials or signing material; inspect locally.')
                if p.suffix.lower() not in TEXT and not base.startswith('.env'): continue
                i=z.getinfo(raw)
                if i.file_size>MAX_TEXT or total+i.file_size>MAX_READ:
                    skipped.append(name); add('warning','SOURCE_LIMIT',name,'Text inspection size limit reached'); continue
                data=z.read(i); total+=len(data)
                if hashlib.sha256(data).hexdigest()!=entries[raw]:
                    add('error','INPUT_CHANGED',name,'Content changed during audit'); return finish()
                counts['text_files']+=1
                if p.suffix.lower()=='.xml':
                    if b'<!DOCTYPE' in data.upper().replace(b'\x00',b'') or b'<!ENTITY' in data.upper().replace(b'\x00',b''):
                        add('error','XML_DTD',name,'DTD/entity declaration not allowed'); continue
                    try: x=ET.fromstring(data)
                    except ET.ParseError: add('warning','SECURITY_XML_INVALID',name,'Malformed or unsupported XML'); continue
                    counts['xml_files']+=1
                    if '/res/xml' in '/'+name: seen_xml.add((name.rsplit('/res/',1)[0],p.stem))
                    if base=='androidmanifest.xml':
                        counts['manifests']+=1
                        for tag in ('uses-permission','uses-permission-sdk-23'):
                            for perm in x.findall(tag):
                                v=perm.get(ANDROID+'name',''); permissions.add(v) if v else None
                                if v.removeprefix('android.permission.') in SENSITIVE: add('info','PRIVACY_PERMISSION_REVIEW',name,'Sensitive permission: '+v)
                        app=x.find('application')
                        if app is not None:
                            for attr,code in [('allowBackup','BACKUP_ENABLED'),('debuggable','DEBUGGABLE'),('usesCleartextTraffic','CLEARTEXT_ENABLED')]:
                                if app.get(ANDROID+attr)=='true': add('warning',code,name,'Explicit '+attr+' enabled; review release variant.')
                            if app.get(ANDROID+'allowBackup')!='false' and not any(app.get(ANDROID+a) for a in ('fullBackupContent','dataExtractionRules')): add('warning','BACKUP_POLICY_REVIEW',name,'No explicit backup exclusion policy or disable flag in this manifest.')
                            for attr in ('networkSecurityConfig','fullBackupContent','dataExtractionRules'):
                                v=app.get(ANDROID+attr,''); m=re.fullmatch(r'@xml/([a-z0-9_]+)',v)
                                if m: refs.append((name,name.rsplit('/',1)[0],m[1],attr))
                            for comp in app:
                                if comp.tag not in ('activity','activity-alias','service','receiver','provider'): continue
                                perm=comp.get(ANDROID+'permission',app.get(ANDROID+'permission',''))
                                if comp.get(ANDROID+'exported')=='true' and comp.tag=='provider' and not perm and not (comp.get(ANDROID+'readPermission') and comp.get(ANDROID+'writePermission')): add('warning','PROVIDER_ACCESS_REVIEW',name,'Exported provider without explicit access protection; inspect.')
                                if comp.tag=='provider' and comp.get(ANDROID+'grantUriPermissions')=='true': add('info','URI_GRANTS_REVIEW',name,'URI grants enabled; verify granted scope.')
                                for filt in comp.findall('intent-filter'):
                                    if any(c.get(ANDROID+'name')=='android.intent.category.BROWSABLE' for c in filt.findall('category')) and any(d.get(ANDROID+'scheme') in ('http','https') for d in filt.findall('data')) and filt.get(ANDROID+'autoVerify')!='true': add('warning','DEEPLINK_VERIFICATION_REVIEW',name,'Web deep link without explicit autoVerify; inspect validation.')
                    if x.tag=='network-security-config':
                        for el in x.iter():
                            if el.get('cleartextTrafficPermitted')=='true': add('warning','NETWORK_CLEARTEXT',name,'Network security configuration permits cleartext.')
                            if el.tag=='certificates' and el.get('src')=='user': add('warning','USER_CA_REVIEW',name,'User CA trusted; verify release vs debug scope.')
                            if el.tag=='certificates' and el.get('overridePins')=='true': add('warning','PIN_OVERRIDE_REVIEW',name,'Certificate source may override pins; review scope.')
                            if el.tag=='debug-overrides': add('info','DEBUG_TRUST_REVIEW',name,'Debug trust overrides present; verify release is not debuggable.')
                    if x.tag=='paths':
                        for el in x:
                            if el.tag=='root-path' or (el.tag in ('external-path','files-path','cache-path','external-files-path','external-cache-path','external-media-path') and el.get('path','').strip('/') in ('','.')): add('warning','FILE_PROVIDER_BROAD_PATH',name,'Potentially broad FileProvider path; limit to intended share directory.')
                    if x.tag in ('full-backup-content','data-extraction-rules'):
                        counts['backup_rule_files']+=1
                        for el in x.iter('include'):
                            if el.get('path','').strip('/') in ('','.'): add('warning','BACKUP_BROAD_INCLUDE',name,'Broad backup include; inspect exclusions and sensitive data.')
                try: txt=data.decode('utf-8-sig')
                except UnicodeError:
                    skipped.append(name); add('warning','TEXT_ENCODING',name,'Text not UTF-8; lexical checks skipped'); continue
                if p.suffix in ('.kt','.java','.kts','.gradle','.js','.ts'): txt=strip_comments(txt)
                for n,line in enumerate(txt.splitlines(),1):
                    if len(line)>65536:
                        skipped.append(f'{name}:{n}'); add('warning','LINE_LIMIT',name,'Long line skipped',n); continue
                    if any(not PLACEHOLDER.match(m[1]) for m in KEY.finditer(line)) or re.search(r'-----BEGIN (?:RSA |EC |OPENSSH |ENCRYPTED )?PRIVATE KEY-----',line):
                        add('warning','SECRET_LITERAL_REVIEW',name,'Possible hardcoded credential/private key; value intentionally omitted.',n)
                    if p.suffix in ('.kt','.java','.kts','.gradle','.js','.ts','.toml'):
                        for code,pattern,detail in RULES:
                            if pattern.search(line): add('warning',code,name,detail,n)
        for name,ss,key,attr in refs:
            if (ss,key) not in seen_xml: add('info','SECURITY_RESOURCE_UNRESOLVED',name,attr+' not found in same source set; may resolve via overlay/dependency.')
        if not counts['manifests']: add('warning','MANIFEST_NOT_FOUND',path.name,'No Android manifest inspected.')
        if sha256(path)!=meta['sha256']: add('error','INPUT_CHANGED',path.name,'Archive changed during inspection.')
    except (OSError,ValueError,RuntimeError,zipfile.BadZipFile,NotImplementedError,EOFError) as e:
        add('error','AUDIT_FAILURE',path.name,'Unable to complete scan: '+type(e).__name__)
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
