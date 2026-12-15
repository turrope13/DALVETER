#!/usr/bin/env python3
"""Compare two LOCAL LAB JSON reports. Fails if a previously passing check stops passing
or if a previously recorded source/resource/test/script file disappears (unless approved)."""
import argparse
import json
from pathlib import Path


def compare(old, new):
    previous = {x['name']: x['status'] for x in old['results']}
    current = {x['name']: x['status'] for x in new['results']}
    before = {x['path']: x['sha256'] for x in old['inventory']}
    after = {x['path']: x['sha256'] for x in new['inventory']}
    return {
        'regressions': [{'name': name, 'before': status, 'after': current.get(name, 'MISSING')}
                        for name, status in sorted(previous.items()) if status == 'PASS' and current.get(name) != 'PASS'],
        'new_checks': sorted(current.keys() - previous.keys()),
        'currently_not_passing': {name: status for name, status in sorted(current.items()) if status != 'PASS'},
        'added': sorted(after.keys() - before.keys()),
        'removed': sorted(before.keys() - after.keys()),
        'modified': sorted(name for name in before.keys() & after.keys() if before[name] != after[name]),
    }


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('previous', type=Path)
    p.add_argument('current', type=Path)
    p.add_argument('--out', type=Path)
    p.add_argument('--allow-removed', action='append', default=[], metavar='PATH', help='Explicitly approved inventory removal; exact relative path')
    args = p.parse_args()
    result = compare(json.loads(args.previous.read_text()), json.loads(args.current.read_text()))
    result['unexpected_removed'] = sorted(set(result['removed']) - set(args.allow_removed))
    output = json.dumps(result, ensure_ascii=False, indent=2) + '\n'
    if args.out:
        args.out.write_text(output, encoding='utf-8')
    print(output, end='')
    return int(bool(result['regressions'] or result['unexpected_removed']))


if __name__ == '__main__':
    raise SystemExit(main())
