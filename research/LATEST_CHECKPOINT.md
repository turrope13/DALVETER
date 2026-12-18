# DALVETER latest checkpoint

19 декабря 2026, 02:20 МСК. Working draft: [#437](https://github.com/turrope13/DALVETER/pull/437). Integration base: #422 at `b4a1bfcac90081cbec77f8469b892661a655542f`. No merge or release authorization.

## Last fully verified revision

- `ee0892ed182b2ff774dabb12b0479c330156deb5`, [Android source-only run 50405227607](https://github.com/turrope13/DALVETER/actions/runs/50405227607). Both checksum-verified Android artifacts: **1,760 passed, 1 skipped, 0 failures**; Lint **0 errors, 133 warnings, 30 informational findings**; package absence verified.
- Empty Mapsforge tiles no longer count as diagnostic data, and offline Plus Codes reject Unicode expansions before recognizing the code. See [report 003](reports/2026-12-19_DOT_ULTRA_MAP_TILE_DIAGNOSTIC_003.md) and [report 004](reports/2026-12-19_DOT_ULTRA_PLUS_CODE_ASCII_004.md).

## Following candidate

- Saving an unchanged local weather observation preserves its revision. [Report 005](reports/2026-12-19_DOT_ULTRA_WEATHER_NOOP_005.md): host RED→GREEN, 28 repository and 62 cache scenarios. Android CI pending; no claim about skipped disk writes or actual weather provider behavior.

## Not verified / next

- Physical Android / TalkBack / real GPS and SAF, offline map view and cold restart, local model execution and resource use, and signed update are not established by this checkpoint.
- Public restore remains disabled. No APK/AAB, release or change to `main`. New Arena archive `5cbef2d` has not been received.
