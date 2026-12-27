"""Metadata regression only; not independent toxicology or species identification."""
import json
from pathlib import Path
import unittest
ROOT=Path(__file__).resolve().parents[2]
class FungiReview30(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        c=json.loads((ROOT/'app/src/main/assets/knowledge/catalog-v1.json').read_text())
        cls.catalog=c; cls.rows={x['id']:x for x in c['articles']}
    def test_revision_and_unique_ids(self):
        self.assertGreaterEqual(self.catalog['revision'],30)
        self.assertEqual(len(self.rows),len(self.catalog['articles']))
    def test_scoped_evidence(self):
        expected={'fungi-bitter-bolete':'Tylopilus felleus','fungi-false-chanterelle':'Hygrophoropsis aurantiaca','fungi-destroying-angel':'Amanita virosa','fungi-funeral-bell':'Galerina marginata','fungi-earthball':'Scleroderma citrinum','fungi-yellow-stainer':'Agaricus xanthodermus'}
        for ident,name in expected.items():
            with self.subTest(id=ident):
                row=self.rows[ident];self.assertEqual(row['scientificName'],name)
                self.assertEqual(row['sourceStatus'],'PARTIALLY_VERIFIED')
                self.assertTrue(row['verifiedAt']>0 and row['sourceUrl'].startswith('https://www.gbif.org/'))
                self.assertTrue(any(e['kind']=='TAXONOMY' and e['sourceUrl']==row['sourceUrl'] for e in row['evidence']))
                self.assertIn('этим источником не подтверждены',row['body'])
                self.assertIn('Не употребляй гриб',row['body'])
    def test_porcini_reference_does_not_confirm_edibility(self):
        row=self.rows['fungi-porcini'];self.assertEqual(row['sourceStatus'],'PARTIALLY_VERIFIED')
        self.assertIn('woodlandtrust.org.uk',row['sourceUrl'])
        self.assertIn('не подтверждает съедобность',row['body'])
        self.assertEqual(['TAXONOMY'],[e['kind'] for e in row['evidence']])
if __name__=='__main__': unittest.main()
