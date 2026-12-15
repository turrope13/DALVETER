import json
import tempfile
import unittest
import zipfile
from pathlib import Path
from security_audit import audit

NS='xmlns:android="http://schemas.android.com/apk/res/android"'
MAN='app/src/main/AndroidManifest.xml'
SRC='app/src/main/java/Main.kt'
XML='app/src/main/res/xml/'

def manifest(attrs='',body='',perms=''):
    return f'<manifest {NS}>{perms}<application android:allowBackup="false" {attrs}>{body}</application></manifest>'

class SecurityTests(unittest.TestCase):
    def run_audit(self, changes=None, prefix='', strip=False):
        files={MAN:manifest(),SRC:'class Main'}; files.update(changes or {})
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'app.zip'
            with zipfile.ZipFile(p,'w') as z:
                for name,data in files.items(): z.writestr(prefix+name,data)
            return audit(p,strip)
    def assert_code(self,code,changes):
        r=self.run_audit(changes); self.assertIn(code,{f['code'] for f in r['findings']}); return r
    def test_clean(self): self.assertEqual(self.run_audit()['result'],'STATIC_CHECKS_PASS')
    def test_wrapped(self): self.assertEqual(self.run_audit(prefix='root/',strip=True)['result'],'STATIC_CHECKS_PASS')
    def test_ambiguous(self): self.assertEqual(self.run_audit({'settings.gradle.kts':'include(":app")'},strip=True)['result'],'BLOCKED')
    def test_path(self): self.assertEqual(self.run_audit({'../bad':'a'})['result'],'BLOCKED')
    def test_backup_enabled(self): self.assert_code('BACKUP_ENABLED',{MAN:f'<manifest {NS}><application android:allowBackup="true"/></manifest>'})
    def test_backup_default(self): self.assert_code('BACKUP_POLICY_REVIEW',{MAN:'<manifest><application/></manifest>'})
    def test_debuggable(self): self.assert_code('DEBUGGABLE',{MAN:manifest('android:debuggable="true"')})
    def test_cleartext(self): self.assert_code('CLEARTEXT_ENABLED',{MAN:manifest('android:usesCleartextTraffic="true"')})
    def test_permission_info(self):
        r=self.assert_code('PRIVACY_PERMISSION_REVIEW',{MAN:manifest(perms='<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"/>')}); self.assertEqual(r['result'],'STATIC_CHECKS_PASS')
    def test_provider(self): self.assert_code('PROVIDER_ACCESS_REVIEW',{MAN:manifest(body='<provider android:name=".P" android:exported="true"/>')})
    def test_provider_protected(self):
        r=self.run_audit({MAN:manifest(body='<provider android:name=".P" android:exported="true" android:permission="custom"/>')}); self.assertNotIn('PROVIDER_ACCESS_REVIEW',{f['code'] for f in r['findings']})
    def test_uri_grant(self): self.assert_code('URI_GRANTS_REVIEW',{MAN:manifest(body='<provider android:grantUriPermissions="true"/>')})
    def test_deep_link(self): self.assert_code('DEEPLINK_VERIFICATION_REVIEW',{MAN:manifest(body='<activity><intent-filter><category android:name="android.intent.category.BROWSABLE"/><data android:scheme="https"/></intent-filter></activity>')})
    def test_network(self): self.assert_code('NETWORK_CLEARTEXT',{XML+'network.xml':'<network-security-config><base-config cleartextTrafficPermitted="true"/></network-security-config>'})
    def test_user_ca(self): self.assert_code('USER_CA_REVIEW',{XML+'network.xml':'<network-security-config><trust-anchors><certificates src="user"/></trust-anchors></network-security-config>'})
    def test_pin(self): self.assert_code('PIN_OVERRIDE_REVIEW',{XML+'network.xml':'<network-security-config><certificates src="system" overridePins="true"/></network-security-config>'})
    def test_debug_ca(self): self.assert_code('DEBUG_TRUST_REVIEW',{XML+'network.xml':'<network-security-config><debug-overrides/></network-security-config>'})
    def test_broad_path(self): self.assert_code('FILE_PROVIDER_BROAD_PATH',{XML+'paths.xml':'<paths><root-path name="all" path="/"/></paths>'})
    def test_narrow_path(self): self.assertEqual(self.run_audit({XML+'paths.xml':'<paths><files-path name="share" path="exports/"/></paths>'})['result'],'STATIC_CHECKS_PASS')
    def test_backup_rules(self): self.assert_code('BACKUP_BROAD_INCLUDE',{XML+'backup.xml':'<data-extraction-rules><cloud-backup><include domain="file" path="."/></cloud-backup></data-extraction-rules>'})
    def test_missing_ref(self): self.assert_code('SECURITY_RESOURCE_UNRESOLVED',{MAN:manifest('android:networkSecurityConfig="@xml/network"')})
    def test_resolved_ref(self): self.assertEqual(self.run_audit({MAN:manifest('android:networkSecurityConfig="@xml/network"'),XML+'network.xml':'<network-security-config/>'})['result'],'STATIC_CHECKS_PASS')
    def test_secret_redaction(self):
        secret='FakeCredential123456'; r=self.assert_code('SECRET_LITERAL_REVIEW',{SRC:f'val apiKey = "{secret}"'}); self.assertNotIn(secret,json.dumps(r)); self.assertEqual(next(f for f in r['findings'] if f['code']=='SECRET_LITERAL_REVIEW')['line'],1)
    def test_placeholder(self): self.assertEqual(self.run_audit({SRC:'val apiKey = "YOUR_API_KEY"'})['result'],'STATIC_CHECKS_PASS')
    def test_secret_json(self): self.assert_code('SECRET_LITERAL_REVIEW',{'config.json':'{"client_secret":"fake-value-1234"}'})
    def test_private_key(self): self.assert_code('SECRET_LITERAL_REVIEW',{'sample.txt':'-----BEGIN PRIVATE KEY-----\nSYNTHETIC\n-----END PRIVATE KEY-----'})
    def test_sensitive_file(self): self.assert_code('SENSITIVE_ARTIFACT_REVIEW',{'credentials.json':'{}'})
    def test_comment(self): self.assertEqual(self.run_audit({SRC:'// val apiKey = "fake-credential"\n/* Log.d("x", token) */'})['result'],'STATIC_CHECKS_PASS')
    def test_dtd(self): self.assertEqual(self.run_audit({XML+'x.xml':'<!DOCTYPE paths><paths/>'})['result'],'BLOCKED')
    def test_invalid_xml(self): self.assert_code('SECURITY_XML_INVALID',{XML+'x.xml':'<paths>'})
    def test_bad_encoding(self): self.assert_code('TEXT_ENCODING',{SRC:b'\xff'})
    def test_line_limit(self): self.assert_code('LINE_LIMIT',{SRC:'x'*65537})
    def test_file_limit(self): self.assert_code('SOURCE_LIMIT',{SRC:'x'*(2*1024**2+1)})
    def test_exclude_generated(self): self.assertEqual(self.run_audit({'app/build/generated/Main.kt':'val apiKey = "fake-credential"'})['result'],'STATIC_CHECKS_PASS')

# One separately counted regression per lexical detector.
CASES={
 'CLEARTEXT_URL':'val url = "http://example.test/"',
 'WEBVIEW_FILE_ACCESS':'settings.allowFileAccess = true',
 'WEBVIEW_JS_BRIDGE':'view.addJavascriptInterface(bridge, "test")',
 'WEBVIEW_SSL_PROCEED':'handler.proceed()',
 'TLS_CUSTOM_TRUST':'class Trust : X509TrustManager',
 'WEAK_CRYPTO':'Cipher.getInstance("AES/ECB/PKCS5Padding")',
 'STATIC_IV':'IvParameterSpec(ByteArray(16))',
 'UNSAFE_RANDOM':'java.util.Random()',
 'WORLD_ACCESS':'MODE_WORLD_READABLE',
 'EXTERNAL_STORAGE':'getExternalFilesDir(null)',
 'SENSITIVE_LOG':'Log.d("test", latitude)',
 'SQL_RAW':'db.rawQuery(query, args)',
 'IMMUTABILITY_REVIEW':'PendingIntent.FLAG_MUTABLE',
 'DYNAMIC_CODE':'DexClassLoader(path, null, null, parent)',
 'CLIPBOARD':'clipboard.setPrimaryClip(clip)',
 'TRACKING_SDK':'implementation("x:firebase-analytics:1")',
 'UNENCRYPTED_PREFS':'getSharedPreferences("test", 0)',
}
for code,sample in CASES.items():
    def test(self,code=code,sample=sample): self.assert_code(code,{SRC:sample})
    setattr(SecurityTests,'test_rule_'+code.lower(),test)
