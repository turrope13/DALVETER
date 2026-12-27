"""Offline R59 follow-up receipts, deliberately separate from live network status."""
import csv
import hashlib
import json
import unittest
from pathlib import Path
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[2]
REPORT = ROOT / 'research/encyclopedia-59'
ASSETS = ROOT / 'app/src/main/assets'


def read_rows(name):
    with (REPORT / name).open(encoding='utf-8') as f:
        return list(csv.DictReader(f, delimiter='\t'))


class FollowUp59(unittest.TestCase):
    def test_remaining_urls_are_accounted_for_without_promoting_alternatives(self):
        old = {x['url']: x for x in read_rows('sources.tsv')
               if x['method'] in ('alternative-index', 'unresolved')}
        receipts = read_rows('review38.tsv')
        self.assertEqual(38, len(receipts))
        self.assertEqual(set(old), {x['url'] for x in receipts})
        for row in receipts:
            url, proof = row['url'], row['evidenceURL']
            self.assertEqual(old[url]['ids'], row['ids'])
            self.assertTrue(row['scope'] and row['GET'])
            self.assertEqual('https', urlsplit(proof).scheme)
            if proof == url:
                self.assertIn(row['method'], ('page', 'indexed'), url)
            elif proof.rstrip('/') == url.rstrip('/'):
                self.assertEqual('canonical', row['method'], url)
            else:
                self.assertEqual('alternative', row['method'], url)
            if old[url]['priority'] != '-':
                self.assertTrue(urlsplit(proof).hostname.endswith(('.mchs.gov.ru', '.rospotrebnadzor.ru'))
                                or urlsplit(proof).hostname == 'mchs.gov.ru')

    def test_all_66_assets_and_original_comparison_boundaries(self):
        old = {x['id']: x for x in read_rows('media.tsv') if x['taxon'] == 'review'}
        review = read_rows('review66.tsv')
        self.assertEqual(66, len(review))
        self.assertEqual(set(old), {x['id'] for x in review})
        for row in review:
            key = row['id']
            self.assertEqual(old[key]['sha256'], row['assetSHA256'])
            data = ASSETS / 'knowledge/photos' / (row['assetSHA256'] + '.webp')
            self.assertEqual(row['assetSHA256'], hashlib.sha256(data.read_bytes()).hexdigest())
            self.assertTrue(row['note'] and row['evidence'].startswith('https://'))
            if row['originalGET'] == '200':
                self.assertRegex(row['originalSHA256'], r'^[0-9a-f]{64}$')
                self.assertTrue(0 <= float(row['MAE96']) <= 255)
            else:
                self.assertEqual(('-', '-'), (row['originalSHA256'], row['MAE96']))
            if key in ('bird-whooper-swan', 'plants-dandelion', 'mammal-siberian-chipmunk'):
                self.assertEqual('limited', row['scope'])

    def test_gbif_media_matches_exact_original_author_deed_and_taxon(self):
        records = json.loads((REPORT / 'gbif-media.json').read_text(encoding='utf-8'))
        credits = json.loads((ASSETS / 'knowledge/photo-credits.json').read_text(encoding='utf-8'))
        articles = json.loads((ASSETS / 'knowledge/catalog-v1.json').read_text(encoding='utf-8'))['articles']
        by_id = {a['id']: a for a in articles}
        media = {x['id']: x for x in read_rows('review66.tsv') if x['scope'] == 'gbif-media'}
        self.assertEqual(20, len(records))
        self.assertEqual(set(records), set(media))
        self.assertEqual(set(media), {k for k, v in credits.items()
                                     if urlsplit(v['sourceUrl']).hostname == 'www.inaturalist.org'})
        for key, record in records.items():
            row, source, credit = media[key], record['media'], credits[key]
            self.assertEqual('https://api.gbif.org/v1/occurrence/' + str(record['key']), row['evidence'])
            self.assertEqual(record['species'], by_id[key]['scientificName'])
            self.assertEqual(source['creator'], credit['author'])
            self.assertEqual(source['identifier'], credit['originalUrl'])
            self.assertEqual(source['references'], credit['sourceUrl'])
            self.assertEqual(source['license'].replace('http://', 'https://').rstrip('/'),
                             credit['licenseUrl'].rstrip('/'))
            self.assertEqual('CC-BY-4.0', credit['license'])
            self.assertEqual('200', row['originalGET'])
            self.assertLess(float(row['MAE96']), 1.0, key)
