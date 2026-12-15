"""Portable host fixture, not an Android JSON reader. Accept current JSON and optional previous source ZIP."""
from pathlib import Path
import json, struct, sys, zipfile

def export(data, out):
    obj = json.loads(data)
    def integer(value):
        assert type(value) is int
        out.write(struct.pack('>i',value))
    def string(value):
        if value is None:
            integer(-1)
            return
        b=value.encode('utf-8')
        integer(len(b));out.write(b)
    integer(obj['revision'])
    integer(len(obj['articles']))
    for row in obj['articles']:
        for k in ('id','title','category','summary','body','imageAssetPath','regionalNotes','seasonalNotes','sourceTitle','sourceUrl','sourceStatus'):
            string(row[k])
        date=row.get('verifiedAt')
        assert date is None or type(date) is int and date>0
        out.write(struct.pack('>q',date or 0))
        for k in ('isOfflineAvailable','isArchived'):
            assert type(row[k]) is bool
            out.write(bytes([row[k]]))
        integer(row['catalogRevision'])
        string(row.get('scientificName'))
        for k in ('regions','subjects'):
            values=row.get(k,[])
            assert isinstance(values,list) and len(values)==len(set(values)) and all(v.strip() for v in values)
            integer(len(values))
            for v in values: string(v)
        evidence=row.get('evidence',[])
        integer(len(evidence))
        for e in evidence:
            for k in ('kind','checkedOn','sourceUrl'):string(e[k])
if __name__=='__main__':
    with open(sys.argv[2],'xb') as out:
        export(Path(sys.argv[1]).read_bytes(),out)
        if len(sys.argv)>3:
            with zipfile.ZipFile(sys.argv[3]) as z:
                export(z.read('DALVETER_UNIFIED/app/src/main/assets/knowledge/catalog-v1.json'),out)
