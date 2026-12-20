# Built-in DALVETER work, 2026-12-20

Owner amended policy at 18:18 MSK. B1 no longer gates built-in agents solely for uncertain accounting; no external Work/Codex tasks or paid resources. Two GPT-6.3 Astra Persistent admissions returned model-unsupported errors and did not execute. Six concurrent built-in GPT-6.2 Astra Ultra requests were observed running. Do not equate requests to independently attested implementation.

Scope for source findings: app `ed784c6ff2164fb2b71a389e2204cfd53e230801` unless stated. All entries below are source reviews or test designs, not fixed defects or passing Android suites. No new builds or main writes.

| ID | Lane | Observed | Evidence | Next |
|---|---|---|---|---|
| A2 | Architecture | Weather GPS request is composition-scoped and saves a fix when it returns, without an explicit Activity foreground gate. | WeatherScreen.kt:155, 305–334; compare TrackRecordingPanel.kt:110–118, 191–202. | Proposed STOP-then-fix synthetic regression; not reproduced. |
| D4 | Design | Home Weather card has a visible label and chevron independent of the low-contrast outline. | Screens.kt:669–670,2458–2482; HomeMeasuredGeometryTest.kt:144–149. | Static source only. No rendered WCAG pass. |
| M4 | Maps | The search IconButton is inside Row → Surface → first LazyColumn item. Catalog/layers are siblings; map viewport is a separate list item. | PlacesScreen.kt:601–647 and V9 target receipt. | One Row observer can distinguish subtree routing vs child selection if needed; still not Android proof. |
| I5 | Intelligence | Existing cancellation fixture creates a retry but does not execute it; worker ownership guards late events. | ChatController.kt:21–87; scripts/integrated/ai/tests/ChatTest.kt:47–56. | Proposed synthetic stale delta/terminal during replacement request; not yet run. |
| F1 | Features | Identified nine existing synthetic cases for stale status, expiry and rollback. Historical 16/16 is a different SHA/scope. | WeatherForecastClockRollbackUiTest.kt:28–53; WeatherForecastClockTest.kt:7–15. | Draft additional one-millisecond rollback then exact receipt-time regression; no live weather requests. |
| Q5 | Quality | Legacy smoke targets wrong debug app identifier and exports raw evidence. Actual debug package is ru.dikora.app.acceptancepilot, component class is ru.dikora.app.MainActivity. | app/build.gradle.kts and .github/workflows/dalveter-emulator-smoke.yml / scripts/ci/emulator_smoke.py. | Do not run unchanged. Next verified free API35 emulator with unique physical tap + actual field; no APK/raw evidence upload. |

### Completed second assignments
- **A4 / Architecture:** Found a reproducible repository-level scenario: seed active outing with future start, complete and reopen Room. Source writes raw wall time below start, and duration summary excludes negative intervals. Exact Android/JVM test still pending.
- **D5 / Design:** At 320×480 dp, static geometry in the non-starter map yields 40×20 dp compass/GPS overlap. Screen/tap behavior not run. Five nav tabs at 320 dp and 200% font use 64×48 dp layout.
- **I4 / Intelligence:** Static coverage for Cyrillic variants verified. Proposed offline full-screen transition from real hit through invalid query (error, not zero matches) to a valid empty result. Not run.

### Rolling handoffs issued (snapshot during cycle, not a 24/7 assertion)
- A6 / architect62: Antimeridian ownership and existing route/map tests
- D6 / designer62: Provenance and purpose of existing graphics
- M5 / maps: Offline import versus rendered pixels and credits
- I5-R1 / intelligence: Draft isolated late-event cancellation test
- F5 / product: Draft clock rollback at exact forecast receipt time
- Q4 / quality: Cross-check exact V9 JUnit selectors and fail-closed policy

Independent follow-up priorities: emulator gate on unchanged Android app, compact map targets, validate draft regressions before production changes. No runtime proof inferred from read-only audits.
