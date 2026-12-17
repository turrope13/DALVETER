import copy
import unittest

from verify_dalveter_ci_evidence import validate_evidence

REPO = 'turrope13/DALVETER'
SHA = 'a' * 40

def payload(names=('android-source-only', 'targeted-and-provenance')):
    return (
        dict(id=9001, status='completed', conclusion='success', run_attempt=2,
             head_sha=SHA, repository={'full_name': REPO}, head_repository={'full_name': REPO}),
        dict(total_count=len(names), jobs=[
            dict(name=name, status='completed', conclusion='success',
                 run_id=9001, run_attempt=2, head_sha=SHA) for name in names
        ]),
    )

class EvidenceTests(unittest.TestCase):
    def validates(self, run, jobs, *, profile='source', artifacts=None):
        return validate_evidence(run, jobs, expected_sha=SHA, expected_run_id=9001,
                                 profile=profile, artifacts=artifacts)

    def test_exact_source_requires_both_jobs(self):
        got = self.validates(*payload())
        self.assertEqual(got['head_sha'], SHA)
        self.assertEqual(got['required_jobs'], ['android-source-only', 'targeted-and-provenance'])
        self.assertEqual(got['run_attempt'], 2)

    def test_stale_head_and_wrong_run_are_rejected(self):
        for patch in ({'head_sha': 'b'*40}, {'id': 9002}):
            with self.subTest(patch=patch):
                run, jobs = payload(); run.update(patch)
                with self.assertRaises(ValueError):
                    self.validates(run, jobs)

    def test_other_repository_or_fork_is_rejected(self):
        for field in ('repository', 'head_repository'):
            with self.subTest(field=field):
                run, jobs = payload(); run[field]['full_name'] = 'unrelated/fork'
                with self.assertRaises(ValueError):
                    self.validates(run, jobs)

    def test_expected_job_must_pass(self):
        for field, value in [('conclusion','skipped'),('status','queued'),('run_attempt',1),
                             ('run_id',9010),('head_sha','b'*40)]:
            with self.subTest(field=field):
                run, jobs = payload(); jobs['jobs'][0][field] = value
                with self.assertRaises(ValueError):
                    self.validates(run, jobs)

    def test_unfinished_and_red_workflows_are_rejected(self):
        for field, value in [('status','in_progress'),('conclusion','failure')]:
            with self.subTest(field=field):
                run, jobs = payload(); run[field] = value
                with self.assertRaises(ValueError):
                    self.validates(run, jobs)

    def test_missing_duplicate_and_paginated_jobs_are_rejected(self):
        for names in [('android-source-only',), ('android-source-only','android-source-only','targeted-and-provenance')]:
            with self.subTest(names=names):
                with self.assertRaises(ValueError):
                    self.validates(*payload(names))
        run, jobs = payload(); jobs['total_count'] += 1
        with self.assertRaises(ValueError): self.validates(run, jobs)

    def test_native_requires_authoritative_empty_artifact_list(self):
        run, jobs = payload(('android-native',))
        got = self.validates(run, jobs, profile='native', artifacts={'total_count': 0, 'artifacts': []})
        self.assertEqual(got['artifacts_count'], 0)
        for artifact_page in (None, {'total_count': 1, 'artifacts': []},
                              {'total_count': 1, 'artifacts': [{'name':'some-output'}]}):
            with self.subTest(artifact_page=artifact_page):
                with self.assertRaises(ValueError):
                    self.validates(run, jobs, profile='native', artifacts=artifact_page)

    def test_malformed_expected_input_does_not_become_pass(self):
        run, jobs = payload()
        for bad in ('a'*39, None, 'b'*40):
            with self.subTest(bad=bad):
                with self.assertRaises(ValueError):
                    validate_evidence(run, jobs, expected_sha=bad, expected_run_id=9001, profile='source')

    def test_input_not_mutated_and_unrelated_jobs_not_pass_evidence(self):
        run, jobs = payload(('android-source-only','targeted-and-provenance','extra'))
        baseline = copy.deepcopy((run, jobs))
        got = self.validates(run, jobs)
        self.assertEqual((run,jobs), baseline)
        self.assertNotIn('extra', got['required_jobs'])

if __name__ == '__main__':
    unittest.main()
