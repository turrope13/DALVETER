import unittest
from compare import compare


def report(checks, files):
    return {'results': [{'name': name, 'status': status} for name,status in checks.items()],
            'inventory': [{'path': path, 'sha256': digest} for path,digest in files.items()]}


class RegressionTests(unittest.TestCase):
    def test_passing_check_removed_or_failed(self):
        r = compare(report({'a':'PASS','b':'PASS','c':'NOT_RUN'},{}), report({'a':'FAIL','c':'NOT_RUN'},{}))
        self.assertEqual([x['after'] for x in r['regressions']], ['FAIL','MISSING'])
    def test_new_and_blocked_check_not_previous_pass(self):
        r = compare(report({'a':'NOT_RUN'},{}), report({'a':'BLOCKED','b':'PASS'},{}))
        self.assertEqual(r['regressions'],[])
        self.assertEqual(r['new_checks'],['b'])
        self.assertEqual(r['currently_not_passing'],{'a':'BLOCKED'})
    def test_inventory_added_removed_modified(self):
        r = compare(report({}, {'a':'1','b':'2','c':'3'}), report({}, {'a':'9','c':'3','d':'4'}))
        self.assertEqual(r['added'], ['d']); self.assertEqual(r['removed'], ['b']); self.assertEqual(r['modified'], ['a'])

if __name__ == '__main__': unittest.main()
