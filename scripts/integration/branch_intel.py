#!/usr/bin/env python3
"""branch_intel.py — batch analysis of all refs (no checkouts, git-native only).

Outputs into research/integration-lab/:
  BRANCH_INDEX.json      — machine index of every ref
  UNIQUE_PATCHES.json    — grouped unique (non-equivalent) commits
  INTEGRATION_QUEUE.json — prioritized queue (P0..P3 by area heuristics)
  INTEGRATION_REPORT.md  — human summary
"""
import json
import re
import subprocess
import sys
from collections import Counter, defaultdict
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
OUT = REPO / 'research' / 'integration-lab'

TECH = re.compile(r'(ci-receipts|shots-status|ui-screenshots|shots-|ci-k2|ci-prod)', re.I)
ARCH = re.compile(r'^(archive|archives|checkpoint|cleanup|audit|pre-cleanup)/', re.I)
ARENA_ARCH = re.compile(r'^arena/archive', re.I)
CAND = re.compile(r'^(arena/candidate|candidate)', re.I)
PROD = re.compile(r'^(development|feature|fix|dv-|hotfix|release|petro|main-dev)', re.I)

P0 = re.compile(r'(security|token|crash|anr|corrupt|data.?loss|integrity|backup|restore|privacy|permission)', re.I)
P1 = re.compile(r'(map|maplibre|gpx|gps|track|route|offline|weather|forecast|backup|sync)', re.I)
P2 = re.compile(r'(ai|qwen|gguf|intelligence|hunt|fish|mushroom|knowledge|encyclopedia|journal|gear|planner)', re.I)
P3 = re.compile(r'(design|ui|theme|motion|animation|compose|screen|accessibility|talkback)', re.I)


def git(*args, timeout=120):
    return subprocess.check_output(['git', '-C', str(REPO)] + list(args),
                                  text=True, errors='replace', timeout=timeout)


def classify(name):
    if TECH.search(name):
        return 'TECHNICAL'
    if ARCH.search(name) or ARENA_ARCH.match(name):
        return 'ARCHIVE'
    if CAND.match(name):
        return 'CANDIDATE'
    if PROD.match(name):
        return 'PRODUCT'
    if name.startswith('arena/'):
        return 'ARENA_EXPERIMENT'
    return 'OTHER'


def priority_for(subjects):
    blob = ' '.join(subjects)
    if P0.search(blob):
        return 'P0'
    if P1.search(blob):
        return 'P1'
    if P2.search(blob):
        return 'P2'
    if P3.search(blob):
        return 'P3'
    return 'P3'


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    refs = git('for-each-ref', '--sort=-committerdate',
               '--format=%(refname:short)\t%(objectname)\t%(committerdate:iso8601)\t%(authorname)',
               'refs/remotes/origin').splitlines()
    head = git('rev-parse', 'HEAD').strip()
    head_short = head[:9]

    index = []
    unique_map = defaultdict(list)   # sha9 -> {subjects, branches}
    queue = []
    stats = Counter()

    for row in refs:
        parts = row.split('\t')
        if len(parts) < 4:
            continue
        name, sha, date, author = parts[0], parts[1], parts[2], parts[3]
        if name.endswith('/HEAD'):
            continue
        short_name = name[7:] if name.startswith('origin/') else name
        cls = classify(short_name)
        stats[cls] += 1
        entry = {'branch': short_name, 'head': sha[:9], 'date': date[:19], 'author': author, 'class': cls}
        if cls in ('TECHNICAL', 'ARCHIVE'):
            # do not waste analysis on these
            entry['integration'] = 'NOT_APPLICABLE'
            index.append(entry)
            continue
        # merge-base (cheap) + cherry ONLY for promising/small branches (patch-id is expensive)
        try:
            mb = git('merge-base', head, sha).strip()[:9]
        except subprocess.CalledProcessError:
            mb = '?'
        unique, equiv = [], 0
        ahead = 0
        try:
            ahead = int(git('rev-list', '--count', f'{head}..{sha}').strip())
        except (subprocess.CalledProcessError, ValueError):
            ahead = -1
        entry['ahead'] = ahead
        do_cherry = cls in ('PRODUCT', 'CANDIDATE') and 0 < ahead <= 150
        if do_cherry:
            try:
                cherry = git('cherry', head, sha, timeout=60).splitlines()
                unique = [ln.split()[1] for ln in cherry if ln.startswith('+')]
                equiv = sum(1 for ln in cherry if ln.startswith('-'))
            except subprocess.CalledProcessError:
                unique, equiv = [], 0
        elif ahead > 150:
            entry['integration'] = 'BLOCKED_LARGE'

        entry['merge_base'] = mb
        entry['unique_commits'] = len(unique)
        entry['equivalent_patches'] = equiv
        entry['files_touched'] = 0
        subjects = []
        if unique:
            # subjects + files of the FRESHEST unique commits (branch-specific,
            # not the shared base that every branch carries)
            for u in unique[-25:]:
                try:
                    subj = git('log', '-1', '--format=%s', u).strip()
                    subjects.append(subj)
                    files = git('diff-tree', '--no-commit-id', '--name-only', '-r', u).splitlines()
                    entry['files_touched'] += len(files)
                    unique_map[u[:9]].append({'subject': subj, 'branch': short_name})
                except subprocess.CalledProcessError:
                    pass
        entry['sample_subjects'] = subjects[:8]
        if cls in ('PRODUCT', 'CANDIDATE', 'ARENA_EXPERIMENT', 'OTHER'):
            if entry.get('integration') == 'BLOCKED_LARGE':
                pass
            elif len(unique) == 0:
                entry['integration'] = 'ALREADY_INTEGRATED'
            elif equiv > 0 and len(unique) <= 5:
                entry['integration'] = 'REQUIRES_ADAPTATION'
            else:
                entry['integration'] = 'READY_TO_INTEGRATE' if cls in ('PRODUCT', 'CANDIDATE') else 'UNIQUE_REVIEW'
            if entry['integration'] in ('READY_TO_INTEGRATE', 'REQUIRES_ADAPTATION', 'UNIQUE_REVIEW'):
                queue.append({
                    'branch': short_name, 'head': sha[:9], 'class': cls,
                    'unique': len(unique), 'equivalent': equiv,
                    'priority': priority_for(subjects),
                    'files_touched': entry['files_touched'],
                    'subjects': subjects[:6],
                    'integration': entry['integration'],
                })
        else:
            entry['integration'] = 'NOT_APPLICABLE'
        index.append(entry)

    # group duplicates by unique sha
    grouped = {sha: v for sha, v in sorted(unique_map.items(), key=lambda kv: -len(kv[1]))}
    queue.sort(key=lambda q: (q['priority'], -q['unique']))

    (OUT / 'BRANCH_INDEX.json').write_text(json.dumps(index, ensure_ascii=False, indent=1), encoding='utf-8')
    (OUT / 'UNIQUE_PATCHES.json').write_text(json.dumps(grouped, ensure_ascii=False, indent=1), encoding='utf-8')
    (OUT / 'INTEGRATION_QUEUE.json').write_text(json.dumps(queue, ensure_ascii=False, indent=1), encoding='utf-8')

    # report
    n_unique_total = sum(len(v) for v in grouped.values())
    by_prio = Counter(q['priority'] for q in queue)
    by_int = Counter(q['integration'] for q in queue)
    lines = [
        '# INTEGRATION REPORT (ЭТАП010 §3)',
        '',
        f'- Generated: 2026-12-23 · candidate HEAD `{head_short}` · refs analyzed: **{len(index)}**',
        f'- Classification: ' + ', '.join(f'{k}={v}' for k, v in stats.most_common()),
        f'- Unique (non-equivalent) commits across product branches: **{n_unique_total}** '
        f'(grouped into {len(grouped)} distinct patches)',
        f'- Queue: {len(queue)} branches — ' + ', '.join(f'{k}={v}' for k, v in by_prio.most_common()),
        f'- Integration verdicts in queue: ' + ', '.join(f'{k}={v}' for k, v in by_int.most_common()),
        '',
        '## Top integration candidates',
        '',
        '| Prio | Branch | Unique | Files | Verdict | Sample subjects |',
        '|---|---|---|---|---|---|',
    ]
    for q in queue[:25]:
        subj = '; '.join(s[:70] for s in q['subjects'][:2]) or '—'
        lines.append(f"| {q['priority']} | `{q['branch']}` | {q['unique']} | {q['files_touched']} | "
                     f"{q['integration']} | {subj} |")
    lines += [
        '',
        '## Files',
        '- `BRANCH_INDEX.json` — all refs with merge-base/cherry verdicts',
        '- `UNIQUE_PATCHES.json` — distinct unique patches (sha → branches/subjects)',
        '- `INTEGRATION_QUEUE.json` — prioritized work queue (P0 security … P3 polish)',
        '',
        'Method: `git for-each-ref` + `git merge-base` + `git cherry` (patch-id equivalence) + `git diff-tree`. '
        'No checkouts, no history rewriting. Technical/archive refs are classified, not deep-analyzed.',
    ]
    (OUT / 'INTEGRATION_REPORT.md').write_text('\n'.join(lines) + '\n', encoding='utf-8')
    print(json.dumps({'refs': len(index), 'classes': dict(stats), 'queue': len(queue),
                      'unique_patches': len(grouped), 'prio': dict(by_prio)}, ensure_ascii=False))


if __name__ == '__main__':
    sys.exit(main())
