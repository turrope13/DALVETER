import csv
import unittest
from check_sources import articles, credits, photos, refs, out, api
from check_names import lookup
from review import read, norm

def table(name):
    with (out/(name+'.csv')).open() as f:
        return list(csv.DictReader(f))

class ReviewTest(unittest.TestCase):
    def test_inventory(self):
        cards=table('CARDS')
        self.assertEqual([x['id'] for x in articles],[x['id'] for x in cards])
        self.assertEqual(999,sum(x['disposition']=='HOLD' for x in cards))
        self.assertEqual(['amphibians-alpine-newt'],[x['id'] for x in cards if x['disposition']=='ARCHIVE'])
        self.assertEqual(len(table('CITATIONS')),sum(1+len(a.get('evidence',[])) for a in articles))

    def test_media(self):
        media=table('MEDIA')
        self.assertEqual([(k,p['assetPath']) for k,p in photos],[(m['id'],m['asset']) for m in media])
        self.assertTrue(all(m['rights']=='HOLD' for m in media))
        self.assertEqual(633,len({m['pixel_sha256'] for m in media}))

    def test_every_link_accounted_for(self):
        ledger={**read('gbif'),**read('pages'),**read('commons')}
        self.assertFalse({api(url) or url for url in refs}-ledger.keys())
        self.assertFalse({p['sourceUrl'] for _,p in photos}-ledger.keys())
        self.assertFalse(set(filter(None,map(lookup,articles)))-read('names').keys())

    def test_exact_name_requires_rank_and_status(self):
        for row in table('CARDS'):
            if row['name_result']=='exact_name_only':
                self.assertEqual('SPECIES',row['rank'])
                self.assertEqual('ACCEPTED',row['status'])
                self.assertTrue(row['latin'])
                self.assertEqual(norm(row['latin']),norm(row['gbif']))

    def test_changed_counts_and_synonym_links(self):
        cards={c['id']:c for c in table('CARDS')}
        for row in cards.values():
            if row['bundled_count'] and row['response_count']:
                self.assertEqual(row['bundled_count']!=row['response_count'],'refresh_count' in row['flags'])
        self.assertEqual('5218823',cards['mammals-mink']['accepted_key'])
        self.assertNotIn('check_scope',cards['mammals-mink']['flags'])
        self.assertIn('regional_document_only',cards['fish-common-minnow']['flags'])

    def test_all_active_latin_names_checked(self):
        rows=[r for r in table('CARDS') if r['latin'] and r['disposition']=='HOLD']
        self.assertEqual(len(rows),822)
        for row in rows:
            self.assertTrue(row['gbif_key'] or row['secondary_match'], row['id'])

    def test_source_response_alone_never_confirms_species(self):
        rows={r['id']:r for r in table('CARDS')}
        self.assertNotEqual('exact_name_only',rows['plant-birch']['name_result'])
        self.assertEqual('HOLD',rows['bird-great-spotted-woodpecker']['disposition'])

    def test_deed_locale_is_not_a_jurisdiction(self):
        from review import path
        base='https://creativecommons.org/licenses/by-sa/3.0'
        self.assertEqual(path(base+'/nl'),path(base+'/nl/deed.en'))
        self.assertNotEqual(path(base+'/nl'),path(base+'/de/deed.en'))
        self.assertNotEqual(path(base),path(base+'/nl/deed.en'))
