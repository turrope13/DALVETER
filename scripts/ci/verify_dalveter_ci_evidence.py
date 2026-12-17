#!/usr/bin/env python3
"""Verify evidence from an exact DALVETER Actions attempt; never execute input."""
import argparse
import json
import re
from pathlib import Path

REPOSITORY = 'turrope13/dalveter'
PROFILES = {
    'source': ('android-source-only', 'targeted-and-provenance'),
    'native': ('android-native',),
}
MAX_INPUT_SIZE = 2 * 1024 * 1024

def object_map(obj):
    return obj if isinstance(obj, dict) else {}

def positive_id(value):
    return type(value) is int and value > 0

def check(condition, reason):
    if not condition:
        raise ValueError(reason)

def validate_evidence(run, jobs, *, expected_sha, expected_run_id, profile, artifacts=None):
    check(isinstance(expected_sha, str) and re.fullmatch(r'[a-f0-9]{40}', expected_sha),
          'expected full lowercase commit SHA')
    check(positive_id(expected_run_id), 'expected positive run ID')
    check(isinstance(profile, str) and profile in PROFILES, 'unknown verification profile')
    run, jobs = object_map(run), object_map(jobs)
    for field in ('repository', 'head_repository'):
        name = object_map(run.get(field)).get('full_name')
        check(isinstance(name, str) and name.lower() == REPOSITORY, 'run is not from the authorized repository')
    check(run.get('id') == expected_run_id and run.get('head_sha') == expected_sha,
          'run ID or exact commit does not match')
    check(run.get('status') == 'completed' and run.get('conclusion') == 'success',
          'workflow has not completed successfully')
    attempt = run.get('run_attempt')
    check(positive_id(attempt), 'run attempt is missing or invalid')
    rows = jobs.get('jobs')
    check(isinstance(rows, list) and type(jobs.get('total_count')) is int
          and jobs['total_count'] == len(rows) and len(rows) <= 100,
          'job list is incomplete or malformed')
    check(all(isinstance(row, dict) for row in rows), 'job list contains a malformed row')
    required = PROFILES[profile]
    for name in required:
        matches = [row for row in rows if row.get('name') == name]
        check(len(matches) == 1, f'{name}: expected exactly one job')
        row = matches[0]
        check(row.get('run_id') == expected_run_id and row.get('head_sha') == expected_sha
              and row.get('run_attempt') == attempt, f'{name}: belongs to another run, commit or attempt')
        check(row.get('status') == 'completed' and row.get('conclusion') == 'success',
              f'{name}: not completed successfully')
    allowed_artifacts = None
    if profile == 'native':
        page = object_map(artifacts)
        check(type(page.get('total_count')) is int and page['total_count'] == 0
              and page.get('artifacts') == [], 'native audit requires a verified empty artifact list')
        allowed_artifacts = 0
    return {
        'profile': profile, 'run_id': expected_run_id, 'run_attempt': attempt,
        'head_sha': expected_sha, 'required_jobs': list(required),
        'artifacts_count': allowed_artifacts,
    }

def read_json(path):
    with Path(path).open('rb') as handle:
        payload = handle.read(MAX_INPUT_SIZE + 1)
    check(len(payload) <= MAX_INPUT_SIZE, 'input file exceeds the evidence size limit')
    return json.loads(payload)

def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--sha', required=True)
    cli.add_argument('--id', required=True, type=int)
    cli.add_argument('--profile', required=True, choices=PROFILES)
    cli.add_argument('--run', required=True)
    cli.add_argument('--jobs', required=True)
    cli.add_argument('--artifacts')
    a = cli.parse_args()
    try:
        result = validate_evidence(
            read_json(a.run), read_json(a.jobs), expected_sha=a.sha,
            expected_run_id=a.id, profile=a.profile,
            artifacts=read_json(a.artifacts) if a.artifacts else None,
        )
    except (OSError, ValueError) as error:
        cli.exit(2, f'EVIDENCE BLOCKED: {error}\n')
    print(json.dumps(result, sort_keys=True))

if __name__ == '__main__':
    main()
