"""Offline R58 acceptance checks."""
import csv
import hashlib
import json
import unittest
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'app/src/main/assets'
REPORT = ROOT / 'research/encyclopedia-58'


class Encyclopedia58(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        doc = json.loads((ASSETS / 'knowledge/catalog-v1.json').read_text(encoding='utf-8'))
        cls.rows = {x['id']: x for x in doc['articles']}
        cls.photos = json.loads((ASSETS / 'knowledge/photo-credits.json').read_text(encoding='utf-8'))

    def test_scoped_species(self):
        with (REPORT / 'species.tsv').open(encoding='utf-8') as f:
            entries = list(csv.DictReader(f, delimiter='\t'))
        self.assertEqual(259, len({r['taxon'] for r in entries}))
        self.assertGreaterEqual(len(self.rows), 1000)
        for record in entries:
            x = self.rows[record['id']]
            key = record['id'].removeprefix('ru-gbif-')
            self.assertEqual(record['taxon'], x['scientificName'])
            self.assertTrue(x['isOfflineAvailable'] and x['regions'] and x['subjects'])
            self.assertGreater(int(record['RU_records']), 0)
            self.assertEqual('https://api.gbif.org/v1/species/' + key, record['taxonomy'])
            self.assertEqual({record['taxonomy'], record['occurrences']},
                             {e['sourceUrl'] for e in x['evidence'] if e['kind'] != 'SAFETY_GUIDANCE'})
            q = parse_qs(urlsplit(record['occurrences']).query)
            self.assertEqual(['RU'], q['country'])
            self.assertEqual([key], q['taxon_key'])
            self.assertEqual(['0'], q['limit'])

    def test_offline_photo_budget_and_digest(self):
        for photo in self.photos.values():
            raw = (ASSETS / photo['assetPath']).read_bytes()
            self.assertLessEqual(len(raw), 500000, photo['assetPath'])
            self.assertEqual(photo['sha256'], hashlib.sha256(raw).hexdigest())

    def test_link_set_is_complete(self):
        with (REPORT / 'links70.tsv').open(encoding='utf-8') as f:
            links = list(csv.DictReader(f, delimiter='\t'))
        self.assertEqual(70, len({r['url'] for r in links}))
        self.assertTrue(all(r['HTTP'] for r in links))
