# Master cycle — Super Lab + function registry

**Дата:** 2026-12-18  
**HEAD before this cycle:** `7f3447e`  
**Ветка:** `arena/f693796a-dalveter`  
**PR:** https://github.com/turrope13/DALVETER/pull/436 (base `integration/dalveter-unified-dot-20261218`)

## Archive vs product

`research/drive-backup-2026-12-18/DALVETER_backup_2026-12-18.zip` removed from HEAD. Provenance files stay. Outer ZIP remains on Drive and in git history `259dd25`. Not in `app/`.

## Super Lab

- `scripts/local/super-lab-session.sh` — branch pin + host python/shell (Kotlin optional)
- `scripts/local/audit-open-pr-blobs.py` — fetched `origin/pr/*` vs HEAD
- `scripts/local/build-function-registry.py` + `research/FUNCTION_REGISTRY.json|.tsv`
- `development/SUPER_LAB.md`

Host session: **SUPER_LAB_SESSION_HOST=PASS** (vectors 82, journal 12+11, restore 23, workflow policy 19/8 skip). Kotlin NOT_RUN.

## Parallel PRs vs HEAD

Older PRs 423–435 diverge because they lack super-lab files and later 422 safeguards. **Not wholesale merged.** Isolated missing hunks already on HEAD: GPX cancel, weather fail-closed, scoped codec, connect CR-EOF. Planner #434 not applied over `766f975`.

## Function registry

79 rows from FEATURE_MATRIX + three super-lab items. Android device status remains NOT_CONFIRMED. Counts: requires_improvement 62, partially_works 12, works 4, not_working 1. This is not Android acceptance.

## Actions

Field reliability Android JVM (all) **PASS** on previous SHA. Super Lab compose/remainder were still running when this cycle started; a new push re-runs them.
