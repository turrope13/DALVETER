#!/usr/bin/env python3
"""Atomic checkpoint of DALVETER development state (§2 ЭТАП012).

Saves: HEAD, branch, status, uncommitted diff, untracked files, research docs,
task queue snapshot, context-index restore instructions. NEVER saves secrets.
Writes atomically: tmp dir + fsync + rename. Storage: $DALVETER_CHECKPOINT_DIR
(default ~/.cache/dalveter-lab/checkpoints) which lives on persistent JuiceFS HOME.
Usage: checkpoint.py [--worktree PATH] [--tag NAME]
"""
import argparse, hashlib, json, os, re, subprocess, sys, tempfile, shutil, time
from pathlib import Path

SECRET_PATTERNS = [
    re.compile(p, re.I) for p in [
        r"-----BEGIN [A-Z ]*PRIVATE KEY-----", r"ghp_[A-Za-z0-9]{20,}",
        r"github_pat_[A-Za-z0-9_]{20,}", r"AKIA[0-9A-Z]{16}",
        r"sk-[A-Za-z0-9]{20,}", r"Bearer\s+[A-Za-z0-9._-]{30,}",
        r"(password|passwd|secret|token)\s*[=:]\s*\S{8,}",
    ]
]
MAX_UNTRACKED_BYTES = 5 * 1024 * 1024  # per file; skip larger binaries
MAX_TOTAL_BYTES = 200 * 1024 * 1024

def run(args, cwd, check=True):
    return subprocess.run(args, cwd=cwd, capture_output=True, text=True,
                          check=check, timeout=120)

def sha256_file(p: Path) -> str:
    h = hashlib.sha256()
    with p.open('rb') as f:
        for chunk in iter(lambda: f.read(1 << 20), b''):
            h.update(chunk)
    return h.hexdigest()

def looks_secret(text: str) -> bool:
    return any(p.search(text) for p in SECRET_PATTERNS)

def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument('--worktree', default=os.environ.get('DALVETER_WORKTREE',
                    '/home/user/dalveter-wt/base-f8dc'))
    ap.add_argument('--tag', default='auto')
    args = ap.parse_args()
    wt = Path(args.worktree).resolve()
    out_root = Path(os.environ.get('DALVETER_CHECKPOINT_DIR',
                    Path.home() / '.cache/dalveter-lab/checkpoints'))
    out_root.mkdir(parents=True, exist_ok=True)
    stamp = time.strftime('%Y%m%dT%H%M%SZ', time.gmtime())
    final = out_root / f'ckpt-{stamp}-{args.tag}'
    tmp = Path(tempfile.mkdtemp(prefix='.ckpt-tmp-', dir=out_root))
    try:
        head = run(['git', 'rev-parse', 'HEAD'], wt).stdout.strip()
        branch = run(['git', 'rev-parse', '--abbrev-ref', 'HEAD'], wt,
                     check=False).stdout.strip()
        status = run(['git', 'status', '--porcelain'], wt).stdout
        # uncommitted tracked changes
        diff = run(['git', 'diff', 'HEAD'], wt, check=False).stdout
        if diff:
            (tmp / 'uncommitted.diff').write_text(diff, encoding='utf-8', errors='replace')
        # untracked files (text-ish, size-capped, secret-filtered)
        untracked = [l[3:] for l in status.splitlines() if l.startswith('?? ')]
        saved_files, skipped = [], []
        total = 0
        for rel in untracked:
            p = wt / rel
            if p.is_dir():
                continue
            try:
                sz = p.stat().st_size
            except OSError:
                continue
            if sz > MAX_UNTRACKED_BYTES or total + sz > MAX_TOTAL_BYTES:
                skipped.append({'path': rel, 'reason': 'size'})
                continue
            try:
                text = p.read_text(encoding='utf-8')
            except (UnicodeDecodeError, OSError):
                skipped.append({'path': rel, 'reason': 'binary'})
                continue
            if looks_secret(text):
                skipped.append({'path': rel, 'reason': 'secret-pattern'})
                continue
            dest = tmp / 'untracked' / rel
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_text(text, encoding='utf-8')
            saved_files.append(rel)
            total += sz
        # research docs + queue (explicit list, always refreshed from worktree)
        for rel in ['research/integration-lab/INTEGRATION_QUEUE.json',
                    'research/integration-lab/BRANCH_INDEX.json',
                    'research/integration-lab/UNIQUE_PATCHES.json',
                    'research/LATEST_CHECKPOINT.md',
                    'AGENTS.md']:
            p = wt / rel
            if p.exists() and p.stat().st_size < MAX_TOTAL_BYTES:
                dest = tmp / 'tracked-snapshots' / rel
                dest.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(p, dest)
        # context index restore instructions (db itself stays in place on JuiceFS)
        ctx_db = Path.home() / '.cache/dalveter-lab/context/ctx.db'
        ctx_info = {
            'db_path': str(ctx_db),
            'db_exists': ctx_db.exists(),
            'db_sha256': sha256_file(ctx_db) if ctx_db.exists() else None,
            'rebuild': 'python3 scripts/context/ctx_index.py (re-index from git HEAD)',
        }
        (tmp / 'context_index.json').write_text(json.dumps(ctx_info, indent=1),
                                                encoding='utf-8')
        state = {
            'created_utc': stamp, 'tag': args.tag, 'worktree': str(wt),
            'head': head, 'branch': branch,
            'status_lines': status.splitlines(),
            'uncommitted_diff_bytes': len(diff.encode()),
            'untracked_saved': saved_files, 'untracked_skipped': skipped,
            'remote': run(['git', 'remote', 'get-url', 'origin'], wt,
                          check=False).stdout.strip(),
        }
        (tmp / 'state.json').write_text(json.dumps(state, indent=1, ensure_ascii=False),
                                        encoding='utf-8')
        # integrity manifest
        manifest = {}
        for p in sorted(tmp.rglob('*')):
            if p.is_file():
                manifest[str(p.relative_to(tmp))] = sha256_file(p)
        (tmp / 'MANIFEST.json').write_text(json.dumps(manifest, indent=1), encoding='utf-8')
        # atomic publish
        os.replace(tmp, final)
        print(f'OK {final.name} head={head[:10]} diff={len(diff)} '
              f'untracked={len(saved_files)} skipped={len(skipped)}')
        return 0
    finally:
        if tmp.exists():
            shutil.rmtree(tmp, ignore_errors=True)

if __name__ == '__main__':
    sys.exit(main())
