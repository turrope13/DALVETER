# DALVETER — DIARY-COMPARISON-001

Date: 2026-12-15. Branch development/safety-checklists-20261215. Parent bd5984539b4f2996b222a7e0d7bc5e8d346e379e. Source and initial report in this commit.

## Adaptation
Reviewed own-project archived dv_diary_3404d07490d5 candidate, not applied as-is. Comparison uses completed matching months in local device zone, winter year January/February, Long sums, no percentage at zero baseline. New calculator requires an explicit earliest observed month from complete local snapshot; unavailable pre-history is null, not zero. Existing JournalStatistics API untouched. Production JournalAnalyticsScreen reads unpaginated transaction snapshot, deduplicates before kind filtering, excludes current/future months from comparison, uses earliest month across kinds and displays year/season selectors, matching months, totals, difference and explicit scope. Empty history unknown; zero means zero saved rows only, not verified lack of activity. Does not assert historical data completeness inside observed span. No database or network write, no new dependency, original archive preserved.

## Checks
11 standalone JVM scenarios registered in existing host suite and local check-all. One JUnit integration test uses actual calculateJournalStatistics with exact and conflicting duplicates and Moscow year boundaries; Android/JUnit NOT_RUN. New host checks NOT_RUN at initial commit; previous 43/43 groups PASS only for source 1bf71e80136498dc32c119002e5a499900a6988a. New UI compilation/device NOT_RUN. No APK/AAB, paid service, DroidBridge or auto merge. 13/13 parallel packages now adapted in source across stacked branches, not release accepted. Next: verify current host run, static/security and Android acceptance.

## Confirmed local execution
Exact Git blob SHA-1 verified with git hash-object: source ece38be86a3ea02440aae8c693a04abe4cd39be8; test 9932027ac708582bfbf52d1d8c692043a0a06079. Compiled with kotlinc -jvm-target 17 and ran host JAR: 11/11 named scenarios PASS, exit 0. No Android package generated. Direct clone failed DNS; exact file contents recreated and hashes verified before compilation. GitHub Actions source 3f2af687e2ea3893f67abf4f7bee075d4b087935, run https://github.com/turrope13/DALVETER/actions/runs/49631501117. Status at checkpoint: 8/8 successful jobs, 8/8 completed. No unsuccessful completed jobs observed. Full group evidence and Android JUnit/UI remain pending unless separately confirmed.

## Final CI evidence
Run 49631501117 on source 3f2af687e2ea3893f67abf4f7bee075d4b087935: all 8 jobs SUCCESS, all 44 named host groups PASS confirmed individually in logs (tracks 4, weather-storage 4, repository 9, maps 6, data 11, field 6, backup 3, connect 1). Includes journal-activity-comparison. No Android/JUnit/UI result inferred. Historical Detekt/MobSFscan failures remain open.
