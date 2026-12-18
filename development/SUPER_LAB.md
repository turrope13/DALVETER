# DALVETER Super Lab

Session-bound engineering lab on the current Arena branch. No APK/AAB, no `main` push, no automatic merge.

## New session

```bash
git rev-parse --abbrev-ref HEAD   # must stay arena/f693796a-dalveter
chmod +x scripts/local/super-lab-session.sh
bash scripts/local/super-lab-session.sh
python3 scripts/local/audit-open-pr-blobs.py
python3 scripts/local/build-function-registry.py
```

`scripts/local/arena-headless-env.sh` can provision Temurin 17 and Kotlin from GitHub when those hosts are reachable. Google Android SDK URLs are not available in the Arena sandbox; do not fake a local Android GREEN.

## GitHub Actions

- `dalveter-super-lab-android.yml` — partitioned source-only JVM/Lint, no packaging.
- Push trigger includes `arena/f693796a-dalveter`.
- Pull request trigger uses the integration candidate as base.

## Duplicate developments

Fetch a PR head as `refs/remotes/origin/pr/<n>` (not a local branch) and run `audit-open-pr-blobs.py`. Port only isolated missing hunks. Do not wholesale overwrite later 422 safeguards (#427/#430/#433/#434 Planner).
