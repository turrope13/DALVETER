"""Exact production trigger SQL on the exported Room schema."""
from pathlib import Path
import re, sqlite3, unittest
import test_journal_sqlite_audit as schema_tests
from journal_sqlite_audit import audit
SOURCE = Path(__file__).resolve().parents[2] / 'app/src/main/java/ru/dikora/app/data/journal/JournalWriteGuards.kt'
SQL = re.findall(r'"""(CREATE TRIGGER.*?)"""', SOURCE.read_text(), re.S)
def install(db):
    assert len(SQL)==6
    with db:
        for sql in SQL: db.execute(sql)
class WriteGuardTests(unittest.TestCase):
    outing=schema_tests.JournalSchemaTests.outing
    event=schema_tests.JournalSchemaTests.event
    photo=schema_tests.JournalSchemaTests.photo
    def setUp(self):
        self.db=sqlite3.connect(':memory:'); self.addCleanup(self.db.close); schema_tests.create_schema(self.db)
        self.outing('a');self.outing('b');self.event('e','a');self.photo('p','a','e');self.db.commit();install(self.db)
    def reject(self, action):
        with self.assertRaises(sqlite3.IntegrityError): action()
    def test_idempotent(self):
        install(self.db);self.assertEqual(self.db.execute("SELECT count(*) FROM sqlite_master WHERE type='trigger'").fetchone()[0],6)
    def test_photo_insert(self):
        self.reject(lambda:self.photo('q','b','e'));self.assertTrue(audit(self.db)['passed'])
    def test_ignore(self):
        sql="INSERT OR IGNORE INTO journal_photos (id,outingId,eventId,localFileName,mimeType,addedAt) VALUES (?,'b','e','x','image/jpeg',1)"
        self.reject(lambda:self.db.execute(sql,('q',)));self.db.execute(sql,('p',));self.assertTrue(audit(self.db)['passed'])
    def test_photo_update(self):
        self.reject(lambda:self.db.execute("UPDATE journal_photos SET outingId='b' WHERE id='p'"));self.assertTrue(audit(self.db)['passed'])
    def test_event_update(self):
        self.reject(lambda:self.db.execute("UPDATE journal_events SET outingId='b' WHERE id='e'"));self.assertTrue(audit(self.db)['passed'])
    def test_valid_move(self):
        self.event('f','a');self.db.execute("UPDATE journal_events SET outingId='b' WHERE id='f'");self.photo('q','b','f');self.photo('r','a',None);self.assertTrue(audit(self.db)['passed'])
    def test_status(self):
        for status,slot in [('ACTIVE',None),('PAUSED','wrong'),('COMPLETED','OPEN'),('UNKNOWN',None)]: self.reject(lambda:self.outing('c',status,slot))
        self.assertTrue(audit(self.db)['passed'])
    def test_lifecycle(self):
        self.outing('c','ACTIVE','OPEN');self.db.execute("UPDATE journal_outings SET status='PAUSED' WHERE id='c'");self.reject(lambda:self.db.execute("UPDATE journal_outings SET status='COMPLETED' WHERE id='c'"));self.db.execute("UPDATE journal_outings SET status='COMPLETED',openSlot=NULL WHERE id='c'");self.outing('d','ACTIVE','OPEN');self.assertTrue(audit(self.db)['passed'])
    def test_legacy_repair(self):
        for name, in self.db.execute("SELECT name FROM sqlite_master WHERE type='trigger'").fetchall():self.db.execute('DROP TRIGGER '+name)
        self.outing('old','ACTIVE',None);self.photo('oldphoto','b','e');install(self.db);self.assertFalse(audit(self.db)['passed']);self.reject(lambda:self.outing('new','ACTIVE','OPEN'));self.db.execute("UPDATE journal_outings SET title='edited',status=status,openSlot=openSlot WHERE id='old'");self.db.execute("UPDATE journal_outings SET openSlot='OPEN' WHERE id='old'");self.db.execute("UPDATE journal_photos SET outingId='a' WHERE id='oldphoto'");self.assertTrue(audit(self.db)['passed'])
    def test_transaction(self):
        with self.assertRaises(sqlite3.IntegrityError):
            with self.db:
                self.db.execute('DELETE FROM journal_photos');self.photo('q','b','e')
        self.assertEqual(self.db.execute('SELECT id FROM journal_photos').fetchall(),[('p',)])
    def test_cascade(self):
        self.db.execute("DELETE FROM journal_outings WHERE id='a'");self.assertEqual(self.db.execute('SELECT count(*) FROM journal_photos').fetchone()[0],0);self.assertTrue(audit(self.db)['passed'])
if __name__=='__main__': unittest.main(verbosity=2)
