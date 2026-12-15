import hashlib, sqlite3, tempfile, unittest, io
from contextlib import closing
from pathlib import Path
from inspect_mbtiles import inspect, Rejected, tms_row
PNG=b'\x89PNG\r\n\x1a\n'+b'fixture'
class PreflightChecks(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup);self.p=Path(self.temp.name)/'map.mbtiles'
        with closing(sqlite3.connect(self.p)) as db, db:
            db.executescript('CREATE TABLE metadata(name TEXT,value TEXT);CREATE TABLE tiles(zoom_level INTEGER,tile_column INTEGER,tile_row INTEGER,tile_data BLOB);')
            db.executemany('INSERT INTO metadata VALUES (?,?)',[('name','Fixture'),('format','png'),('minzoom','1'),('maxzoom','1')]);db.execute('INSERT INTO tiles VALUES(1,0,1,?)',(PNG,))
    def sql(self,s,args=()):
        with closing(sqlite3.connect(self.p)) as db, db: db.execute(s,args)
    def reject(self):
        with self.assertRaises(Rejected):inspect(self.p)
    def test_valid(self):self.assertEqual(inspect(self.p)['tiles'],1)
    def test_read_only(self):
        before=hashlib.sha256(self.p.read_bytes()).digest();inspect(self.p);self.assertEqual(before,hashlib.sha256(self.p.read_bytes()).digest())
    def test_not_renderer(self):self.assertFalse(inspect(self.p)['renderer_verified'])
    def test_missing_attribution(self):self.assertFalse(inspect(self.p)['attribution_present'])
    def test_duplicate(self):self.sql('INSERT INTO tiles SELECT * FROM tiles');self.reject()
    def test_bad_zoom(self):self.sql('UPDATE tiles SET zoom_level=32');self.reject()
    def test_bad_x(self):self.sql('UPDATE tiles SET tile_column=2');self.reject()
    def test_bad_y(self):self.sql('UPDATE tiles SET tile_row=-1');self.reject()
    def test_non_integer(self):self.sql('UPDATE tiles SET tile_row=0.5');self.reject()
    def test_bad_blob(self):self.sql('UPDATE tiles SET tile_data=?',(b'bad',));self.reject()
    def test_text_blob(self):self.sql("UPDATE tiles SET tile_data='abc'");self.reject()
    def test_empty(self):self.sql('DELETE FROM tiles');self.reject()
    def test_bad_bounds(self):self.sql("INSERT INTO metadata VALUES('bounds','0,0,1,91')");self.reject()
    def test_good_bounds(self):self.sql("INSERT INTO metadata VALUES('bounds','-20,-30,20,30')");self.assertEqual(inspect(self.p)['bounds_metadata'],[-20,-30,20,30])
    def test_wrong_scheme(self):self.sql("INSERT INTO metadata VALUES('scheme','xyz')");self.reject()
    def test_duplicate_metadata(self):self.sql("INSERT INTO metadata VALUES('format','png')");self.reject()
    def test_wrong_zoom_metadata(self):self.sql("UPDATE metadata SET value='2' WHERE name='maxzoom'");self.reject()
    def test_sidecar(self):Path(str(self.p)+'-wal').touch();self.reject()
    def test_view(self):self.sql('ALTER TABLE tiles RENAME TO physical');self.sql('CREATE VIEW tiles AS SELECT * FROM physical');self.reject()
    def test_virtual_table(self):
        self.sql('DROP TABLE tiles')
        try: self.sql('CREATE VIRTUAL TABLE tiles USING fts5(zoom_level,tile_column,tile_row,tile_data)')
        except sqlite3.OperationalError: self.skipTest('FTS5 not available')
        self.reject()
    def test_wrong_header(self):self.p.write_bytes(b'X'*100);self.reject()
    def test_row_limit(self):
        self.sql('INSERT INTO tiles VALUES (1,1,1,?)',(PNG,))
        with self.assertRaises(Rejected):inspect(self.p,max_rows=1)
    def test_tms(self):self.assertEqual(tms_row(3,0),7);self.assertEqual(tms_row(3,7),0)
    def test_bad_tms(self):
        for z,y in [(3,8),(-1,0),(23,0),(3,-1),(True,0)]:
            with self.assertRaises(Rejected):tms_row(z,y)
    def test_pbf_not_decoded(self):self.sql("UPDATE metadata SET value='pbf' WHERE name='format'");self.assertFalse(inspect(self.p)['payload_decoded'])
    def image(self,fmt='PNG',size=(256,256)):
        try: from PIL import Image
        except ImportError: self.skipTest('Pillow not available')
        data=io.BytesIO();Image.new('RGB',size,'green').save(data,format=fmt);return data.getvalue()
    def test_decoded_png(self):
        self.sql('UPDATE tiles SET tile_data=?',(self.image(),));r=inspect(self.p,decode_samples=1);self.assertEqual(r['raster_samples'][0]['dimensions'],[256,256]);self.assertFalse(r['renderer_verified']);self.assertFalse(r['all_payloads_decoded'])
    def test_corrupt_png_prefix_only(self):
        with self.assertRaises(Rejected):inspect(self.p,decode_samples=1)
    def test_oversize_image(self):
        self.sql('UPDATE tiles SET tile_data=?',(self.image(size=(1025,1)),))
        with self.assertRaises(Rejected):inspect(self.p,decode_samples=1)
    def test_jpeg_decode(self):
        self.sql("UPDATE metadata SET value='jpg' WHERE name='format'");self.sql('UPDATE tiles SET tile_data=?',(self.image('JPEG'),));self.assertEqual(len(inspect(self.p,decode_samples=1)['raster_samples']),1)
    def test_sample_limit(self):
        self.sql('UPDATE tiles SET tile_data=?',(self.image(),));self.sql('INSERT INTO tiles VALUES (1,1,1,?)',(self.image(),));self.assertEqual(len(inspect(self.p,decode_samples=1)['raster_samples']),1)
    def test_bad_sample_count(self):
        for n in (-1,33,True):
            with self.assertRaises(Rejected):inspect(self.p,decode_samples=n)
    def test_pbf_sample_refused(self):
        self.sql("UPDATE metadata SET value='pbf' WHERE name='format'")
        with self.assertRaises(Rejected):inspect(self.p,decode_samples=1)
    def test_sample_read_only(self):
        self.sql('UPDATE tiles SET tile_data=?',(self.image(),));before=self.p.read_bytes();inspect(self.p,decode_samples=1);self.assertEqual(self.p.read_bytes(),before)
    def test_broken_sidecar_link(self):
        Path(str(self.p)+'-wal').symlink_to(self.p.parent/'missing');self.reject()
if __name__=='__main__':unittest.main(verbosity=2)
