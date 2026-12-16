# ANDROID-VALIDATION-004

[Report](reports/2026-12-16_ANDROID_VALIDATION_004.md). Third APK PASS; 4/4 SDK downloads PASS; tests blocked by Gradle runtime dependency HTTP 429. CI mirror, persistent dependency caches, diagnostic artifact upload configured. New run pending. Original UI test unresolved; native AI/device NOT_RUN.

## Current diagnosis
- [ANDROID_THEME_TRIAGE_001](reports/2026-12-16_ANDROID_THEME_TRIAGE_001.md): potential asynchronous theme assertion race; unconfirmed. Current Android CI [49723545212](https://github.com/turrope13/DALVETER/actions/runs/49723545212) in progress on 16a7056e7c23c9266417afc26a20d2c79fc4875e.

## Prior verified evidence and outstanding gates
- All 13 archived parallel packages adapted in working branch, not yet release-accepted or merged.
- Host CI 49633156812: 8/8 jobs and 44/44 named groups passed on b15bfdb24bd098f10ddf782892336244f8b73c53. Later global storage source host run 49715194004 succeeded; individual groups not recounted.
- Semgrep passed on historical source. Historical Detekt 14073/14037, 11 rule budgets exceeded; MobSFscan android_task_hijacking2 unresolved. Current source static/security acceptance not established.
- Android run 49719475173: assembly passed, 1243 passed / 1 failed / 1 skipped of 1245. Run 49721220902: APK verified, 702 test failures amid Maven 429. Run 49722550566: APK verified, SDK 4/4 verified, tests blocked before execution by runtime dependency 429. Current run introduces fixed Maven mirror and persistent caches, plus diagnostic APK/test report upload.
- Native AI build, real emulator/phone validation, release signing and RuStore acceptance NOT_RUN. Debug builds authorized 2026-12-16; no publication or paid resources. PR5 remains working integration branch.

## ANDROID-THEME-SYNC-002
- [Report](reports/2026-12-16_ANDROID_THEME_SYNC_002.md). Run 49723545212: 1238 PASS, 6 FAIL, 1 skipped of 1245. Maven mirror/cache verified; APK and XML uploaded. Theme test now waits for confirmed UI state and asserts persisted setting. Conditional isolated Compose tests added; no full-suite bypass. New CI pending.
