# DALVETER backup — 2026-12-18

Backup of the local work in `/home/user/DALVETER`.

## Source state

- Branch: `arena/dalveter-super-lab-20261218`
- HEAD: `8a7056cbaa3c765b6858860b850024ad63eb1ab0`
- Baseline: `origin/pr/422`
- Working tree was clean when this backup was prepared.
- Ten local commits are recorded in `local-commits.txt` and their binary patches in `local-commits.patch`.

## Contents

- `source-head.zip` — ZIP archive of the committed `HEAD` tree, produced with `git archive`.
- `local-history.bundle` — Git bundle created from `HEAD`; it does not contain `.git/config` or credentials.
- `local-commits.patch` — `git format-patch --stdout --binary origin/pr/422..HEAD`.
- `local-commits.txt` — exact local commit IDs and subjects.
- `SHA256SUMS.txt` — SHA-256 checksums for the backup artifacts.

## Exclusions and limits

No `.git/config`, credential files, `.netrc`, caches, generated dependency/build directories, untracked temporary files, or external Dropbox archives were intentionally included. Product source files whose names contain words such as “Credential” are source code, not credential stores.

This is a backup, not an acceptance result. Android/Gradle tests, Lint, device tests, remote Actions, APK/AAB, push, PR, merge, and the historical `DALVETER_ASSETS_FINAL.zip` comparison remain NOT_RUN or blocked as recorded in the reports.
