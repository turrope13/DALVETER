"""R59 acceptance. No network, user storage or live legal/medical assertions."""
import csv
import hashlib
import json
import unittest
from pathlib import Path
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[2]
REPORT = ROOT / 'research/encyclopedia-59'
DATA = ROOT / 'app/src/main/assets/knowledge'


def rows(path):
    with path.open(encoding='utf-8') as f:
        return list(csv.DictReader(f, delimiter='\t'))


class Encyclopedia59(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        doc = json.loads((DATA / 'catalog-v1.json').read_text(encoding='utf-8'))
        cls.articles = doc['articles']
        cls.revision = doc['revision']
        cls.by_id = {a['id']: a for a in cls.articles}
        cls.photos = json.loads((DATA / 'photo-credits.json').read_text(encoding='utf-8'))

    def test_existing_user_keys_and_offline_availability(self):
        self.assertEqual(59, self.revision)
        self.assertEqual(1000, len(self.articles))
        ids = '\n'.join(sorted(self.by_id)).encode()
        self.assertEqual('4d90f9bfd30170a7045c41e70822c02c2ebc9e81cbc948c89cb7ef046daa82a0',
                         hashlib.sha256(ids).hexdigest())
        self.assertEqual(['amphibians-alpine-newt'], [a['id'] for a in self.articles if a['isArchived']])
        self.assertTrue(all(a['isOfflineAvailable'] for a in self.articles))

    def test_source_receipts_match_current_articles(self):
        legacy = rows(ROOT / 'research/encyclopedia-58/links70.tsv')
        newer = rows(ROOT / 'research/encyclopedia-57/newlinks.tsv')
        expected = {x['url'] for x in legacy} | {x['source'] for x in newer if x['HTTP'] != '200'}
        receipts = rows(REPORT / 'sources.tsv')
        self.assertEqual(82, len(receipts))
        self.assertEqual(expected, {x['url'] for x in receipts})
        priority = set()
        for x in receipts:
            linked = {a['id'] for a in self.articles if x['url'] == a['sourceUrl']
                      or any(e['sourceUrl'] == x['url'] for e in a.get('evidence', []))}
            self.assertTrue(linked)
            self.assertEqual(linked, set(x['ids'].split(',')))
            critical = {i for i in linked if self.by_id[i]['category'] in ('SAFETY', 'REGULATIONS')}
            self.assertEqual(critical, set() if x['priority'] == '-' else set(x['priority'].split(',')))
            if critical:
                priority.update(critical)
                host = urlsplit(x['evidenceURL']).hostname
                self.assertTrue(host == 'fish.gov.ru' or host == 'mchs.gov.ru'
                                or host.endswith(('.mchs.gov.ru', '.rospotrebnadzor.ru')))
            self.assertTrue(x['scope'] and x['GET'] and x['date'] == '2026-12-27')
        self.assertEqual(19, len(priority))
        self.assertEqual(10, sum(x['priority'] != '-' for x in receipts))

    def test_basin_list_is_not_a_legal_confirmation(self):
        revised = [a for a in self.articles if a['catalogRevision'] == 59]
        self.assertEqual(9, len(revised))
        for a in revised:
            self.assertEqual('fish.gov.ru', urlsplit(a['sourceUrl']).hostname)
            self.assertEqual('PARTIALLY_VERIFIED', a['sourceStatus'])
            self.assertIn('27.12.2026', a['body'])
            self.assertIn('не проверял', a['body'])

    def test_credits_and_exact_deeds(self):
        old = {x['id']: x for x in rows(ROOT / 'research/encyclopedia-58/photos.tsv')}
        new = rows(REPORT / 'media.tsv')
        self.assertEqual(582, len(new))
        self.assertEqual(set(old), set(self.photos))
        self.assertEqual(set(old), {x['id'] for x in new})
        self.assertEqual(27, sum(x['license'] == 'Public-domain' for x in old.values()))
        for x in new:
            i = x['id']
            p = self.photos[i]
            self.assertEqual(old[i]['sha256'], p['sha256'])
            self.assertEqual(self.by_id[i]['imageAssetPath'], p['assetPath'])
            self.assertEqual((old[i]['author'], old[i]['page']), (p['author'], p['sourceUrl']))
            self.assertEqual((p['license'], p['licenseUrl'], p['sha256']), (x['license'], x['deed'], x['sha256']))
            if i == 'fish-baikal-omul':
                self.assertEqual('CC0-1.0', p['license'])
                self.assertIn('/publicdomain/zero/1.0/', p['licenseUrl'])
                self.assertIn('CC0', x['template'])
            else:
                self.assertEqual(old[i]['license'], p['license'])
            if p['license'].endswith(('-DE', '-NL')):
                self.assertIn('/' + p['license'][-2:].lower(), p['licenseUrl'])
