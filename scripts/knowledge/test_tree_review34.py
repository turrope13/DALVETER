"""Check the offline editorial records. This does not revalidate the external pages."""
import json
from pathlib import Path
import unittest
from urllib.parse import urlsplit

class TreeReview(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        root=Path(__file__).resolve().parents[2]
        data=json.loads((root/'app/src/main/assets/knowledge/catalog-v1.json').read_text())
        cls.revision=data['revision']
        rows={r['id']:r for r in data['articles']}
        cls.trees=[rows['plants-'+key] for key in 'pine spruce oak ash maple lime grey-alder black-alder aspen silver-birch downy-birch goat-willow'.split()]
        cls.review=(root/'docs/CYCLE_061_TREES.md').read_text()

    def test_revision(self):
        self.assertGreaterEqual(self.revision,34)
        self.assertTrue(all(r['catalogRevision']>=34 for r in self.trees))

    def test_sources(self):
        self.assertEqual(len(set(r['sourceUrl'] for r in self.trees)),12)
        for r in self.trees:
            link=urlsplit(r['sourceUrl'])
            self.assertEqual((link.scheme,link.hostname),('https','powo.science.kew.org'))
            self.assertIn(r['sourceUrl'],self.review)
            self.assertIn(r['scientificName'],r['sourceTitle'])

    def test_scope_and_status(self):
        for r in self.trees:
            self.assertEqual('PARTIALLY_VERIFIED',r['sourceStatus'])
            self.assertEqual([{'kind':'TAXONOMY','checkedOn':'2026-12-13','sourceUrl':r['sourceUrl']}],r['evidence'])
            self.assertIn('отдельной проверки', r['body'])
            self.assertFalse(r.get('subjects'))

    def test_regions(self):
        for r in self.trees:
            self.assertIn('CENTRAL',r['regions'])
            self.assertEqual(len(r['regions']),len(set(r['regions'])))
            self.assertIn('выборочный',r['regionalNotes'])

    def test_offline_cards(self):
        for r in self.trees:
            self.assertTrue(r['isOfflineAvailable'] and not r['isArchived'])
            self.assertIn('В полевом дневнике',r['body'])
            self.assertNotIn('справочная карточка',r['summary'])

if __name__=='__main__': unittest.main()
