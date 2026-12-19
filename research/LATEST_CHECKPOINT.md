# DALVETER latest checkpoint

19 декабря 2026, 07:20 МСК. Working draft: [#437](https://github.com/turrope13/DALVETER/pull/437). Integration base: #422 at `b4a1bfcac90081cbec77f8469b892661a655542f`. No merge or release authorization.

## Last fully verified revision

- `9f99143232b53f85c402866ee1443baa3b697e6f`, [Android source-only run 50440000588](https://github.com/turrope13/DALVETER/actions/runs/50440000588). Both checksum-verified Android artifacts: **1,766 passed, 1 skipped, 0 failures**; Lint **0 errors, 133 warnings, 30 informational findings**; package absence verified.
- The planner and weather editors now preserve revisions after unchanged confirmation. Both separate reopen regressions passed in source-only Android CI.

- Both Android navigation endpoint regressions passed. [Report 007](reports/2026-12-19_DOT_ULTRA_NAV_ENDPOINT_007.md).

- GPX export cancellation host checks passed, before writing and after closing. [Report 008](reports/2026-12-19_DOT_ULTRA_GPX_CANCEL_008.md).

- GPX preview semantics match the prior parser in 600 host comparisons and passed Android source CI. [Report 009](reports/2026-12-19_DOT_ULTRA_GPX_PREVIEW_009.md).

- The Safety plan reopen regression passed. [Report 010](reports/2026-12-19_DOT_ULTRA_SAFETY_REVISION_010.md).

- Nearby saved-place search passed Android CI. [Report 011](reports/2026-12-19_DOT_ULTRA_NEARBY_SEARCH_011.md).

## Following candidate

- Export locators retain valid record identity for long record titles. [Report 012](reports/2026-12-19_DOT_ULTRA_EXPORT_LOCATOR_012.md). Android source CI pending.

## Not verified / next

- Physical Android / TalkBack / real GPS and SAF, offline map view and cold restart, local model execution and resource use, and signed update are not established by this checkpoint.
- Public restore remains disabled. No APK/AAB, release or change to `main`. New Arena archive `5cbef2d` has not been received.
