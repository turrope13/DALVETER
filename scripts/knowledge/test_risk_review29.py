"""Offline regression for scoped risk review, not medical or legal validation."""
import json
from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[2]
CATALOG = ROOT / 'app/src/main/assets/knowledge/catalog-v1.json'
class RiskReview29Test(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.catalog = json.loads(CATALOG.read_text(encoding='utf-8'))
        cls.rows = {x['id']:x for x in cls.catalog['articles']}
    def test_new_poisoning_guide(self):
        row = self.rows.get('safety-mushroom-poisoning')
        self.assertIsNotNone(row)
        self.assertEqual('SAFETY',row['category'])
        self.assertEqual('PARTIALLY_VERIFIED',row['sourceStatus'])
        self.assertIn('112',row['body'])
        self.assertIn('не жди',row['body'].lower())
        self.assertTrue(row['isOfflineAvailable'])
    def test_plant_scoped_review(self):
        for ident in ('plant-berries-caution','plants-lily-valley','plants-daphne'):
            row=self.rows[ident]
            self.assertEqual('PARTIALLY_VERIFIED',row['sourceStatus'])
            self.assertEqual('https://www.rpohv.ru/security/?nick=20240726',row['sourceUrl'])
            self.assertIn('не провер',row['body'])
    def test_unavailable_official_documents_not_promoted(self):
        for ident in ('safety-autumn-fishing-weather','rules-hunting-official-check'):
            row=self.rows[ident]
            self.assertEqual('NEEDS_VERIFICATION',row['sourceStatus'])
            self.assertIsNone(row['verifiedAt'])
            self.assertIn('11.12.2026',row['body'])
    def test_cold_water_scoped_source_review32(self):
        row=self.rows['safety-cold-water']
        self.assertEqual('PARTIALLY_VERIFIED',row['sourceStatus'])
        self.assertEqual(56,row['catalogRevision'])
        self.assertIn('safety-hypothermia-field',row['relatedIds'])
        self.assertIsNotNone(row['verifiedAt'])
        self.assertTrue(row['sourceUrl'].startswith('https://53.mchs.gov.ru/'))
        self.assertIn('112',row['body'])
        self.assertIn('не проверялись',row['body'])
        self.assertIn({'kind':'SAFETY_GUIDANCE','checkedOn':'2026-12-12','sourceUrl':row['sourceUrl']},row['evidence'])
    def test_catalog_revision(self):
        self.assertGreaterEqual(self.catalog['revision'],29)
        self.assertEqual(len(self.rows),len(self.catalog['articles']))
