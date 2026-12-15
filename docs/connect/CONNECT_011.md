# CONNECT 011 — cycles 051–055 (Garmin diagnostics)

Base: verified UNIFIED_013 + CONNECT_010. This is a lab-only diagnostic enhancement, not live tracking.

| Cycle | Deliverable | Validation |
|---|---|---|
| 051 | Categorized rejection reasons and bounded counters | Kotlin/JVM |
| 052 | Timing and lifecycle report, safe text export | Kotlin/JVM |
| 053 | Reference model for ANT page pairing; watch rejects removed slots earlier | JVM model only; watch build pending |
| 054 | SDK adapter reports five outcomes instead of nullable observation only | Source only; SDK build pending |
| 055 | Repeatable hardware acceptance matrix | Procedure, not executed |

## Diagnostic API
`GarminProbe.report()` gives a snapshot for the current challenge. `safeText()` includes only status, bounded counters (0–1000 per category), relative duration and loss/battery flags. No coordinates, raw ANT pages, device identifiers, nonce, timestamps or token. It is not automatically stored or sent. Clear counters on each new challenge. No GPS fix time or stable collar identity is established. Use `GarminSdkProbeAdapter.startDetailed` in a visible experimental harness; old `start` remains available. Distinguish cancellation, send failure, SDK failure, timeout and received observation. The SDK adapter is outside app source sets and is uncompiled.

`GarminPagePair` is a JVM reference model, not an actual radio receiver. A second page must follow a valid first page for the same slot within 1000 ms, without intervening invalid or unrelated data. The watch has a similar heuristic, not validated by JVM tests. It cannot prove two pages belong to the same GPS fix, prevent RF spoofing or ensure slot identity. Never promote these observations into LIVE telemetry, geofence alarms or recording.

## Hardware acceptance matrix (all NOT RUN)
Use your own compatible paired devices, verify exact model/region/firmware and broadcast mode using manufacturer instructions. Do not rely on the prototype for locating animals. Start with stationary equipment in a safe area.

| ID | Scenario | Expected |
|---|---|---|
| G01 | Build watch PRG for fenix5xplus, build isolated Android harness against official SDK | Successful builds, no release dependency |
| G02 | Selected watch armed, valid transmitter | One received result or explicit failure; no live marker |
| G03 | Wrong transmitter, broadcast disabled | Timeout or SDK failure; no fabricated fix |
| G04 | Watch disconnected, phone app unavailable | Explicit failure/timeout; listeners released |
| G05 | Cancel while waiting, exit watch app | No callback changes an already completed session |
| G06 | Two dogs on handheld; swap/remove/re-add slot | No stable identity inferred from slot; compare manually |
| G07 | Loss of collar GPS or radio | Flags agree with navigator; no fresh GPS assertion |
| G08 | Watch receives old/repeated broadcast | No actual fix age inferred from phone reception |
| G09 | Repeat ten sessions; inspect redacted report | No IDs, nonces, locations or timestamps; no duplicate completion |
| G10 | Phone without internet, paired watch | Record actual outcome; offline transport is not guaranteed |

Before reporting any supported model, record firmware and SDK versions, test results and known limitations with consent. Do not share coordinates or hardware serials. Keep screenshots and detailed raw captures private. The 20 s watch arm, 30 s phone challenge, 1 s pairing window and counter cap are engineering defaults, not manufacturer guarantees.

No Android or Connect IQ compiler/hardware tests are claimed. No new external service or hardware cost incurred.
