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
    def test_hunting_reference_scope57(self):
        row=self.rows['rules-hunting-official-check']
        self.assertEqual('PARTIALLY_VERIFIED',row['sourceStatus'])
        self.assertIn('consultant.ru',row['sourceUrl'])
        self.assertIn('не подтверждены',row['body'])
        self.assertIn('региональные акты',row['body'])
    def test_autumn_fishing_scope_review57(self):
        row=self.rows['safety-autumn-fishing-weather']
        self.assertEqual('PARTIALLY_VERIFIED',row['sourceStatus'])
        self.assertIn('индексированной выдержке',row['body'])
        self.assertIn('SAFETY_GUIDANCE',[e['kind'] for e in row['evidence']])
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
