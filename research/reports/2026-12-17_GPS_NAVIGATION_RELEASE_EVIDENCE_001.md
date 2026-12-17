# DALVETER: GPS/navigation release checks, source only

17.12.2026. Exact candidate #234 application/workflow `7ae682455374eea96d821dfdee1c0e069393ba19`, documentation parent `b411c51083029d0434e102eed03a5d313a02386d`. This evidence branch does not change product or workflow; no additional CI, no package, no emulator or real coordinates.

## Exact current evidence

- [#234 Android source job](https://github.com/turrope13/DALVETER/actions/runs/50023378232/job/154202270859): 1,461 JVM PASS, 1 SKIP, zero failures; package task guard and package absence passed. [ZIP metadata](https://github.com/turrope13/DALVETER/actions/runs/50023378232/artifacts/17102371346), SHA-256 97946d3978a03f9e28fc3524d938e444995c913a37c3ae43acb70e13c5df624e. Individual XML inspection unavailable from this session; these are aggregate, not claimed extracted class results.
- [#234 host](https://github.com/turrope13/DALVETER/actions/runs/50023378232/job/154202270441): navigation 51/51, map/field 43/43. Executed cases include GPX Cyrillic round-trip, bounded I/O and stalled provider refusal, explicit repeated GPX stop, date-line and pole preview, cancellation during projection; location freshness, precision, invalid/future monotonic timestamps and callback deadline at and after timeout. Separate CONNECT tests covering restart, GPX checkpoint/cancellation/reopen and separation of recordings passed, but are **not** personal-track recording proof.

## Personal track evidence and continuation scope

[Earlier exact scoped proof](https://github.com/turrope13/DALVETER/actions/runs/49990552232/job/154092891639): 12/12 (three real temporary-file + nine Compose/Robolectric), no APK. #219 exact app `1e9572f7238fe25d0d3b2df875b6dafc0cb3c48e` and current #234 have identical blobs for PersonalTrackSession.kt, TrackRecordingPanel.kt, PersonalTrackFirstCheckpointTest.kt and TrackRecordingPanelTest.kt. This does not assert an independently parsed per-class result on #234.

- First checkpoint: rejected first point produces no file, valid retry persists exactly one and reopens; existing filename cannot be overwritten, legacy empty recordings remain readable; next point appends without duplicating initial fix.
- TrackRecordingPanelTest: `oneFixSurvivesStopAndOffersExport` checks a paused one-point file, GPX content and visible **«Продолжить в новой копии»** action. It does not click the continuation action; `pauseCancelsPendingGpsAndResumeRequiresNewClick`, `permissionRevokedWhileFixPendingDoesNotCreateFile`, `cachedFirstFixDoesNotCreateFile` and `inaccurateFixDoesNotCreateAFile` cover simulated foreground and input gates.
- Current source: PersonalTrackSession.kt lines 95–111 rejects same ID and changed source revision, seeds a paused fresh copy without rewriting source; TrackRecordingPanel.kt lines 165–230 uses explicit action, RESUMED and fine-permission guards and delays checkpoint/copy until valid fresh data. This is source inspection, not an execution claim for end-to-end personal-track continuation or Android-managed background operation.

## Remaining release proof

Use an authorized real phone when package/device policy permits: start with fine location denied and then granted; verify no start without explicit tap; first hardware fix and manual stop; foreground loss/reentry and mid-recording permission revocation; latest saved checkpoint after Android process/permission lifecycle interruption; continued copy against a reviewed paused file leaves original unchanged and new ID distinct; Android provider GPX export opens the correct contents. Timing, battery/process behavior and accuracy in actual conditions are NOT_RUN. No source release blocker demonstrated; no behavior patch proposed.
