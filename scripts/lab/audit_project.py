#!/usr/bin/env python3
"""Local source/resource and exported SQLite schema checks; no Android runtime."""
import json, re, sqlite3, unittest, xml.etree.ElementTree as ET
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]
MAIN = ROOT / 'app/src/main'
ANDROID = '{http://schemas.android.com/apk/res/android}'

class ProjectChecks(unittest.TestCase):
    def test_xml_and_json_syntax(self):
        files = [p for p in (ROOT/'app').rglob('*') if p.is_file() and p.suffix in ('.xml','.json')]
        self.assertTrue(files)
        for p in files:
            with self.subTest(path=p.relative_to(ROOT)):
                ET.parse(p) if p.suffix == '.xml' else json.loads(p.read_text(encoding='utf-8'))
    def test_resource_references(self):
        symbols = set()
        for p in (MAIN/'res').rglob('*'):
            if not p.is_file(): continue
            kind = p.parent.name.split('-')[0]
            if kind == 'values':
                for node in ET.parse(p).getroot():
                    if node.get('name'): symbols.add((node.get('type', node.tag), node.get('name')))
            else: symbols.add((kind,p.stem))
        for p in list(MAIN.rglob('*.kt'))+list(MAIN.rglob('*.xml')):
            text = p.read_text(encoding='utf-8')
            refs = re.findall(r'(?<!android\.)(?<![\w.])R\.(drawable|font|string|xml|color|style)\.(\w+)',text)
            refs += re.findall(r'ru\.dikora\.app\.R\.(drawable|font|string|xml|color|style)\.(\w+)',text)
            if p.suffix == '.xml': refs += re.findall(r'@(?:\+)?(drawable|font|string|xml|color|style)/([\w.]+)',text)
            for kind,name in refs:
                with self.subTest(path=p.relative_to(ROOT),symbol=f'{kind}/{name}'):
                    self.assertIn((kind,name),symbols)
    def test_manifest_security_baseline(self):
        root=ET.parse(MAIN/'AndroidManifest.xml').getroot(); app=root.find('application')
        self.assertEqual(app.get(ANDROID+'label'),'DALVETER')
        self.assertEqual(app.get(ANDROID+'allowBackup'),'false')
        self.assertEqual(app.get(ANDROID+'usesCleartextTraffic'),'false')
        exported=[n.get(ANDROID+'name') for n in app if n.get(ANDROID+'exported')=='true']
        self.assertEqual(exported,['.MainActivity'])
        for n in app.findall('receiver'): self.assertEqual(n.get(ANDROID+'exported'),'false')
    def test_manifest_components_exist(self):
        app=ET.parse(MAIN/'AndroidManifest.xml').getroot().find('application')
        sources=list(MAIN.rglob('*.kt'))
        for node in app:
            name=node.get(ANDROID+'name','').split('.')[-1]
            if node.tag not in ('receiver','activity','service','provider'): continue
            self.assertTrue(any(re.search(r'\bclass\s+'+re.escape(name)+r'\b',p.read_text(encoding='utf-8')) for p in sources),name)
    def test_gradle_wrapper_structure(self):
        import zipfile
        wrapper=ROOT/'gradle/wrapper'
        self.assertRegex((wrapper/'gradle-wrapper.properties').read_text(),r'gradle-8\.9-bin\.zip')
        with zipfile.ZipFile(wrapper/'gradle-wrapper.jar') as jar:
            self.assertIsNone(jar.testzip()); self.assertIn('org/gradle/wrapper/GradleWrapperMain.class',jar.namelist())
    def test_native_build_is_offline_by_default(self):
        cmake = (MAIN/'cpp/CMakeLists.txt').read_text(encoding='utf-8')
        self.assertRegex(cmake, r'option\(DALVETER_OFFLINE_BUILD [^\n]+ ON\)')
        self.assertIn('-DDALVETER_OFFLINE_BUILD=ON', (ROOT/'app/build.gradle.kts').read_text(encoding='utf-8'))
    def setUp(self):
        self.db=sqlite3.connect(':memory:'); self.addCleanup(self.db.close)
        self.db.execute('PRAGMA foreign_keys=ON')
        schema=next((ROOT/'app/schemas').glob('*/1.json'))
        self.schema=json.loads(schema.read_text())['database']
        for e in self.schema['entities']:
            for stmt in [e['createSql']]+[i['createSql'] for i in e['indices']]:
                self.db.execute(stmt.replace('${TABLE_NAME}',e['tableName']))
        for stmt in self.schema['setupQueries']: self.db.execute(stmt)
    def outing(self, ident, slot=None):
        self.db.execute('INSERT INTO journal_outings(id,kind,title,startedAt,status,updatedAt,openSlot) VALUES(?,?,?,?,?,?,?)',(ident,'REST','test',1,'ACTIVE',1,slot))
    def event(self, ident, outing):
        self.db.execute('INSERT INTO journal_events(id,outingId,type,title,occurredAt) VALUES(?,?,?,?,?)',(ident,outing,'NOTE','test',1))
    def photo(self, ident, outing, event=None):
        self.db.execute('INSERT INTO journal_photos(id,outingId,eventId,localFileName,mimeType,addedAt) VALUES(?,?,?,?,?,?)',(ident,outing,event,'test.jpg','image/jpeg',1))
    def test_schema_integrity(self):
        self.assertEqual(self.db.execute('PRAGMA integrity_check').fetchone(),('ok',))
        self.assertEqual(self.db.execute('SELECT identity_hash FROM room_master_table WHERE id=42').fetchone(),(self.schema['identityHash'],))
    def test_single_open_slot(self):
        self.outing('a','open')
        with self.assertRaises(sqlite3.IntegrityError): self.outing('b','open')
        self.outing('c'); self.outing('d')
    def test_orphan_event_rejected(self):
        with self.assertRaises(sqlite3.IntegrityError): self.event('e','missing')
    def test_orphan_photo_rejected(self):
        self.outing('a')
        with self.assertRaises(sqlite3.IntegrityError): self.photo('p','a','missing')
    def test_cascade_delete(self):
        self.outing('a'); self.event('e','a'); self.photo('p','a','e')
        self.db.execute("DELETE FROM journal_outings WHERE id='a'")
        for table in ('journal_events','journal_photos'): self.assertEqual(self.db.execute(f'SELECT count(*) FROM {table}').fetchone(),(0,))
    def test_transaction_rollback(self):
        self.outing('a'); self.db.commit()
        self.event('e','a'); self.db.rollback()
        self.assertEqual(self.db.execute('SELECT count(*) FROM journal_events').fetchone(),(0,))
        self.assertEqual(self.db.execute('SELECT count(*) FROM journal_outings').fetchone(),(1,))
if __name__=='__main__': unittest.main(verbosity=2)
