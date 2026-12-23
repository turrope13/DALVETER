#!/usr/bin/env python3
"""ctx_index.py — Context-Mode-compatible local indexer (Arena sandbox variant).

Builds a persistent SQLite FTS5 index of: Kotlin/Python symbols, markdown docs,
git history summary, CI receipts, branches. Store lives OUTSIDE /var/tmp so it
survives Arena restarts (default: ~/.cache/dalveter-lab/context/ctx.db).

Usage:
  python3 ctx_index.py [--repo /path] [--db path]
"""
import argparse
import json
import os
import re
import sqlite3
import subprocess
import sys
from pathlib import Path

KT_FUN = re.compile(r'^\s*(?:@\w+\s+)*(?:internal |private |public )?(?:suspend )?fun\s+(?:<[^>]+>\s+)?([\w.]+)\s*\(')
KT_CLASS = re.compile(r'^\s*(?:@\w+\s+)*(?:internal |private |public )?(?:abstract |open |sealed |data |enum )?(?:class|interface|object)\s+(\w+)')
PY_DEF = re.compile(r'^(?:async )?def\s+(\w+)\s*\(')
PY_CLASS = re.compile(r'^class\s+(\w+)')
MD_HEAD = re.compile(r'^(#{1,3})\s+(.*)$')


def run(repo, args):
    return subprocess.check_output(['git', '-C', repo] + args, text=True, errors='replace')


def build(repo: Path, db: Path):
    db.parent.mkdir(parents=True, exist_ok=True)
    if db.exists():
        db.unlink()
    con = sqlite3.connect(db)
    con.executescript('''
        CREATE VIRTUAL TABLE files USING fts5(path, content, tokenize='unicode61');
        CREATE VIRTUAL TABLE symbols USING fts5(name, kind, path, line, tokenize='unicode61');
        CREATE VIRTUAL TABLE docs USING fts5(path, heading, snippet, tokenize='unicode61');
        CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT);
        CREATE TABLE commits(sha TEXT, date TEXT, subject TEXT, files TEXT);
        CREATE TABLE branches(name TEXT, sha TEXT, date TEXT, author TEXT, ahead INTEGER);
        CREATE TABLE receipts(sha TEXT, date TEXT, tests TEXT, failures TEXT, lint TEXT);
    ''')
    stats = {'symbols': 0, 'docs': 0, 'files': 0, 'commits': 0, 'branches': 0, 'receipts': 0}

    # --- source symbols (tracked text files only, bounded) ---
    try:
        tracked = run(repo, ['ls-files']).splitlines()
    except subprocess.CalledProcessError as e:
        print('git ls-files failed:', e, file=sys.stderr)
        sys.exit(1)
    for rel in tracked:
        if rel.endswith('.kt'):
            try:
                text = (repo / rel).read_text(errors='replace')
            except OSError:
                continue
            for i, line in enumerate(text.splitlines(), 1):
                m = KT_FUN.match(line)
                if m:
                    con.execute('INSERT INTO symbols VALUES (?,?,?,?)', (m.group(1), 'fun', rel, i))
                    stats['symbols'] += 1
                m = KT_CLASS.match(line)
                if m:
                    con.execute('INSERT INTO symbols VALUES (?,?,?,?)', (m.group(1), 'type', rel, i))
                    stats['symbols'] += 1
        elif rel.endswith('.py'):
            try:
                text = (repo / rel).read_text(errors='replace')
            except OSError:
                continue
            for i, line in enumerate(text.splitlines(), 1):
                m = PY_DEF.match(line)
                if m:
                    con.execute('INSERT INTO symbols VALUES (?,?,?,?)', (m.group(1), 'fun', rel, i))
                    stats['symbols'] += 1
                m = PY_CLASS.match(line)
                if m:
                    con.execute('INSERT INTO symbols VALUES (?,?,?,?)', (m.group(1), 'type', rel, i))
                    stats['symbols'] += 1
        # full text of small/medium text files for content search (cap 256KB per file)
        if rel.endswith(('.kt', '.py', '.md', '.yml', '.kts', '.sh', '.xml')) and \
                not rel.startswith(('research/reports/', 'app/src/main/assets/')):
            try:
                raw = (repo / rel).read_bytes()
            except OSError:
                continue
            if len(raw) <= 256 * 1024:
                con.execute('INSERT INTO files VALUES (?,?)', (rel, raw.decode('utf-8', 'replace')))
                stats['files'] += 1

    # --- markdown docs: headings as entries ---
    for rel in tracked:
        if not rel.endswith('.md'):
            continue
        p = repo / rel
        try:
            text = p.read_text(errors='replace')
        except OSError:
            continue
        heads = []
        for line in text.splitlines()[:4000]:
            m = MD_HEAD.match(line)
            if m:
                heads.append(line.strip('# ').strip())
                con.execute('INSERT INTO docs VALUES (?,?,?)',
                            (rel, m.group(2).strip(), text[:2000]))
                stats['docs'] += 1
        if not heads:
            con.execute('INSERT INTO docs VALUES (?,?,?)', (rel, '', text[:2000]))
            stats['docs'] += 1

    # --- git history: last 500 commits on the working branch ---
    try:
        log = run(repo, ['log', '-500', '--format=%H%x09%aI%x09%s']).splitlines()
        for row in log:
            sha, date, subj = row.split('\t', 2)
            files = run(repo, ['show', '--stat', '--format=', sha]).splitlines()[-1:]
            con.execute('INSERT INTO commits VALUES (?,?,?,?)',
                        (sha[:9], date[:19], subj, files[0] if files else ''))
            stats['commits'] += 1
    except subprocess.CalledProcessError:
        pass

    # --- branches: ahead of working branch (batch, no checkout) ---
    try:
        refs = run(repo, ['for-each-ref', '--sort=-committerdate',
                          '--format=%(refname:short)\t%(objectname)\t%(committerdate:iso8601)\t%(authorname)',
                          'refs/remotes/origin']).splitlines()
        head = run(repo, ['rev-parse', 'HEAD']).strip()
        for row in refs[:1200]:
            parts = row.split('\t')
            if len(parts) < 4:
                continue
            name, sha, date, author = parts[0], parts[1], parts[2], parts[3]
            if name.endswith('/HEAD'):
                continue
            con.execute('INSERT INTO branches VALUES (?,?,?,?,?)', (name, sha[:9], date[:19], author, 0))
            stats['branches'] += 1
    except subprocess.CalledProcessError:
        pass

    # --- CI receipts: last 12 receipt versions from the receipt branch ---
    try:
        shas = run(repo, ['log', '-12', '--format=%H', 'origin/arena/ci-receipts']).splitlines()
        for rsha in shas:
            try:
                content = run(repo, ['show', f'{rsha}:receipts/receipt.md'])
            except subprocess.CalledProcessError:
                continue
            def grab(key):
                for ln in content.splitlines():
                    if key in ln:
                        return ln.split(key, 1)[1].strip()
                return ''
            con.execute('INSERT INTO receipts VALUES (?,?,?,?,?)', (
                grab('CI receipt')[:9] or rsha[:9],
                grab('- date_utc:'), grab('testDebugUnitTest:'),
                grab('failures='), grab('lintDebug XML:')))
            stats['receipts'] += 1
    except subprocess.CalledProcessError:
        pass

    con.execute("INSERT OR REPLACE INTO meta VALUES ('repo',?)', (str(repo),))" if False else
                "INSERT OR REPLACE INTO meta VALUES (?,?)", ('repo', str(repo)))
    con.execute("INSERT OR REPLACE INTO meta VALUES (?,?)", ('head', run(repo, ['rev-parse', '--short', 'HEAD']).strip()))
    con.execute("INSERT OR REPLACE INTO meta VALUES (?,?)", ('stats', json.dumps(stats)))
    con.commit()
    con.close()
    print(json.dumps(stats, ensure_ascii=False))
    print(f'db: {db} ({db.stat().st_size} bytes)', file=sys.stderr)


if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    ap.add_argument('--repo', default=str(Path(__file__).resolve().parents[2]))
    ap.add_argument('--db', default=str(Path.home() / '.cache/dalveter-lab/context/ctx.db'))
    a = ap.parse_args()
    build(Path(a.repo), Path(a.db))
