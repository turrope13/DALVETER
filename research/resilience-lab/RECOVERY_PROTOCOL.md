# RECOVERY PROTOCOL (ЭТАП012 §2)

## Storage verdicts
- **Work in `/home/user` (JuiceFS)** — survives restarts (evidence: STORAGE_MATRIX.json).
- `/var/tmp` — wiped by platform policy between stages. Scratch only.
- `/tmp` — tmpfs (RAM). Never sole copies.
- GitHub `arena/ci-prod-003` — authoritative backup for committed work.

## Current layout
- Main clone: `/home/user/dalveter` (JuiceFS, git objects persistent).
- Active worktree: `/home/user/dalveter-wt/base-f8dc` (JuiceFS; moved from
  /var/tmp/dalveter/wt/base-f8dc on 2026-12-24 because of repeated wipes;
  `git worktree move` fails cross-device → re-created via clone-style add).
- Checkpoints: `~/.cache/dalveter-lab/checkpoints/ckpt-<UTC>-<tag>/` (JuiceFS).
- Context db: `~/.cache/dalveter-lab/context/ctx.db` (rebuild: `scripts/context/ctx_index.py`).

## Checkpoint rules (§2)
1. Run `python3 scripts/resilience/checkpoint.py --tag <name>`:
   - after every meaningful change, ~every 5 minutes of active work;
   - before environment-risky operations (long CI waits, experiments);
   - at end of each report cycle.
2. The script saves atomically (tmp dir + `os.replace`), with SHA-256 MANIFEST:
   - HEAD + branch + status, uncommitted diff, untracked text files (≤5MB each,
     ≤200MB total), snapshots of research docs/queue/AGENTS, context-index info.
3. Secrets are filtered by pattern (private keys, ghp_/github_pat_/AKIA/sk-/Bearer/
   password=) and skipped — never stored in checkpoints.
4. Checkpoints do NOT trigger CI and are NOT pushed.

## Recovery steps (after wipe/crash)
1. Ensure main clone exists at `/home/user/dalveter` (else re-clone from GitHub SSH).
2. `git worktree add --detach /home/user/dalveter-wt/base-f8dc <last-known-sha>`
   (or `arena/ci-prod-003`).
3. `python3 scripts/resilience/recover.py [--worktree ...] [--force]`
   — verifies MANIFEST integrity (RC=2 on corruption), refuses HEAD mismatch
   unless `--force`, restores untracked files (never overwrites existing),
   applies uncommitted diff (skips cleanly if HEAD moved), restores missing
   research snapshots.
4. Verify: `git status`, queue JSON loads, `scripts/context/ctx_query.py stats`.
5. If checkpoints lost: committed work is in GitHub; uncommitted work is lost —
   hence rule 1 (checkpoint every ~5 min).

## Atomicity & crash-safety
- Writes go to `.ckpt-tmp-*` sibling then `os.replace` (atomic on same fs).
- Manifest verified before restore; corrupt metadata → refuse (RC=2).
- Partial restore never overwrites existing files ("exists, keep").

## Experiment result
See RECOVERY_TEST_REPORT.md — catastrophe simulation passed: 3 modified files,
2 new files, research docs all restored without loss.
