# DALVETER — DIARY-COMPARISON-001

Date: 2026-12-15. Branch development/safety-checklists-20261215. Parent bd5984539b4f2996b222a7e0d7bc5e8d346e379e. Source and initial report in this commit.

## Adaptation
Reviewed own-project archived dv_diary_3404d07490d5 candidate, not applied as-is. Comparison uses completed matching months in local device zone, winter year January/February, Long sums, no percentage at zero baseline. New calculator requires an explicit earliest observed month from complete local snapshot; unavailable pre-history is null, not zero. Existing JournalStatistics API untouched. Production JournalAnalyticsScreen reads unpaginated transaction snapshot, deduplicates before kind filtering, excludes current/future months from comparison, uses earliest month across kinds and displays year/season selectors, matching months, totals, difference and explicit scope. Empty history unknown; zero means zero saved rows only, not verified lack of activity. Does not assert historical data completeness inside observed span. No database or network write, no new dependency, original archive preserved.

## Checks
11 standalone JVM scenarios registered in existing host suite and local check-all. One JUnit integration test uses actual calculateJournalStatistics with exact and conflicting duplicates and Moscow year boundaries; Android/JUnit NOT_RUN. New host checks NOT_RUN at initial commit; previous 43/43 groups PASS only for source 1bf71e80136498dc32c119002e5a499900a6988a. New UI compilation/device NOT_RUN. No APK/AAB, paid service, DroidBridge or auto merge. 13/13 parallel packages now adapted in source across stacked branches, not release accepted. Next: verify current host run, static/security and Android acceptance.
