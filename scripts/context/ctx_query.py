#!/usr/bin/env python3
"""ctx_query.py — selective context retrieval (keeps big data OUT of model context).

Modes:
  search <query> [--limit N]     FTS5 search across files/symbols/docs/commits
  sym <name>                     exact symbol lookup (class/function)
  file <path> [--range A:B]      selective read (line range, default head 80)
  log <path> [--markers]         extract only significant lines (e:, FAILED, ERROR) + tail
  receipts [--last N]            compact CI receipt history
  stats                          index stats + size comparison helper
"""
import argparse
import re
import sqlite3
import sys
from pathlib import Path

MARKERS = re.compile(r'(e: |FAILED|failures=[1-9]|BUILD FAILED|Exception|error:|GUARD_|BLOCKED)', re.I)


def db_path(args):
    return Path(args.db)


def cmd_search(args):
    con = sqlite3.connect(db_path(args))
    out = []
    for table, cols in (('files', 'path'), ('symbols', 'name,kind,path,line'),
                        ('docs', 'path,heading'), ('commits', 'sha,subject')):
        try:
            rows = con.execute(
                f"SELECT {cols}, snippet({table}, 1, '[', ']', '…', 12) FROM {table} "
                f"WHERE {table} MATCH ? LIMIT ?", (args.query, args.limit)).fetchall()
        except sqlite3.OperationalError:
            continue
        for r in rows:
            out.append(f'{table}: ' + ' | '.join(str(x) for x in r))
    con.close()
    text = '\n'.join(out) if out else '(no matches)'
    print(text)
    print(f'\n[ctx] output {len(text)} bytes', file=sys.stderr)


def cmd_sym(args):
    con = sqlite3.connect(db_path(args))
    rows = con.execute(
        "SELECT name, kind, path, line FROM symbols WHERE name = ? OR name LIKE ? LIMIT 20",
        (args.name, f'%{args.name}')).fetchall()
    con.close()
    if not rows:
        print('(no symbol)')
        return
    for name, kind, path, line in rows:
        print(f'{kind}\t{name}\t{path}:{line}')


def cmd_file(args):
    p = Path(args.repo) / args.path
    if not p.exists():
        print(f'(missing) {p}', file=sys.stderr)
        sys.exit(1)
    lines = p.read_text(errors='replace').splitlines()
    if args.range:
        a, b = (int(x) for x in args.range.split(':'))
        seg = lines[max(0, a - 1):b]
    else:
        seg = lines[:args.head]
    text = '\n'.join(seg)
    print(text)
    print(f'\n[ctx] {len(lines)} lines total, showing {len(seg)} ({len(text)} bytes)', file=sys.stderr)


def cmd_log(args):
    p = Path(args.path)
    if not p.exists():
        print('(missing)', file=sys.stderr)
        sys.exit(1)
    raw = p.read_bytes()
    text = raw.decode('utf-8', 'replace')
    lines = text.splitlines()
    if args.markers:
        kept = [ln for ln in lines if MARKERS.search(ln)]
        out = '\n'.join(kept[-args.limit:]) if kept else '\n'.join(lines[-args.limit:])
    else:
        out = '\n'.join(lines[-args.limit:])
    print(out)
    print(f'\n[ctx] raw {len(raw)} bytes / {len(lines)} lines -> shown {len(out)} bytes '
          f'({100 * len(out) // max(1, len(raw))}% of raw)', file=sys.stderr)


def cmd_receipts(args):
    con = sqlite3.connect(db_path(args))
    rows = con.execute(
        "SELECT sha, date, tests, failures, lint FROM receipts ORDER BY date DESC LIMIT ?",
        (args.last,)).fetchall()
    con.close()
    for r in rows:
        print('\t'.join(str(x) for x in r))


def cmd_stats(args):
    con = sqlite3.connect(db_path(args))
    meta = dict(con.execute('SELECT key, value FROM meta').fetchall())
    counts = {t: con.execute(f'SELECT count(*) FROM {t}').fetchone()[0]
              for t in ('files', 'symbols', 'docs', 'commits', 'branches', 'receipts')}
    con.close()
    print('meta:', meta)
    print('counts:', counts)


if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    ap.add_argument('--db', default=str(Path.home() / '.cache/dalveter-lab/context/ctx.db'))
    ap.add_argument('--repo', default=str(Path(__file__).resolve().parents[2]))
    sub = ap.add_subparsers(dest='cmd', required=True)
    s = sub.add_parser('search'); s.add_argument('query'); s.add_argument('--limit', type=int, default=15)
    s.set_defaults(fn=cmd_search)
    s = sub.add_parser('sym'); s.add_argument('name'); s.set_defaults(fn=cmd_sym)
    s = sub.add_parser('file'); s.add_argument('path'); s.add_argument('--range'); s.add_argument('--head', type=int, default=80)
    s.set_defaults(fn=cmd_file)
    s = sub.add_parser('log'); s.add_argument('path'); s.add_argument('--markers', action='store_true'); s.add_argument('--limit', type=int, default=40)
    s.set_defaults(fn=cmd_log)
    s = sub.add_parser('receipts'); s.add_argument('--last', type=int, default=8); s.set_defaults(fn=cmd_receipts)
    s = sub.add_parser('stats'); s.set_defaults(fn=cmd_stats)
    a = ap.parse_args()
    a.fn(a)
