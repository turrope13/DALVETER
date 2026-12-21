# ТЗ‑07 — exact legacy open-slot pause RED

Source 2527edbefcb9efe9d8eb74cdb1f1c23aebddcba1 (test-only child of c71a3b3), tree ecde5ffe48c158f65a6e4f718b2adbee3ad3a6a4, test blob 0606cc09c791df6ffad94c44da966bcb44132b7d. Clean isolated checkout, local JDK 17/Gradle 8.9/SDK35; validated offline Robolectric input, packaging prohibited.

`:app:testDebugUnitTest` filtered to `ru.dikora.app.data.journal.JournalLegacyOpenSlotRuntimeTest.singleLegacyActiveOutingCanPauseAndResumeAfterGuardInstall`, --offline --rerun --max-workers=1. Actual duration 5m21s, Gradle exit 1, **one fresh FAIL, 0 PASS / SKIP / ERROR**. Fresh XML SHA-256 `ce57d904492cc806f633520b4b8442236e9014a70f7aefd539a8daf3dd2f55ce`.

The exact production repository refused a Pause transition for a synthetic legacy ACTIVE row with NULL slot, after an ordinary OPEN control passed, all six Room triggers were restored, and the original row and journal event were verified unchanged. Test error is precisely `LegacyPauseRejected` with `DALVETER_JOURNAL_LEGACY_ACTIVE_PAUSE_REJECTED_V1`. Its first fixture frame is the generated coroutine `invokeSuspend` at line 77; outer JUnit method at line 24. Initial strict local runner did not classify the generated frame. Source, marker, call-site, exact raw XML SHA and matched Gradle terminal task were independently verified from the same run; it was not rerun or weakened.

This is a Robolectric native SQLite case, not a physical Android or real user-data incident. No user database or shared file changed. Targeted isolated repair and separate duplicate-legacy preservation gate pending. No APK, no release, no main change.
