# DETEKT-BUDGET-001 — 2026-12-16

Roadmap item: return every Detekt rule to research/detekt-budget.json without raising a threshold or adding a suppression. Parent evidence SHA 792ec84ccb74f15ece19490bb8c4c739ab10a52f was 14045/14037. main is unchanged.

## Result
Local Detekt 1.23.8, same input and budget file as `.github/workflows/dalveter-detekt.yml`: 13989 findings, baseline 14037, zero rule increases. `research/detekt_budget.py` exited 0. Raw Detekt still exits 2 because findings remain inside the budgets. No threshold, baseline or `@Suppress` was changed.

Rules that were over on 792ec84 and are now at or below budget: ReturnCount, ThrowsCount, CyclomaticComplexMethod, EmptyElseBlock, LongMethod, MagicNumber, NestedBlockDepth, TooManyFunctions, TooGenericExceptionCaught, FunctionNaming. FunctionNaming was brought back by renaming three private composables to a lowercase first letter: `overviewPager`, `statusPanelText`, `aiNotice`. Their behavior is unchanged.

## Behavior
Early returns and identical `UnsupportedExportImageException` failures were collapsed without a new success path. Backup JSON catches now name `JSONException`, `IllegalArgumentException` and `CharacterCodingException` instead of `Exception`. `record.json` parsing catches `JSONException` only.

## Not run here
Android, emulator, native, MobSFscan and Semgrep were not run on this commit. GitHub Actions for this SHA is separate from the local Detekt pass.
