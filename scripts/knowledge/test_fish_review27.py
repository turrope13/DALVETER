"""Offline regression for the scoped FishBase review; not a live fact check."""
import json
from pathlib import Path
import unittest

CATALOG = Path(__file__).resolve().parents[2] / 'app/src/main/assets/knowledge/catalog-v1.json'
REVIEWED = dict(zip('roach bream tench ruff burbot crucian bleak ide chub rudd grayling salmon trout eel smelt vendace stickleback nine-spined flounder herring sprat gudgeon dace silver-bream asp'.split(), [
    'Rutilus rutilus','Abramis brama','Tinca tinca','Gymnocephalus cernua','Lota lota','Carassius carassius','Alburnus alburnus','Leuciscus idus','Squalius cephalus','Scardinius erythrophthalmus','Thymallus thymallus','Salmo salar','Salmo trutta','Anguilla anguilla','Osmerus eperlanus','Coregonus albula','Gasterosteus aculeatus','Pungitius pungitius','Platichthys flesus','Clupea harengus','Sprattus sprattus','Gobio gobio','Leuciscus leuciscus','Blicca bjoerkna','Leuciscus aspius']))
NEW = {'weatherfish':'Misgurnus fossilis','spined-loach':'Cobitis taenia','bitterling-eu':'Rhodeus amarus'}

class FishReview27Test(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.catalog = json.loads(CATALOG.read_text())
        cls.by_id = {a['id']:a for a in cls.catalog['articles']}
    def test_scoped_review(self):
        for suffix, name in (REVIEWED | NEW).items():
            with self.subTest(id=suffix):
                row = self.by_id['fish-'+suffix]
                self.assertEqual(name,row.get('scientificName'))
                self.assertEqual('FISH',row['category'])
                self.assertEqual('PARTIALLY_VERIFIED',row['sourceStatus'])
                self.assertGreater(row['verifiedAt'],0)
                self.assertEqual([{'kind':'TAXONOMY','checkedOn':'2026-12-11','sourceUrl':row['sourceUrl']}],row['evidence'])
                self.assertTrue(row['sourceUrl'].startswith('https://www.fishbase.se/'))
                self.assertIn('не провер',row['body'])
                self.assertFalse(row['isArchived'])
                self.assertTrue(row['isOfflineAvailable'])
    def test_group_not_mislabelled_as_species(self):
        row=self.by_id['fish-whitefish']
        self.assertIsNone(row.get('scientificName'))
    def test_new_ids_and_revision(self):
        self.assertGreaterEqual(self.catalog['revision'],27)
        self.assertEqual(len(self.by_id),len(self.catalog['articles']))
        for suffix in NEW:
            row=self.by_id['fish-'+suffix]
            if row.get('imageAssetPath') is None:
                self.assertEqual(27,row['catalogRevision'])
            else:
                self.assertEqual(49,row['catalogRevision'])
                approved=json.loads((Path(__file__).with_name('photo_bindings_49.json')).read_text())
                self.assertEqual(approved[row['id']][0], row.get('scientificName'))
                self.assertEqual('knowledge/photos/'+approved[row['id']][1]+'.webp',row['imageAssetPath'])
            self.assertEqual([],row['regions'])
