# DALVETER latest checkpoint

19 декабря 2026, 01:50 МСК. Working draft: [#437](https://github.com/turrope13/DALVETER/pull/437). Integration base: #422 at `b4a1bfcac90081cbec77f8469b892661a655542f`. No merge or release authorization.

## Last fully verified revision

- `263679b10931de1da6bcd66fd195eeebbe996e8e`, [Android source-only run 50401350799](https://github.com/turrope13/DALVETER/actions/runs/50401350799). Kotlin app and unit test compilation, both JVM partitions and Lint passed. SHA-256 verified XML artifacts: **1,760 passed, 1 skipped, 0 failures**; Lint **0 errors, 133 warnings, 30 informational findings**. Both package-absence receipts verified.
- A non-null empty Mapsforge tile no longer certifies that the diagnostic tile contains data. See [report 003](reports/2026-12-19_DOT_ULTRA_MAP_TILE_DIAGNOSTIC_003.md). Data-presence diagnostics are not evidence of pixels, scale, provider persistence or a cold Android start.
- [Reports 001](reports/2026-12-19_DOT_ULTRA_INTEGRATION_001.md) and [002](reports/2026-12-19_DOT_ULTRA_INTEGRATION_002.md) document previous exact revisions.

## Following candidate

- Product delta `bdcdfff5cb1570290b2a614351506b985521ac30`: reject same-looking Unicode expansions before recognizing a full offline Plus Code, while preserving ASCII case and space handling. RED on the old entry point; corrected host check 30,178 assertions, plus 302 integer reference encodings and 420 decode cases. Thirteen degree-boundary reference differences remain baseline-identical. See [report 004](reports/2026-12-19_DOT_ULTRA_PLUS_CODE_ASCII_004.md).
- Android compilation, JVM regression and Lint for the following candidate await their own exact source-only run. Results from the prior commit do not certify it.

## Not verified / next

- Physical Android / TalkBack / real GPS and SAF, offline map view and cold restart, local model execution and resource use, and signed update are not established by this checkpoint.
- Public restore remains disabled. No APK/AAB, release or change to `main`. New Arena archive `5cbef2d` has not been received.
