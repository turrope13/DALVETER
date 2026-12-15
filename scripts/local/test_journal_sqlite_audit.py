from pathlib import Path
import hashlib
import json
import sqlite3
import tempfile
import unittest
from journal_sqlite_audit import audit, audit_copy

SCHEMA = Path(__file__).resolve().parents[2] / 'app/schemas/ru.dikora.app.data.journal.JournalDatabase/1.json'


def create_schema(db):
    schema = json.loads(SCHEMA.read_text())['database']
    db.execute('PRAGMA foreign_keys=ON')
    for entity in schema['entities']:
        for sql in [entity['createSql']] + [i['createSql'] for i in entity['indices']]:
            db.execute(sql.replace('${TABLE_NAME}', entity['tableName']))


class JournalSchemaTests(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(':memory:')
        self.addCleanup(self.db.close)
        create_schema(self.db)
        self.outing('a')
        self.outing('b')
        self.event('e','a')
        self.photo('p','a','e')
        self.db.commit()

    def outing(self, id, status='COMPLETED', slot=None):
        self.db.execute('INSERT INTO journal_outings (id,kind,title,startedAt,status,updatedAt,openSlot) VALUES (?,\'FISHING\',\'Trip\',1,?,2,?)', (id,status,slot))

    def event(self,id,outing):
        self.db.execute('INSERT INTO journal_events (id,outingId,type,title,occurredAt) VALUES (?,?,\'NOTE\',\'Note\',2)',(id,outing))

    def photo(self,id,outing,event):
        self.db.execute('INSERT INTO journal_photos (id,outingId,eventId,localFileName,mimeType,addedAt) VALUES (?,?,?,\'x.jpg\',\'image/jpeg\',2)',(id,outing,event))

    def test_valid(self):
        self.assertTrue(audit(self.db)['passed'])

    def test_outing_photo_without_event(self):
        self.photo('q','a',None)
        self.assertTrue(audit(self.db)['passed'])

    def test_missing_outing_rejected(self):
        with self.assertRaises(sqlite3.IntegrityError): self.event('bad','missing')

    def test_missing_event_rejected(self):
        with self.assertRaises(sqlite3.IntegrityError): self.photo('bad','a','missing')

    def test_delete_event_cascades(self):
        self.db.execute("DELETE FROM journal_events WHERE id='e'")
        self.assertEqual(self.db.execute('SELECT count(*) FROM journal_photos').fetchone()[0],0)
        self.assertTrue(audit(self.db)['passed'])

    def test_delete_outing_cascades(self):
        self.db.execute("DELETE FROM journal_outings WHERE id='a'")
        for table in ('journal_events','journal_photos'):
            self.assertEqual(self.db.execute('SELECT count(*) FROM '+table).fetchone()[0],0)
        self.assertTrue(audit(self.db)['passed'])

    def test_unique_open_slot(self):
        self.outing('c','ACTIVE','OPEN')
        with self.assertRaises(sqlite3.IntegrityError): self.outing('d','PAUSED','OPEN')
        self.assertTrue(audit(self.db)['passed'])

    def test_cross_outing_gap_detected(self):
        self.photo('q','b','e')  # FK permits this; audit must not.
        result = audit(self.db)
        self.assertEqual(result['foreign_key_violations'],0)
        self.assertEqual(result['photo_event_outing_mismatches'],1)
        self.assertFalse(result['passed'])

    def test_bad_status_slot_gap_detected(self):
        self.outing('c','ACTIVE',None)
        self.outing('d','PAUSED',None)
        r=audit(self.db)
        self.assertEqual(r['invalid_open_slots'],2)
        self.assertEqual(r['multiple_open_outings'],1)
        self.assertFalse(r['passed'])

    def test_orphan_detected_even_if_fk_disabled_during_write(self):
        self.db.execute('PRAGMA foreign_keys=OFF')
        self.event('orphan','missing')
        self.assertEqual(audit(self.db)['foreign_key_violations'],1)
        self.assertFalse(audit(self.db)['passed'])

    def test_failed_transaction_restores_rows(self):
        with self.assertRaises(sqlite3.IntegrityError):
            with self.db:
                self.db.execute('DELETE FROM journal_outings')
                self.event('bad','missing')
        self.assertEqual(self.db.execute('SELECT count(*) FROM journal_outings').fetchone()[0],2)
        self.assertTrue(audit(self.db)['passed'])

    def test_readonly_copy(self):
        with tempfile.TemporaryDirectory() as d:
            path=Path(d)/'journal.db'
            with sqlite3.connect(path) as dst: self.db.backup(dst)
            before=hashlib.sha256(path.read_bytes()).digest()
            self.assertTrue(audit_copy(path)['passed'])
            self.assertEqual(hashlib.sha256(path.read_bytes()).digest(),before)


if __name__ == '__main__': unittest.main(verbosity=2)
