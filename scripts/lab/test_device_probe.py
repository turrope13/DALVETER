import unittest
from unittest.mock import Mock
from device_probe import center, locate, find_with_scroll, Adb


def node(tag='dv_gear_add',package='ru.dikora.app',enabled='true',bounds='[0,0][100,80]'):
    return f'<node resource-id="{tag}" package="{package}" enabled="{enabled}" bounds="{bounds}"/>'
def tree(*nodes): return '<hierarchy>'+''.join(nodes)+'</hierarchy>'

class ProbeTests(unittest.TestCase):
    def test_exact_id(self): self.assertEqual(locate(tree(node()),'dv_gear_add',(200,200)),(50,40))
    def test_prefixed_id(self): self.assertEqual(locate(tree(node('ru.dikora.app:id/dv_gear_add')),'dv_gear_add',(200,200)),(50,40))
    def test_disabled(self): self.assertIsNone(locate(tree(node(enabled='false')),'dv_gear_add',(200,200)))
    def test_wrong_package(self): self.assertIsNone(locate(tree(node(package='android')),'dv_gear_add',(200,200)))
    def test_offscreen(self): self.assertIsNone(locate(tree(node(bounds='[210,0][300,80]')),'dv_gear_add',(200,200)))
    def test_clip(self): self.assertEqual(center('[180,180][400,400]',(200,200)),(190,190))
    def test_invalid_bounds(self): self.assertIsNone(center('broken',(200,200)))
    def test_ambiguous(self):
        with self.assertRaises(ValueError): locate(tree(node(),node()),'dv_gear_add',(200,200))
    def test_dtd(self):
        with self.assertRaises(ValueError): locate('<!DOCTYPE foo><foo/>','dv_gear_add',(200,200))
    def test_tag_injection(self):
        with self.assertRaises(ValueError): locate(tree(node()),'dv_.*',(200,200))
    def test_scroll(self):
        snap=Mock(side_effect=[tree(),tree(node())]); swipe=Mock()
        self.assertEqual(find_with_scroll(snap,swipe,'dv_gear_add',(200,200),'left',2),(50,40));swipe.assert_called_once_with('left')
    def test_limit(self):
        snap=Mock(return_value=tree());swipe=Mock()
        with self.assertRaises(LookupError): find_with_scroll(snap,swipe,'dv_gear_add',(200,200),'up',2)
        self.assertEqual(snap.call_count,3);self.assertEqual(swipe.call_count,2)
    def test_no_swipe_if_found(self):
        swipe=Mock();find_with_scroll(lambda:tree(node()),swipe,'dv_gear_add',(200,200),'up',2);swipe.assert_not_called()
    def test_no_physical_device(self):
        with self.assertRaises(ValueError): Adb('phone123')
    def test_invalid_direction(self):
        with self.assertRaises(ValueError): find_with_scroll(Mock(),Mock(),'dv_gear_add',(200,200),'bad',2)

if __name__=='__main__': unittest.main()
