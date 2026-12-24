#!/usr/bin/env python3
"""Restore DALVETER worktree state from a checkpoint (§2 ЭТАП012).

Verifies MANIFEST integrity, then restores: uncommitted diff (git apply),
untracked files, tracked snapshots (research/queue). Refuses if worktree
HEAD differs from checkpoint unless --force. Usage: recover.py [CKPT_DIR] [--force]
"""
import argparse, hashlib, json, subprocess, sys
from pathlib import Path

def sha256_file(p: Path) -> str:
    h = hashlib.sha256()
    with p.open('rb') as f:
        for chunk in iter(lambda: f.read(1 << 20), b''):
            h.update(chunk)
    return h.hexdigest()

def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument('ckpt', nargs='?', default=None)
    ap.add_argument('--worktree', default='/home/user/dalveter-wt/base-f8dc')
    ap.add_argument('--force', action='store_true')
    a = ap.parse_args()
    import os
    root = Path(os.environ.get('DALVETER_CHECKPOINT_DIR',
               Path.home() / '.cache/dalveter-lab/checkpoints'))
    ckpt = Path(a.ckpt) if a.ckpt else sorted(root.glob('ckpt-*'))[-1]
    wt = Path(a.worktree)
    try:
        state = json.loads((ckpt / 'state.json').read_text())
        manifest = json.loads((ckpt / 'MANIFEST.json').read_text())
    except (OSError, ValueError) as e:
        print(f'INTEGRITY FAIL: unreadable checkpoint metadata: {e}', file=sys.stderr)
        return 2
    bad = [k for k, v in manifest.items()
           if not (ckpt / k).exists() or sha256_file(ckpt / k) != v]
    if bad:
        print(f'INTEGRITY FAIL: {bad}', file=sys.stderr)
        return 2
    head = subprocess.run(['git', 'rev-parse', 'HEAD'], cwd=wt,
                          capture_output=True, text=True).stdout.strip()
    if head != state['head'] and not a.force:
        print(f'HEAD mismatch: now={head[:10]} ckpt={state["head"][:10]} '
              '(use --force to apply anyway)', file=sys.stderr)
        return 3
    # 1. untracked files
    restored = 0
    udir = ckpt / 'untracked'
    if udir.exists():
        for p in udir.rglob('*'):
            if p.is_file():
                dest = wt / p.relative_to(udir)
                if dest.exists():
                    print(f'  exists, keep: {dest.relative_to(wt)}')
                    continue
                dest.parent.mkdir(parents=True, exist_ok=True)
                dest.write_text(p.read_text(encoding='utf-8'), encoding='utf-8')
                restored += 1
    # 2. uncommitted diff
    diff_file = ckpt / 'uncommitted.diff'
    applied = 0
    if diff_file.exists() and diff_file.stat().st_size:
        r = subprocess.run(['git', 'apply', '--check', str(diff_file)], cwd=wt,
                           capture_output=True, text=True)
        if r.returncode == 0:
            subprocess.run(['git', 'apply', str(diff_file)], cwd=wt, check=True)
            applied = 1
        else:
            print(f'  diff not applicable (HEAD moved?): {r.stderr.strip()[:200]}')
    # 3. tracked snapshots (research docs/queue) — only if missing or older
    snap = 0
    sdir = ckpt / 'tracked-snapshots'
    if sdir.exists():
        for p in sdir.rglob('*'):
            if p.is_file():
                dest = wt / p.relative_to(sdir)
                if not dest.exists():
                    dest.parent.mkdir(parents=True, exist_ok=True)
                    dest.write_text(p.read_text(encoding='utf-8'), encoding='utf-8')
                    snap += 1
    print(f'RESTORED ckpt={ckpt.name} untracked={restored} diff={applied} '
          f'snapshots={snap} head={state["head"][:10]}')
    return 0

if __name__ == '__main__':
    sys.exit(main())
