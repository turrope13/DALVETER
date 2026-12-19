# DALVETER latest checkpoint

19 декабря 2026, 03:50 МСК. Working draft: [#437](https://github.com/turrope13/DALVETER/pull/437). Integration base: #422 at `b4a1bfcac90081cbec77f8469b892661a655542f`. No merge or release authorization.

## Last fully verified revision

- `a14847840f1a37075ca0d22910b6ec1e535412b8`, [Android source-only run 50413676471](https://github.com/turrope13/DALVETER/actions/runs/50413676471). Both checksum-verified Android artifacts: **1,762 passed, 1 skipped, 0 failures**; Lint **0 errors, 133 warnings, 30 informational findings**; package absence verified.
- The planner and weather editors now preserve revisions after unchanged confirmation. Both separate reopen regressions passed in source-only Android CI.

## Following candidate

- Fix a false ambiguity in geometric progress near a short route segment endpoint. [Report 007](reports/2026-12-19_DOT_ULTRA_NAV_ENDPOINT_007.md). Host regression added; Android CI pending.

## Not verified / next

- Physical Android / TalkBack / real GPS and SAF, offline map view and cold restart, local model execution and resource use, and signed update are not established by this checkpoint.
- Public restore remains disabled. No APK/AAB, release or change to `main`. New Arena archive `5cbef2d` has not been received.
