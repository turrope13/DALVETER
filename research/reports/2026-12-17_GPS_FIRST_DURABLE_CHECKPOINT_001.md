# DALVETER — First durable foreground GPS checkpoint (Dec 17 UTC)

[Draft #218](https://github.com/turrope13/DALVETER/pull/218) is isolated over exact #209 app `69da5c64f14eb164ce4768ef2a3f885fe5a5d0aa`. Verified code/tests: `8b6ad40fcdc11986ec95df0b6415d12b60f2184a`. Main and #209 untouched.

## Reproduced fault

Old TrackRecordingPanel lines 217–223 assigned a fresh session and wrote an empty canonical `.dvt`, then checked for cancellation before calling `observeAndCheckpoint`. At that boundary an interrupted process could leave a valid zero-point session shown in ordinary saved inventory, without a viewable/exportable GPX. This is distinct from a partial temporary file: inventory ignores temporary files by design, and prior completed checkpoints use fsync + atomic replace + revision readback. There is also no automatic GPS recording restart. Actual Android process kill/power loss not reproduced; the real store was reopened deterministically at the exact boundary in the JVM harness.

## Change and compatibility

New no-source foreground GPS recording validates and observes the first point in memory before attempting the first durable write. If the point is rejected, it creates no record, and an eligible later fix can start normally. If a valid point was already accepted when cancellation occurs, a complete one-point track may persist, which is intended; no zero-point placeholder is created. The same store revision guard and atomic write verify the checkpoint before its count is shown. Existing legacy empty records remain readable, and `continueCopy`, ongoing checkpoints, data schema and background/permission behavior are unchanged. Existing records are never rewritten to repair this. To roll back after integration, revert the source donor without a data migration.

## Exact results

- [RED 49989746293/job154090239963](https://github.com/turrope13/DALVETER/actions/runs/49989746293/job/154090239963): test-only source `7fd2669bc7d54d292fd7f9261dca2463becde07a` over #209. The expected regression failed with an actual empty PersonalTrackEntry from a recreated scratch store, confirmed by JUnit XML. Separate workflow `ceb294381edb75b097cff0d7e0de9db0272bc068`.
- [GREEN 49990552232/job154092891639](https://github.com/turrope13/DALVETER/actions/runs/49990552232/job/154092891639): exact product code compiled. 12 PASS, 0 failures/errors/skips: 3 real temporary-store scenarios (rejected sample/valid retry and store reopen, legacy empty/ID collision protection, subsequent foreground append without duplicate) and 9 existing Robolectric Compose recording panel scenarios (including start → saved point → manual stop → GPX offered, stale/inaccurate first samples blocked, and pending GPS cancellation on pause). No real GPS, coordinates, Android device, emulator, APK/AAB, paid service, or publication. Task-graph packaging guard and no-output checks passed for both runs. Separate workflow `9dbe283eec6252b4bb6c01a4849cdae033c72743` is not in the donor diff.
