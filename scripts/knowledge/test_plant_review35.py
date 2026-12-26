"""Offline metadata regression; not independent botanical or toxicological review."""
import json
from pathlib import Path
import unittest
ROOT=Path(__file__).resolve().parents[2]
class PlantReview35(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        data=json.loads((ROOT/'app/src/main/assets/knowledge/catalog-v1.json').read_text())
        cls.rows={x['id']:x for x in data['articles']}
        cls.revision=data['revision']
    def test_scoped_evidence(self):
        for key in ('baneberry','bog-rosemary','buckthorn','honeysuckle'):
            r=self.rows['plants-'+key]
            self.assertEqual('PARTIALLY_VERIFIED',r['sourceStatus'])
            self.assertEqual(49,r['catalogRevision'])
            self.assertEqual([{'kind':'TAXONOMY','checkedOn':'2026-12-13','sourceUrl':r['sourceUrl']}],r['evidence'])
            self.assertIn(r['scientificName'],r['sourceTitle'])
            self.assertIn('отдельной проверки',r['body'])
            self.assertTrue(r['sourceUrl'].startswith('https://powo.science.kew.org/taxon/'))
    def test_offline_and_ids(self):
        self.assertGreaterEqual(self.revision,35)
        for key in ('baneberry','bog-rosemary','buckthorn','honeysuckle'):
            r=self.rows['plants-'+key]
            self.assertTrue(r['isOfflineAvailable'] and not r['isArchived'])
            self.assertTrue(r['regions'])
            bindings=json.loads(Path(__file__).with_name('photo_bindings_49.json').read_text())
            name, digest = bindings[r['id']]
            self.assertEqual(name, r['scientificName'])
            self.assertEqual(f'knowledge/photos/{digest}.webp', r['imageAssetPath'])
