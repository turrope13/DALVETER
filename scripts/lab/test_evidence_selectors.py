import unittest
from evidence_selectors import select, scroll_candidates


def xml(*nodes): return '<hierarchy>'+''.join(nodes)+'</hierarchy>'
def node(text='', tag='', package='ru.dikora.app', enabled='true', bounds='[0,0][100,80]', cls='android.widget.TextView', scroll='false'):
    return f'<node text="{text}" resource-id="{tag}" package="{package}" enabled="{enabled}" bounds="{bounds}" class="{cls}" scrollable="{scroll}"/>'

class EvidenceTests(unittest.TestCase):
    def s(self,data,**kw): return select(data,size=(200,200),**kw)
    def test_literal_question(self): self.assertEqual(self.s(xml(node('Как ловить щуку?')),literal='Как ловить щуку?')['status'],'VISIBLE')
    def test_regex_question(self): self.assertEqual(self.s(xml(node('Как ловить щуку?')),pattern='Как ловить щуку?')['status'],'NOT_VISIBLE')
    def test_escaped_regex(self): self.assertEqual(self.s(xml(node('Как ловить щуку?')),pattern=r'Как ловить щуку\?')['status'],'VISIBLE')
    def test_exact(self): self.assertEqual(self.s(xml(node('Название поездки *')),literal='Название')['status'],'NOT_VISIBLE')
    def test_no_substring(self): self.assertEqual(self.s(xml(node('Места не выбраны')),literal='Места')['status'],'NOT_VISIBLE')
    def test_field_label(self): self.assertEqual(self.s(xml(node('Название поездки *')),literal='Название поездки *')['status'],'VISIBLE')
    def test_tag(self): self.assertEqual(self.s(xml(node(tag='ru.dikora.app:id/dv_gear_add')),tag='dv_gear_add')['status'],'VISIBLE')
    def test_ambiguous(self): self.assertEqual(self.s(xml(node('a'),node('a')),literal='a')['status'],'AMBIGUOUS')
    def test_foreign(self): self.assertEqual(self.s(xml(node('a',package='android')),literal='a')['status'],'NOT_VISIBLE')
    def test_disabled(self): self.assertEqual(self.s(xml(node('a',enabled='false')),literal='a')['status'],'NOT_VISIBLE')
    def test_offscreen(self): self.assertEqual(self.s(xml(node('a',bounds='[0,220][100,250]')),literal='a')['status'],'NOT_VISIBLE')
    def test_no_pass(self): self.assertFalse(self.s(xml(node('a')),literal='a')['device_test_passed'])
    def test_no_selector(self):
        with self.assertRaises(ValueError): self.s(xml())
    def test_multiple_selectors(self):
        with self.assertRaises(ValueError): self.s(xml(),literal='a',tag='dv_a')
    def test_dtd(self):
        with self.assertRaises(ValueError): self.s('<!DOCTYPE a><a/>',literal='a')
    def test_empty_literal(self):
        with self.assertRaises(ValueError): self.s(xml(),literal='')
    def test_scroll_axes(self):
        data=xml(node(cls='android.widget.HorizontalScrollView',scroll='true'),node(cls='android.widget.ScrollView',scroll='true'),node(cls='android.widget.ListView',scroll='true'))
        self.assertEqual([x['axis'] for x in scroll_candidates(data,(200,200))],['horizontal','vertical','unknown'])
    def test_scroll_foreign(self): self.assertEqual(scroll_candidates(xml(node(package='android',scroll='true')),(200,200)),[])

if __name__=='__main__': unittest.main()
