import tempfile
import unittest
import zipfile
from pathlib import Path
from android_audit import audit, literal_int, strip_comments

NS='xmlns:android="http://schemas.android.com/apk/res/android"'
MAN=f'<manifest {NS}><application><activity android:name=".Main" android:exported="true"><intent-filter><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity></application></manifest>'
BUILD='plugins { id("com.android.application") }\nandroid {\n compileSdk = 35\n minSdk = 23\n targetSdk = 35\n versionCode = 1\n}\n'
BASE={'settings.gradle.kts':'include(":app")','app/build.gradle.kts':BUILD,'app/src/main/AndroidManifest.xml':MAN,'app/src/main/res/values/strings.xml':'<resources><string name="app_name">DALVETER</string></resources>','app/src/main/java/Main.kt':'class Main','app/src/test/java/MainTest.kt':'class MainTest','gradle/wrapper/gradle-wrapper.properties':'distributionUrl=https\\://services.gradle.org/distributions/gradle.zip\ndistributionSha256Sum='+'a'*64}

class AndroidTests(unittest.TestCase):
    def run_audit(self, changes=None, remove=(), prefix='', strip=False):
        files=dict(BASE); files.update(changes or {})
        for k in remove: files.pop(k,None)
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'app.zip'
            with zipfile.ZipFile(p,'w') as z:
                for name,data in files.items(): z.writestr(prefix+name,data)
            return audit(p,strip)
    def codes(self,r): return {f['code'] for f in r['findings']}
    def test_clean(self):
        r=self.run_audit(); self.assertEqual(r['result'],'STATIC_CHECKS_PASS'); self.assertEqual(r['inventory']['modules'],['app']); self.assertEqual(r['inventory']['test_source_files'],{'test':1}); self.assertEqual(r['inventory']['production_source_files'],1)
    def test_bad_xml(self): self.assertIn('XML_INVALID',self.codes(self.run_audit({'app/src/main/res/values/strings.xml':'<resources>'})))
    def test_bad_manifest_root(self): self.assertIn('MANIFEST_ROOT',self.codes(self.run_audit({'app/src/main/AndroidManifest.xml':'<fake/>'})))
    def test_bad_values_root(self): self.assertIn('VALUES_ROOT',self.codes(self.run_audit({'app/src/main/res/values/strings.xml':'<fake/>'})))
    def test_dtd(self): self.assertIn('XML_DTD',self.codes(self.run_audit({'app/src/main/res/values/strings.xml':'<!DOCTYPE resources><resources/>'})))
    def test_traversal(self): self.assertEqual(self.run_audit({'../bad':'a'})['result'],'BLOCKED')
    def test_root(self): self.assertEqual(self.run_audit(prefix='root/',strip=True)['inventory']['modules'],['app'])
    def test_ambiguous_root(self): self.assertIn('ROOT_AMBIGUOUS',self.codes(self.run_audit(strip=True)))
    def test_missing_manifest(self): self.assertIn('MANIFEST_NOT_FOUND',self.codes(self.run_audit(remove=['app/src/main/AndroidManifest.xml'])))
    def test_missing_settings(self): self.assertIn('SETTINGS_NOT_FOUND',self.codes(self.run_audit(remove=['settings.gradle.kts'])))
    def test_missing_build(self): self.assertIn('BUILD_NOT_FOUND',self.codes(self.run_audit(remove=['app/build.gradle.kts'])))
    def test_missing_wrapper(self): self.assertIn('WRAPPER_NOT_FOUND',self.codes(self.run_audit(remove=['gradle/wrapper/gradle-wrapper.properties'])))
    def test_missing_test(self): self.assertIn('TEST_SOURCES_NOT_FOUND',self.codes(self.run_audit(remove=['app/src/test/java/MainTest.kt'])))
    def test_permissions(self):
        r=self.run_audit({'app/src/main/AndroidManifest.xml':f'<manifest {NS}><uses-permission android:name="android.permission.CAMERA"/><application/></manifest>'}); self.assertIn('PERMISSION_REVIEW',self.codes(r)); self.assertEqual(r['result'],'STATIC_CHECKS_PASS')
    def test_permission_no_name(self): self.assertIn('PERMISSION_NAME',self.codes(self.run_audit({'app/src/main/AndroidManifest.xml':'<manifest><uses-permission/></manifest>'})))
    def test_component_no_name(self): self.assertIn('COMPONENT_NAME',self.codes(self.run_audit({'app/src/main/AndroidManifest.xml':'<manifest><application><activity/></application></manifest>'})))
    def test_exported_activity(self): self.assertIn('EXPORTED_ACTIVITY_REVIEW',self.codes(self.run_audit({'app/src/main/AndroidManifest.xml':f'<manifest {NS}><application><activity android:name=".A" android:exported="true"/></application></manifest>'})))
    def test_authorities(self): self.assertIn('PROVIDER_AUTHORITIES',self.codes(self.run_audit({'app/src/main/AndroidManifest.xml':f'<manifest {NS}><application><provider android:name=".P"/></application></manifest>'})))
    def test_duplicate_component(self): self.assertIn('COMPONENT_DUPLICATE',self.codes(self.run_audit({'app/src/main/AndroidManifest.xml':f'<manifest {NS}><application><activity android:name=".A"/><activity android:name=".A"/></application></manifest>'})))
    def test_duplicate_resource(self): self.assertIn('RESOURCE_DUPLICATE_REVIEW',self.codes(self.run_audit({'app/src/main/res/values/other.xml':BASE['app/src/main/res/values/strings.xml']})))
    def test_translation_not_duplicate(self): self.assertNotIn('RESOURCE_DUPLICATE_REVIEW',self.codes(self.run_audit({'app/src/main/res/values-ru/strings.xml':BASE['app/src/main/res/values/strings.xml']})))
    def test_overlay_not_duplicate(self): self.assertNotIn('RESOURCE_DUPLICATE_REVIEW',self.codes(self.run_audit({'app/src/debug/res/values/strings.xml':BASE['app/src/main/res/values/strings.xml']})))
    def test_resource_reference(self): self.assertIn('RESOURCE_REFERENCE_UNRESOLVED',self.codes(self.run_audit({'app/src/main/res/layout/main.xml':f'<TextView {NS} android:text="@string/missing"/>'})))
    def test_resource_defined(self): self.assertNotIn('RESOURCE_REFERENCE_UNRESOLVED',self.codes(self.run_audit({'app/src/main/res/layout/main.xml':f'<TextView {NS} android:text="@string/app_name"/>'})))
    def test_external_resource(self): self.assertNotIn('RESOURCE_REFERENCE_UNRESOLVED',self.codes(self.run_audit({'app/src/main/res/layout/main.xml':f'<TextView {NS} android:text="@android:string/ok"/>'})))
    def test_id_reference(self): self.assertNotIn('RESOURCE_REFERENCE_UNRESOLVED',self.codes(self.run_audit({'app/src/main/res/layout/main.xml':f'<View {NS} android:id="@+id/foo" android:labelFor="@id/foo"/>'})))
    def test_filename(self): self.assertIn('RESOURCE_FILENAME',self.codes(self.run_audit({'app/src/main/res/drawable/Bad.png':b'png'})))
    def test_ninepatch(self): self.assertNotIn('RESOURCE_FILENAME',self.codes(self.run_audit({'app/src/main/res/drawable/card.9.png':b'png'})))
    def test_dynamic(self): self.assertIn('DYNAMIC_DEPENDENCY',self.codes(self.run_audit({'app/build.gradle.kts':BUILD+'implementation("a:b:1.+")'})))
    def test_dynamic_comment(self): self.assertNotIn('DYNAMIC_DEPENDENCY',self.codes(self.run_audit({'app/build.gradle.kts':BUILD+'// implementation("a:b:1.+")'})))
    def test_local(self): self.assertIn('MAVEN_LOCAL',self.codes(self.run_audit({'settings.gradle.kts':'repositories { mavenLocal() }'})))
    def test_http(self): self.assertIn('HTTP_REPOSITORY_REVIEW',self.codes(self.run_audit({'settings.gradle.kts':'maven { url = uri("http://example.test") }'})))
    def test_wrapper(self):
        r=self.run_audit({'gradle/wrapper/gradle-wrapper.properties':'distributionUrl=http\\://example.test/gradle.zip'}); self.assertTrue({'WRAPPER_URL_REVIEW','WRAPPER_HASH_MISSING'}<=self.codes(r))
    def test_sdk_order(self): self.assertIn('SDK_ORDER_REVIEW',self.codes(self.run_audit({'app/build.gradle.kts':BUILD.replace('minSdk = 23','minSdk = 36')})))
    def test_version(self): self.assertIn('VERSION_CODE_REVIEW',self.codes(self.run_audit({'app/build.gradle.kts':BUILD.replace('versionCode = 1','versionCode = 0')})))
    def test_literals(self): self.assertEqual(literal_int('minSdk(24)','minSdk'),24); self.assertIsNone(literal_int('minSdk = libs.sdk','minSdk')); self.assertIsNone(literal_int('minSdk = 23\nminSdk = 24','minSdk'))
    def test_comment_parser(self): self.assertIn('https://example.test',strip_comments('url="https://example.test" // comment')); self.assertNotIn('comment',strip_comments('/* comment */'))
    def test_encoding(self): self.assertIn('TEXT_ENCODING',self.codes(self.run_audit({'settings.gradle.kts':b'\xff'})))
    def test_size_limit(self): self.assertIn('SOURCE_LIMIT',self.codes(self.run_audit({'settings.gradle.kts':b' '* (2*1024**2+1) + b'x'})))
    def test_no_sdk_claim(self): self.assertIn('actual test execution on Android',self.run_audit()['not_verified'])

    def test_duplicate_in_one_file(self): self.assertIn('RESOURCE_DUPLICATE_REVIEW',self.codes(self.run_audit({'app/src/main/res/values/strings.xml':'<resources><string name="a">1</string><string name="a">2</string></resources>'})))
