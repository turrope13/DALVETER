"""Offline regression of a scoped human-readable taxonomy review; no live source verification."""
import json
from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[2]
CATALOG = ROOT / 'app/src/main/assets/knowledge/catalog-v1.json'
REVIEW = ROOT / 'docs/local-lab-071-075/taxonomy-review.json'

class FaunaReview28Test(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.catalog = json.loads(CATALOG.read_text(encoding='utf-8'))
        cls.by_id = {a['id']: a for a in cls.catalog['articles']}
        cls.review = json.loads(REVIEW.read_text(encoding='utf-8'))
    def test_scoped_taxonomy(self):
        self.assertGreaterEqual(len(self.review),100)
        for ident, expected in self.review.items():
            with self.subTest(id=ident):
                row = self.by_id[ident]
                for key, value in expected.items():
                    self.assertEqual(value,row.get(key))
                self.assertEqual('PARTIALLY_VERIFIED',row['sourceStatus'])
                self.assertEqual(1796947200000,row['verifiedAt'])
                self.assertEqual([{'kind':'TAXONOMY','checkedOn':'2026-12-11','sourceUrl':row['sourceUrl']}],row['evidence'])
                self.assertIn('не провер',row['body'])
                self.assertTrue(row['isOfflineAvailable'])
                self.assertFalse(row['isArchived'])
    def test_taxonomy_scope_not_group_or_unresolved(self):
        self.assertIsNone(self.by_id['mammals-bat'].get('scientificName'))
        for ident, name in [('birds-little-ringed-plover', 'Charadrius dubius'),
                            ('birds-reed-bunting', 'Emberiza schoeniclus')]:
            self.assertNotIn(ident, self.review)
            row = self.by_id[ident]
            self.assertEqual(name, row['scientificName'])
            self.assertEqual({'TAXONOMY', 'RUSSIAN_OCCURRENCES'}, {e['kind'] for e in row['evidence']})
            self.assertEqual(56, row['catalogRevision'])
    def test_ids_revision_and_photo_safety(self):
        self.assertEqual(len(self.catalog['articles']),len(self.by_id))
        self.assertGreaterEqual(self.catalog['revision'],28)
        for ident in self.review:
            row=self.by_id[ident]
            if row.get('imageAssetPath') is None:
                self.assertEqual(28,row['catalogRevision'])
            else:
                self.assertEqual(56 if ident == 'birds-eider' else 55 if ident in ('mammals-mountain-hare','mammals-brown-hare') else 49,row['catalogRevision'])
                approved=json.loads((Path(__file__).with_name('photo_bindings_49.json')).read_text())
                self.assertEqual(approved[row['id']][0], row.get('scientificName'))
                self.assertEqual('knowledge/photos/'+approved[row['id']][1]+'.webp',row['imageAssetPath'])
