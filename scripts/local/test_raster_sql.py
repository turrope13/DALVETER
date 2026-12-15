"""Execute the app's literal queries in SQLite without requiring Android."""
from pathlib import Path
import re
import sqlite3
import tempfile
import unittest

kt = Path(__file__).resolve().parents[2] / "app/src/main/java/ru/dikora/app/ui/map/RasterPolicy.kt"
sql = dict(re.findall(r'const val (\w+) = "([^"]+)"', kt.read_text()))

class RasterSqlTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.path = Path(tmp.name)/'sample.mbtiles'
        self.db = sqlite3.connect(self.path)
        self.addCleanup(self.db.close)
        self.db.executescript("""
        CREATE TABLE metadata(name TEXT, value TEXT);
        CREATE TABLE tiles(zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB);
        CREATE INDEX coords ON tiles(zoom_level,tile_column,tile_row);
        INSERT INTO metadata VALUES('format','png');
        """)
        self.add(5,12,16,b"abc")

    def add(self,*values):
        self.db.execute("INSERT INTO tiles VALUES (?,?,?,?)",values)

    def query(self,k,*values):
        return list(self.db.execute(sql[k],values))

    def test_exact_lookup_bound_as_android_text(self):
        self.assertEqual(self.query('TILE','5','12','16'),[(b'abc',)])
        self.assertEqual(self.query('TILE','5','12','17'),[])

    def test_duplicate_valid_coordinates_are_visible_to_reader(self):
        self.add(5,12,16,b'b')
        self.add(5,12,16,b'c')
        self.assertEqual(len(self.query('TILE','5','12','16')),2)

    def test_invalid_duplicate_is_not_hidden(self):
        self.add(5,12,16,None)
        self.assertEqual(self.query('TILE','5','12','16'),[(b'abc',),(None,)])

    def test_initial_skips_bad_coordinates(self):
        for v in [(1,-1,0),(2,4,0),(2,0,4),(1,0,0.5),(1.2,0,0),(0,0,'x')]:
            self.add(*v,b'a')
        self.assertEqual(self.query('FIRST'),[(5,12,16)])
        self.assertEqual(self.query('LEVELS'),[(5,)])

    def test_sparse_file(self):
        for z in [19,0,3,20,3,-1]:
            self.add(z,0,0,b'x')
        self.assertEqual(self.query('LEVELS'),[(0,),(3,),(5,),(19,)])
        self.assertEqual(self.query('FIRST'),[(0,0,0)])

    def test_row_zero_and_last(self):
        self.add(19,524287,524287,b'x')
        self.assertEqual(self.query('TILE','19','524287','524287'),[(b'x',)])

    def test_bad_blob_sizes_and_types(self):
        for i,v in enumerate([b'',None,b'0'*1048577,'not bytes',123]):
            self.add(4,i,0,v)
            self.assertEqual(self.query('TILE','4',str(i),'0'),[(None,)])
        self.assertEqual(self.query('LEVELS'),[(5,)])

    def test_exact_megabyte(self):
        self.add(4,0,0,b'0'*1048576)
        self.assertEqual(len(self.query('TILE','4','0','0')[0][0]),1048576)

    def test_duplicate_metadata(self):
        self.db.execute("INSERT INTO metadata VALUES('format','jpg')")
        self.assertEqual(len(self.query('META','format')),2)

    def test_empty_metadata_differs_from_invalid(self):
        self.assertEqual(self.query('META','scheme'),[])
        self.db.execute("INSERT INTO metadata VALUES('scheme', NULL)")
        self.assertEqual(self.query('META','scheme'),[(None,)])

    def test_attribution_length_bound(self):
        self.db.execute("INSERT INTO metadata VALUES('attribution',?)",("я"*4096,))
        self.assertEqual(self.query('META','attribution'),[("я"*512,)])

    def test_metadata_embedded_nul_rejected(self):
        self.db.execute("UPDATE metadata SET value=? WHERE name='format'", ('png\x00hidden',))
        self.assertEqual(self.query('META','format'), [(None,)])

    def test_scheme_not_silently_truncated(self):
        self.db.execute("INSERT INTO metadata VALUES('scheme',?)", ('xyz'+' '*600,))
        self.assertEqual(self.query('META','scheme'), [(None,)])

    def test_metadata_limit_uses_bytes(self):
        self.db.execute("INSERT INTO metadata VALUES('scheme',?)", ('я'*257,))
        self.assertEqual(self.query('META','scheme'), [(None,)])

    def test_attribution_with_nul_rejected(self):
        self.db.execute("INSERT INTO metadata VALUES('attribution',?)", ('credit\x00hidden',))
        self.assertEqual(self.query('META','attribution'), [(None,)])

    def test_coordinate_index_used(self):
        plan = list(self.db.execute("EXPLAIN QUERY PLAN "+sql["TILE"],("5","12","16")))
        self.assertTrue(any("INDEX coords" in row[3] for row in plan))

    def test_read_only_file_unchanged(self):
        self.db.commit()
        before = self.path.read_bytes()
        reader = sqlite3.connect(self.path.as_uri()+"?mode=ro",uri=True)
        try:
            self.assertEqual(list(reader.execute(sql["FIRST"])),[(5,12,16)])
            self.assertEqual(reader.execute("PRAGMA integrity_check").fetchone(),('ok',))
        finally:
            reader.close()
        self.assertEqual(before,self.path.read_bytes())

if __name__ == "__main__":
    unittest.main()
