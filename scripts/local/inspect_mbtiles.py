#!/usr/bin/env python3
"""Conservative, read-only host preflight; NOT a renderer or certification of map data.
Only physical metadata/tiles tables are supported; normalized views require a separate adapter.
Never writes or opens an archive with live SQLite sidecars. Optional bounded raster decoding; no downloads.
"""
import argparse
import json
import math
import io
import os
import sqlite3
import time
from pathlib import Path

MAX_BYTES = 2 * 1024**3
MAX_ROWS = 2_000_000
MAX_TILE_BYTES = 8 * 1024**2
MAX_DECODE_SAMPLES = 32
MAX_RASTER_EDGE = 1024
FORMATS = {'png','jpg','jpeg','webp','pbf'}

class Rejected(ValueError):
    pass

def require(ok, message):
    if not ok:
        raise Rejected(message)

def tms_row(zoom, xyz_y):
    require(type(zoom) is int and 0 <= zoom <= 22, 'unsupported zoom')
    require(type(xyz_y) is int and 0 <= xyz_y < 1 << zoom, 'invalid XYZ row')
    return (1 << zoom) - 1 - xyz_y

def raster_sample(data, fmt):
    """Full decode of one bounded raster tile, not Android rendering."""
    try:
        from PIL import Image
    except ImportError as e:
        raise Rejected('optional raster sample requires Pillow') from e
    expected = {'png':'PNG','jpg':'JPEG','jpeg':'JPEG','webp':'WEBP'}[fmt]
    try:
        with Image.open(io.BytesIO(data)) as img:
            require(img.format == expected, 'raster format mismatch')
            width,height = img.size
            require(1 <= width <= MAX_RASTER_EDGE and 1 <= height <= MAX_RASTER_EDGE, 'raster dimensions exceed sample limit')
            require(getattr(img,'n_frames',1) == 1, 'animated tile unsupported')
            img.verify()
        with Image.open(io.BytesIO(data)) as img:
            img.load()
        return [width,height]
    except Rejected:
        raise
    except Exception as e:
        raise Rejected('raster sample cannot be decoded: '+type(e).__name__) from e

def inspect(path, *, timeout=20, max_rows=MAX_ROWS, decode_samples=0):
    require(type(decode_samples) is int and 0 <= decode_samples <= MAX_DECODE_SAMPLES, 'invalid raster sample count')
    require(type(max_rows) is int and 1 <= max_rows <= MAX_ROWS, 'invalid tile row limit')
    require(isinstance(timeout, (int,float)) and math.isfinite(timeout) and 0 < timeout <= 120, 'invalid timeout')
    path = Path(path).resolve(strict=True)
    def fingerprint():
        st=path.stat()
        return (st.st_dev,st.st_ino,st.st_size,st.st_mtime_ns,st.st_ctime_ns)
    def no_sidecars():
        return not any(os.path.lexists(str(path)+suffix) for suffix in ('-wal','-shm','-journal'))
    before=fingerprint()
    require(path.is_file() and 100 <= path.stat().st_size <= MAX_BYTES, 'invalid database size')
    require(no_sidecars(), 'database has active SQLite sidecars')
    with path.open('rb') as f:
        require(f.read(16) == b'SQLite format 3\x00', 'not SQLite 3')
    deadline = time.monotonic() + timeout
    db = sqlite3.connect(path.as_uri()+'?mode=ro&immutable=1', uri=True)
    try:
        db.execute('PRAGMA trusted_schema=OFF')
        db.execute('PRAGMA query_only=ON')
        db.execute('PRAGMA temp_store=MEMORY')
        db.set_progress_handler(lambda: int(time.monotonic() > deadline), 1000)
        db.setlimit(sqlite3.SQLITE_LIMIT_LENGTH, MAX_TILE_BYTES+65536)
        db.setlimit(sqlite3.SQLITE_LIMIT_SQL_LENGTH, 16384)
        schema = {row[1]: row[2] for row in db.execute('PRAGMA main.table_list') if row[1] in ('metadata','tiles')}
        require(schema == {'metadata':'table','tiles':'table'}, 'physical metadata and tiles tables required (views not supported)')
        for table, columns in [('metadata',{'name','value'}),('tiles',{'zoom_level','tile_column','tile_row','tile_data'})]:
            info = list(db.execute(f'PRAGMA table_xinfo({table})'))
            require(columns <= {row[1] for row in info if row[6] == 0}, f'missing physical {table} columns')
        require(db.execute('PRAGMA quick_check(1)').fetchone() == ('ok',), 'SQLite quick_check failed')
        metadata = {}
        for k,v in db.execute('SELECT name,value FROM metadata LIMIT 257'):
            require(len(metadata)<256 and isinstance(k,str) and isinstance(v,str) and len(k)<=128 and len(v)<=65536 and k not in metadata,'invalid or duplicate metadata')
            metadata[k]=v
        require(bool(metadata.get('name','').strip()), 'missing name')
        fmt=metadata.get('format','').lower()
        require(fmt in FORMATS, 'unsupported tile format')
        require(metadata.get('scheme','tms').lower() == 'tms','non-TMS row scheme unsupported')
        bounds=None
        if 'bounds' in metadata:
            try: bounds=[float(x) for x in metadata['bounds'].split(',')]
            except ValueError: raise Rejected('invalid bounds') from None
            require(len(bounds)==4 and all(map(math.isfinite,bounds)) and -180<=bounds[0]<=bounds[2]<=180 and -85.051129<=bounds[1]<=bounds[3]<=85.051129,'invalid Web Mercator bounds')
        count=0; zooms={}; seen=set()
        for z,x,y,kind,size,prefix in db.execute('SELECT zoom_level,tile_column,tile_row,typeof(tile_data),length(tile_data),substr(tile_data,1,16) FROM tiles LIMIT ?', (max_rows+1,)):
            count+=1
            require(count<=max_rows,'tile limit exceeded; result incomplete')
            require(type(z) is int and 0<=z<=22 and type(x) is int and type(y) is int and 0<=x<1<<z and 0<=y<1<<z,'invalid tile coordinates')
            require((z,x,y) not in seen,'duplicate tile coordinates');seen.add((z,x,y))
            require(kind=='blob' and 0<size<=MAX_TILE_BYTES,'invalid tile blob size')
            # Lightweight signature only; vector PBF has no reliable universal magic bytes.
            if fmt=='png': require(prefix.startswith(b'\x89PNG\r\n\x1a\n'),'invalid PNG signature')
            elif fmt in ('jpg','jpeg'): require(prefix.startswith(b'\xff\xd8\xff'),'invalid JPEG signature')
            elif fmt=='webp': require(prefix.startswith(b'RIFF') and prefix[8:12]==b'WEBP','invalid WebP signature')
            zooms[z]=zooms.get(z,0)+1
        require(count>0,'empty tiles table')
        for key,actual in [('minzoom',min(zooms)),('maxzoom',max(zooms))]:
            if key in metadata:
                require(metadata[key].isdigit() and len(metadata[key])<=2 and int(metadata[key])==actual,f'{key} inconsistent with tile data')
        sampled=[]
        if decode_samples:
            require(fmt != 'pbf', 'raster decoding not applicable to vector PBF')
            for z,x,y,data in db.execute('SELECT zoom_level,tile_column,tile_row,tile_data FROM tiles LIMIT ?', (decode_samples,)):
                require(time.monotonic() <= deadline, 'raster sample deadline exceeded')
                sampled.append({'z':z,'x':x,'tms_y':y,'dimensions':raster_sample(data,fmt)})
        require(no_sidecars() and fingerprint()==before, 'database changed during inspection')
        return {'raster_samples':sampled,'sample_method':'first rows in SQLite scan order; not representative' if decode_samples else None,'all_payloads_decoded':False,'status':'PREFLIGHT_PASSED','format':fmt,'name':metadata['name'],'tiles':count,'zoom_counts':dict(sorted(zooms.items())), 'bounds_metadata':bounds,'attribution':metadata.get('attribution'),'attribution_present':bool(metadata.get('attribution','').strip()),'row_scheme':'tms','renderer_verified':False,'payload_decoded':False,'licence_verified':False,'notes':'Metadata, physical tables, SQLite quick_check, coordinate uniqueness and basic signatures only. Bounds and attribution are untrusted metadata.'}
    except sqlite3.Error as e:
        raise Rejected('SQLite rejected or timed out: '+str(e)) from e
    finally: db.close()

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('path'); parser.add_argument('--decode-samples',type=int,default=0,help='decode up to 32 raster tiles using Pillow; not exhaustive'); args=parser.parse_args()
    try: result=inspect(args.path,decode_samples=args.decode_samples); code=0
    except (OSError,ValueError) as e: result={'status':'REJECTED','reason':str(e),'renderer_verified':False};code=1
    print(json.dumps(result,ensure_ascii=False,indent=2)); return code

if __name__=='__main__': raise SystemExit(main())
