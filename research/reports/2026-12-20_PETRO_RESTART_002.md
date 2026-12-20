# DALVETER / restart checkpoint, 21:35 MSK, 2026-12-20

Owner restarted the six built-in lanes and set an actual hourly Dot schedule (Europe/Moscow, first time 22:00, no end date). It is active and attached to DALVETER Activity; the older non-Dot task is paused. First automatic execution not yet observed. No external Work/Codex tasks or paid resources. Prior session ended; the one-time CI monitor in the earlier cycle did not restore the agent team. Resume from this file and the work queue, reconcile live state to avoid duplicate work, and do not claim continuous agents between sessions.

| Lane | Current evidence and next gate |
|---|---|
| A4 journal chronology | [Isolated source and tests](https://github.com/turrope13/DALVETER/commit/1ac6d257a6c03715e6768f7ff4d45936dd48c600), tree `e0966052dfcad7af9179224e1ea9a294ee70afef`: rejects completion before start before writing the cross-store link; preserves equal-time acceptance and monotonic revision. [Actual guarded CI](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50664297993), controller `05c424e2270314bd9ed4dad7e2ad7c71633b3d07`, three exact Offline Android JVM tests including the existing version progression case; in progress at save time. Production not merged. |
| M6 actual search tap | [Probe + host tests](https://github.com/turrope13/DALVETER/commit/4a6c861eb5eab4c6d4ee8183f31f80f23d399717) contains no production change and verifies exactly one raw touchscreen tap, pinned API 35/package, stable before/after hierarchy and no retained dumps. Actual local Python selector run: 8/8. Emulator not run; use exact clean app and no public raw captures. Do not retry V9 or weaken Default Robolectric assertions. |
| Compact UI | Candidate in progress. Actual proof requires readable loading/error banners and nonoverlapping active GPS/compass at 320 dp/200%, both layout directions; do not infer render success from viewport restore. |
| AI | Android product semantics still separate from host retry behavior; synthetics for stale encyclopedia write in progress. No JNI or real model proof. |
| Features | Strict GEAR archive decoding and synthetic no-write guard in progress; public user restore remains disabled. |
| QA | Isolated disposable standard public API35 runner prereqs/probe integration in progress, not launched. No legacy raw artifact upload. Only one heavy diagnostic at a time. |

No APK, main change, release, or paid runner. Latest completed weather evidence remains [3/3 Android JVM](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50644637059), not physical clock polling.

### Preserved isolated candidates

| Work | Saved commit | Verified versus unverified |
|---|---|---|
| Compact map controls | [Candidate](https://github.com/turrope13/DALVETER/commit/51bc1524cbf38b23201f6d6fca6762b92dfcb134) | Applicability and whitespace checks passed. Four 320dp / 200% / LTR+RTL tests prepared, NOT_RUN. Distinct from starter-map search. |
| GEAR archive membership | [Candidate](https://github.com/turrope13/DALVETER/commit/5baf91b6408630f8fbff8dae7cd30ee30ca026e4) | Scoped extracted production GEAR-path JVM proof with in-memory Android storage doubles: baseline malformed shape reproduced; after fix 36 malformed variants rejected before writes, 2 valid controls passed. Independent source review passed for this scope. Actual ZIP, full restore, Robolectric or device NOT_RUN. Public restore stays disabled. |
| Android 35 runner | [Inert controller draft](https://github.com/turrope13/DALVETER/blob/ae411b7fd5faa8a1258e53c9b548cc3091344421/research/recovery/map-api35/p0-map-api35-ed784c6.yml.draft) | Local YAML/actionlint/shell checks and 8 synthetic guest navigation selectors. No workflow activation, no APK built, no emulator; local host has no KVM. Requires independent review before promotion. |
| Odd-pixel map viewport | [Test](https://github.com/turrope13/DALVETER/commit/db58519059cde9879ba48c085a1bd2e3501713d0) | Exact-layout Kotlin/JUnit host class improves 14→15 PASS. No Android geometry or rendering claim. |
| AI stale encyclopedia history | [Test](https://github.com/turrope13/DALVETER/commit/14ffef5a97d961f0c1ad71a4dfba497d4200b9f6) | Static parse/applicability verified, Robolectric NOT_RUN. No Android retry semantics modified. |
| Weather GPS request | [Candidate](https://github.com/turrope13/DALVETER/commit/bc2d5d07644d777624c1d604e1ec353ccb12193a) | Foreground loss cancellation code and one synthetic Activity lifecycle test, not yet executed. |
