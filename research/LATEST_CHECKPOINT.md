# DALVETER latest checkpoint

19 декабря 2026, 02:50 МСК. Working draft: [#437](https://github.com/turrope13/DALVETER/pull/437). Integration base: #422 at `b4a1bfcac90081cbec77f8469b892661a655542f`. No merge or release authorization.

## Last fully verified revision

- `68831ffb70ba7ce9577fc7efdf18197162634784`, [Android source-only run 50409747768](https://github.com/turrope13/DALVETER/actions/runs/50409747768). Both checksum-verified Android artifacts: **1,761 passed, 1 skipped, 0 failures**; Lint **0 errors, 133 warnings, 30 informational findings**; package absence verified.
- The weather observation revision is unchanged on an unchanged save. The Robolectric SharedPreferences reopen case passed; see [report 005](reports/2026-12-19_DOT_ULTRA_WEATHER_NOOP_005.md).

## Following candidate

- The plan editor preserves the revision on an unchanged confirmation, without relaxing stale-draft rejection. [Report 006](reports/2026-12-19_DOT_ULTRA_PLANNER_NOOP_006.md). Android CI pending.

## Not verified / next

- Physical Android / TalkBack / real GPS and SAF, offline map view and cold restart, local model execution and resource use, and signed update are not established by this checkpoint.
- Public restore remains disabled. No APK/AAB, release or change to `main`. New Arena archive `5cbef2d` has not been received.
