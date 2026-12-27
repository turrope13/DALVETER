import csv
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'app/src/main/assets/knowledge'
REPORT = ROOT / 'research/encyclopedia-57'


class Encyclopedia57(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        doc = json.loads((ASSETS / 'catalog-v1.json').read_text(encoding='utf-8'))
        cls.rows = {x['id']: x for x in doc['articles']}
        cls.credits = json.loads((ASSETS / 'photo-credits.json').read_text(encoding='utf-8'))

    def test_scoped_review_not_full_certification(self):
        with (REPORT / 'review84.tsv').open(encoding='utf-8') as f:
            review = list(csv.DictReader(f, delimiter='\t'))
        self.assertEqual(84, len({r['id'] for r in review}))
        for r in review:
            row = self.rows[r['id']]
            self.assertEqual('partial', r['status'])
            self.assertEqual('PARTIALLY_VERIFIED', row['sourceStatus'])
            self.assertTrue(row['verifiedAt'] and r['source'].startswith('https://'))
        self.assertFalse(any(row['sourceStatus'] == 'VERIFIED'
                             for row in self.rows.values()))

    def test_taxonomy_ambiguity_does_not_bind_wrong_photo(self):
        item = self.rows['fungi-netted-stinkhorn']
        self.assertIn('синоним Phallus indusiatus', item['body'])
        self.assertIsNone(item['imageAssetPath'])
        self.assertNotIn(item['id'], self.credits)

    def test_expansion_and_attribution(self):
        for id in ['mammal-asian-black-bear', 'bird-white-headed-duck', 'fish-peled',
                   'plant-maryin-root', 'fungi-netted-stinkhorn']:
            row = self.rows[id]
            self.assertTrue(row['scientificName'] and row['sourceUrl'])
            self.assertEqual({'TAXONOMY', 'RUSSIAN_OCCURRENCES'},
                             {e['kind'] for e in row['evidence']})
        for id in ['fish-peled', 'plant-maryin-root']:
            self.assertEqual('CC-BY-4.0', self.credits[id]['license'])
            self.assertIn('inaturalist.org/photos/', self.credits[id]['sourceUrl'])

    def test_link_receipt_contains_all_unavailable_addresses(self):
        with (REPORT / 'retry72.tsv').open(encoding='utf-8') as f:
            rows = list(csv.DictReader(f, delimiter='\t'))
        self.assertEqual(72, len({r['original'] for r in rows}))
        self.assertTrue(all(r['new_HTTP'] for r in rows))
