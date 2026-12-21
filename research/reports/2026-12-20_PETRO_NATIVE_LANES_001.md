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

### Additional reviewed handoffs and saved code
- **Architecture:** Journal wall-clock rollback can persist a negative duration. Reviewed potential validation before the independent queued place-link repair. Startup timing plan separates first open/legacy import from first real Room read.
- **Design:** Six original WebPs checked by size/blob. Compact map layout forecasts compass/GPS overlap; proposed TopStart + 48dp candidate, not applied. Offline Mapsforge animation assessment and explicit Android acceptance scenarios, not runtime proof.
- **Maps:** Three bundled Chukotka map binaries independently match pins. Import success and attribution do not establish rendered pixels. Verified existing smoke mismatch and specified single physical API35 tap; proposed z8 polar/seam geometry test.
- **Intelligence:** Drafted deterministic stale emitter test; passed in host run. Offline catalogue transitions, consent-history gap and historic Qwen evidence were reviewed. Neither a native model nor Android ran.
- **Features:** Weather exact boundary test drafted. Observed potential fail-open parsing of malformed gear membership on an internal restore path; public restore remains off. Proposed disposable preservation regression.
- **Quality:** Exact V9 manifest verified; proposed strict header/stale cases and retriable transport policy. Independently reviewed both regression drafts: previous assertions unchanged; Chat covers late closed-emitter events, not every deeper guard; weather checks semantic state at injected boundary.

### Candidate proof
[Two tests on isolated branch](https://github.com/turrope13/DALVETER/commit/bfb84df3167ecd9c4dd3714121621bf7dcd959f6); only test Kotlin sources changed from ed784c6. Weather assertion formatting amended after independent review. Host check ran at `7489aa06a8d7b825925ca9cf0f9dede6851e0427`: verified exact source Git blobs before execution, checked Kotlin 2.0.21 release ZIP against the publisher SHA-256, ran `bash scripts/local/check-integrated-engines.sh` (exit 0) in a temp workspace. AI host suite 445 PASS, including the new cancelled-stream test; intelligence host suite 925 PASS; total 1370 PASS. The final candidate `bfb84df3167ecd9c4dd3714121621bf7dcd959f6` changes only indentation in the separate weather test; host test inputs are unchanged. Weather Robolectric, device acceptance and real Qwen inference are **NOT RUN**. No release or main update.

### Second round development receipts
| Lane | Exact saved commit | Verified execution | Scope limit |
|---|---|---|---|
| M7 | [Polar viewport at the antimeridian](https://github.com/turrope13/DALVETER/commit/29149d778b9c2687b7e8f740c32a105a3c5257ea) | Kotlin/JVM 17 with Kotlin 2.0.21, JUnit 4.13.2: **14 PASS**, exit 0. Exact ordered tile coordinates and offsets at x seam, both physical latitude limits and both longitude aliases. | Pure viewport geometry, not Android rendering/network or search tap. |
| I5-R2 | [Persisted retry in host storage](https://github.com/turrope13/DALVETER/commit/29df7050b45a8e09546c310cfe902183a731113d) | AI host suite **446 PASS**, including late-event test and retry replacement across a fresh ChatStorage instance. | Host retry replaces test history; Android `Повторить` currently sends selected text as a new prompt and appends. No Android behavior changed. |
| F5-R2 | [Weather cache at exact receipt time](https://github.com/turrope13/DALVETER/commit/f4310c7a7a9f292fd4679e9955d4c1eee3aaf284) | `check-weather-repository-host.sh`, **29 PASS**, exit 0. Rollback hides future-received cache; equality readmits it without another provider call or writes. | Fake clock/offline provider, no MET request. Compose/Robolectric and system-clock polling remain NOT RUN. |

Test branch only, parent application source unchanged; original Robolectric map controls and V9 results unchanged. No release, CI, or main update for these additions. Compact compass move stays a draft pending ready/error/RTL overlay acceptance; saved viewport / Content entry alone are not pixel evidence.

### Scoped weather Android JVM run
[Run 50644637059](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50644637059) on a standard public GitHub runner, controller `4296b66aa273daf1184965c0f389faf23770bb53`, app `bfb84df3167ecd9c4dd3714121621bf7dcd959f6`, tree `9dc2072320b8c7f6fec9d15fdeb4b6c137be099c`. One class, `WeatherForecastClockRollbackUiTest` (three real cases when executed). No package or raw artifacts; tests run after official dependency warm-up in an offline namespace. Read-only independent review verified prior guarded controller/minimum XML receipt; final checked parser adds ctime and stage/exit matching. Local validation: Bash 9/9, 6 embedded Python sections, exact-case receipt fixtures 10/10, Actionlint 1.7.11 PASS. The final result is recorded below. This does not test actual Android wall-clock polling or an emulator.

### Weather JVM result, verified at 18:47 MSK
[Exact job](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50644637059/job/156272342327) completed success at 15:42:13 UTC. Fresh exact Android JVM receipt: **3 PASS, 0 FAIL, 0 ERROR, 0 SKIP**, Gradle 0, actual test stage success after offline warm-up, no APK/AAB. Test report SHA-256 `dcc40b0cb03ae7b824d726767ca993e0367e1f47124492072051a282e04f9a07`. Exact source/tree verified and tracked source clean before, pre-offline, and after. Both pinned required SDKs verified. Case results:

- `rollingClockBackHidesAlreadyReadForecastUntilTimeIsCorrected` — PASS.
- `mountedForecastReturnsAtExactReceiptTime` — PASS.
- `elapsedValidityDoesNotHideConfirmedHistoricalValues` — PASS.

This confirms the mounted forecast hides at injected 1999 ms and resumes precisely at receipt 2000 ms; historical stale values remain available after expiration. It does not show real system-clock polling, an emulator/phone result, or full regression/release readiness. No new run or model task used in this follow-up.
