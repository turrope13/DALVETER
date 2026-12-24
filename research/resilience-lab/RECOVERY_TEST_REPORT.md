# RECOVERY TEST REPORT (ЭТАП012 §2)

Date: 2026-12-24 · Isolated sandbox: `/home/user/resilience-test` (live worktree untouched)

## Setup
1. mini-git-repo with 3 commits (queue JSON, docs, source).
2. Simulated active work: 3 modified tracked files (queue → [1..5], notes v2,
   src/A.kt line), 2 untracked files (NEW_research.md, src_new.kt).
3. Checkpoint: `checkpoint.py --tag exp1` → OK (diff=595 B, untracked=2, skipped=0).

## Catastrophe simulation
- Bare remote cloned to JuiceFS (simulates surviving git object DB + GitHub).
- Working copy `rm -rf` (simulates /var/tmp wipe).
- Re-cloned from bare → working copy exists but all uncommitted work GONE
  (status clean, only 3 commits) — the loss scenario.

## Recovery
`recover.py --worktree <restored>` → **RESTORED untracked=2 diff=1**:
- `research/integration-lab/INTEGRATION_QUEUE.json` = `{"queue":[1,2,3,4,5]}` ✓
- `docs/notes.md` = "# doc v2 (uncommitted edit)" ✓
- `src/A.kt` last line = "modified code" ✓
- `docs/NEW_research.md` = "fresh research result" ✓
- `src_new.kt` = "wip code" ✓
**Zero data loss** — acceptance criterion met.

## Integrity test
- Corrupted `state.json` in checkpoint → recover refuses: `INTEGRITY FAIL`,
  **RC=2**, no partial restore. (After adding metadata parse guard.)
- Second run against already-restored tree: "exists, keep" for untracked,
  clean skip for already-applied diff — idempotent.

## Secret filter test
- File containing `ghp_...` token written as untracked → checkpoint reported
  `skipped=[{path: secret_conf.txt, reason: secret-pattern}]` — secret NOT stored.

## Worktree move (real, not simulated)
- `git worktree move` /var/tmp → /home/user failed: `Invalid cross-device link`
  (ext4→JuiceFS). Workaround: copy-verify + `worktree remove` + `worktree add
  --detach` at same SHA. Active worktree now lives on JuiceFS:
  `/home/user/dalveter-wt/base-f8dc` @ `81259a8f9` (clean).

## Verdict
PASS — sources, uncommitted changes, new files, documents and task queue all
restored without loss; integrity check and secret filtering verified.
