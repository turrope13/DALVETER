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
    def test_misidentified_fungus_images_are_quarantined(self):
        catalog=read(ASSETS/'knowledge/catalog-v1.json')
        credits=read(ASSETS/'knowledge/photo-credits.json')
        approved=read(Path(__file__).with_name('photo_bindings_49.json'))
        rows={r['id']:r for r in catalog['articles']}
        # Primary Commons descriptions identify a different taxon and a prepared meal,
        # respectively (file IDs 41318173 and 83905661). Keep the article, not the misleading image.
        for ident in ('fungi-inkcap','fungi-false-morel'):
            with self.subTest(ident=ident):
                self.assertIn(ident,rows)
                self.assertIsNone(rows[ident].get('imageAssetPath'))
                self.assertNotIn(ident,credits)
                self.assertNotIn(ident,approved)

    def test_wrong_plant_images_and_unverified_berry_dish_are_quarantined(self):
        catalog=read(ASSETS/'knowledge/catalog-v1.json')
        credits=read(ASSETS/'knowledge/photo-credits.json')
        approved=read(Path(__file__).with_name('photo_bindings_49.json'))
        rows={r['id']:r for r in catalog['articles']}
        # Commons file IDs: 151003464 (singer), 158297285 (bird),
        # 76102430 (Nymphaea hybrid), 64447704 (berries in a dish, species unverified).
        for ident in ('plants-willow','plants-reed','plants-yellow-water-lily','plants-bilberry'):
            with self.subTest(ident=ident):
                self.assertIn(ident,rows)
                self.assertIsNone(rows[ident].get('imageAssetPath'))
                self.assertNotIn(ident,credits)
                self.assertNotIn(ident,approved)

    def test_reviewed_image_medium_and_author_are_named_accurately(self):
        credits=read(ASSETS/'knowledge/photo-credits.json')
        # Commons file IDs 31095831 (scientific illustration), 22209 (Marek_bydg).
        self.assertIn('научная иллюстрация',credits['fungi-saffron-milkcap']['description'].lower())
        self.assertEqual('Marek_bydg',credits['reptiles-slow-worm']['author'])

    def test_disjoint_or_disputed_subjects_are_not_used_as_field_illustrations(self):
        catalog=read(ASSETS/'knowledge/catalog-v1.json')
        credits=read(ASSETS/'knowledge/photo-credits.json')
        approved=read(Path(__file__).with_name('photo_bindings_49.json'))
        rows={r['id']:r for r in catalog['articles']}
        # Source file IDs: 168501815, 141096334, 14409511, 147898876,
        # 9513474, 77295617, 77495430 and 3343384 (disputed species).
        for ident in ('guide-first-outing','tracks-squirrel-signs','tracks-woodpecker-signs',
                      'tracks-feeding-sign','birds-starling','insects-migrant-hawker',
                      'gear-sleeping-pad','insects-german-wasp'):
            with self.subTest(ident=ident):
                self.assertIn(ident,rows)
                self.assertIsNone(rows[ident].get('imageAssetPath'))
                self.assertNotIn(ident,credits)
                self.assertNotIn(ident,approved)

    def test_wrong_subject_homonyms_are_quarantined(self):
        catalog=read(ASSETS/'knowledge/catalog-v1.json')
        credits=read(ASSETS/'knowledge/photo-credits.json')
        approved=read(Path(__file__).with_name('photo_bindings_49.json'))
        rows={r['id']:r for r in catalog['articles']}
        # Commons file IDs 4789872 (place), 9444861 (unrelated medical image).
        for ident in ('fish-zander','insects-small-tortoiseshell'):
            with self.subTest(ident=ident):
                self.assertIn(ident,rows)
                self.assertIsNone(rows[ident].get('imageAssetPath'))
                self.assertNotIn(ident,credits)
                self.assertNotIn(ident,approved)

    def test_sable_illustration_is_not_labelled_as_photo(self):
        credits=read(ASSETS/'knowledge/photo-credits.json')
        self.assertIn('рисунок',credits['mammal-sable']['description'].lower())
        self.assertIn('assumed',credits['mammal-sable']['author'])

    def test_ui_references(self):
        code='\n'.join(p.read_text() for p in (MAIN/'java').rglob('*.kt'))
        self.assertEqual(set(re.findall(r'"visual/([a-z0-9_]+\.webp)"',code)),{f.name for f in (ASSETS/'visual').glob('*.webp')})
        self.assertEqual(set(re.findall(r'R.drawable.(dv_pin_\w+)',code)),{f.stem for f in (MAIN/'res/drawable-nodpi').glob('dv_pin_*.webp')})
        self.assertEqual(100,len(list((ASSETS/'visual').glob('gear_*.webp'))))
