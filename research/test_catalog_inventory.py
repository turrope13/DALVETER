import unittest
import tomllib
from catalog_inventory import inventory


class InventoryTests(unittest.TestCase):
    def test_reference(self):
        data = tomllib.loads('[versions]\nv="2.0.21"\n[libraries]\na={module="org.example:lib",version.ref="v"}\n')
        self.assertEqual(inventory(data)['queries'], [{'package': {'ecosystem': 'Maven', 'name': 'org.example:lib'}, 'version': '2.0.21'}])

    def test_literal_and_deduplication(self):
        data = {'libraries': {'a': 'a.b:c:1.2', 'b': {'group': 'a.b', 'name': 'c', 'version': '1.2'}}}
        self.assertEqual(len(inventory(data)['queries']), 1)

    def test_bom_and_rich_version(self):
        data = {'libraries': {'bom_child': {'module': 'a:b'}, 'rich': {'module': 'a:c', 'version': {'strictly': '1.0'}}}}
        self.assertEqual(inventory(data)['unresolved_aliases'], ['bom_child', 'rich'])

    def test_dynamic_versions_and_missing_refs(self):
        data = {'libraries': {'dynamic': 'a:b:1.+', 'missing': {'module': 'a:c', 'version': {'ref': 'unknown'}}}}
        self.assertEqual(inventory(data)['queries'], [])
        self.assertEqual(inventory(data)['unresolved_aliases'], ['dynamic', 'missing'])


if __name__ == '__main__':
    unittest.main()
