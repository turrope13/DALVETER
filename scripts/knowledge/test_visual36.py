"""Offline regression for reviewed article bindings and Compose visual references."""
import json, hashlib, re, unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
MAIN=ROOT/'app/src/main'
ASSETS=MAIN/'assets'
def read(p):return json.loads(p.read_text(encoding="utf-8"))
class Visual36(unittest.TestCase):
    def test_exact_article_bindings(self):
        approved=read(Path(__file__).with_name('photo_bindings_49.json'))
        catalog=read(ASSETS/'knowledge/catalog-v1.json')
        credits=read(ASSETS/'knowledge/photo-credits.json')
        rows={r['id']:r for r in catalog['articles'] if r.get('imageAssetPath') and not r['isArchived']}
        self.assertEqual(set(approved),set(rows))
        self.assertEqual(set(approved),set(credits))
        seen={}
        for key,row in rows.items():
            first=credits[key]
            self.assertEqual(row['imageAssetPath'],first['assetPath'])
            images=[first]+first.get('gallery',[])
            self.assertEqual(approved[key],[row.get('scientificName')]+[x['sha256'] for x in images])
            for photo in images:
                self.assertTrue(photo['identityReviewed'])
                seen.setdefault(photo['sha256'],set()).add(key)
                self.assertEqual(photo['sha256'], hashlib.sha256((ASSETS/photo['assetPath']).read_bytes()).hexdigest())
        self.assertEqual([{'animal-snow-leopard','mammal-snow-leopard-irbis'}],
                         [ids for ids in seen.values() if len(ids)>1])
        self.assertEqual(set(seen),{p.stem for p in (ASSETS/'knowledge/photos').glob('*.webp')})
    def test_ui_references(self):
        code='\n'.join(p.read_text() for p in (MAIN/'java').rglob('*.kt'))
        self.assertEqual(set(re.findall(r'"visual/([a-z0-9_]+\.webp)"',code)),{f.name for f in (ASSETS/'visual').glob('*.webp')})
        self.assertEqual(set(re.findall(r'R.drawable.(dv_pin_\w+)',code)),{f.stem for f in (MAIN/'res/drawable-nodpi').glob('dv_pin_*.webp')})
        self.assertEqual(100,len(list((ASSETS/'visual').glob('gear_*.webp'))))
