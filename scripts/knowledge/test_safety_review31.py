"""Structural regression for the scoped editorial review, not medical validation."""
import json, unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
class SafetyReview31(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        data=json.loads((ROOT/'app/src/main/assets/knowledge/catalog-v1.json').read_text()); cls.rows={x['id']:x for x in data['articles']}; cls.revision=data['revision']
    def test_scoped_evidence(self):
        self.assertGreaterEqual(self.revision,31)
        for ident in ('safety-tick-attached','safety-mushroom-poisoning'):
            with self.subTest(id=ident):
                a=self.rows[ident];self.assertEqual(a['sourceStatus'],'PARTIALLY_VERIFIED');self.assertTrue(any(x['kind']=='SAFETY_GUIDANCE' and x['checkedOn']=='2026-12-12' and x['sourceUrl'].startswith('https://') for x in a['evidence']));self.assertIn('12.12.2026',a['body'])
    def test_tick_not_delayed(self):
        text=self.rows['safety-tick-attached']['body'];self.assertIn('Не откладывай удаление',text);self.assertIn('маслом',text);self.assertIn('не назначает лекарства',text)
    def test_poisoning_escalation_retained(self):
        text=self.rows['safety-mushroom-poisoning']['body'];self.assertIn('112',text);self.assertIn('не жди',text);self.assertIn('Не занимайся самолечением',text)
