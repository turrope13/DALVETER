# DALVETER: personal GPX export handoff

17.12.2026. Branch `development/dot-personal-gpx-write-receipt-20261217` from exact verified candidate #234 `7ae682455374eea96d821dfdee1c0e069393ba19`; checked app/test commit `6f673ee42ee28d8ed14778441a4bfdd63f36930f`.

## Behavior

Previously, after the selected SAF output stream accepted bytes and closed, TrackRecordingPanel displayed «Файл GPX сохранён». This UI implied a confirmed destination even though the existing writer validates the reviewed source revision but cannot prove what is stored on the far side of the provider. The updated message distinguishes the handoff from actual destination verification. Changes are wording only; cancellation and I/O error reporting, GPX bytes and historical source files, document permissions, route/session state and all persistence choices are unchanged. No extra destination read, deletion, automatic retry or output guarantee. A bounded provider readback would be separate work requiring cancellation/lifecycle proof. [Android ContentResolver stream contract](https://developer.android.com/reference/android/content/ContentResolver#openOutputStream(android.net.Uri,%20java.lang.String)).

## Proof

- [RED #50064309715/job 154342948138](https://github.com/turrope13/DALVETER/actions/runs/50064309715/job/154342948138), exact `1acbff6709e5c4f10e74d79393e5b2acc1a93512`: real TrackRecordingPanel composition reads a private synthetic track and opens the test document registry. The Robolectric output stream accepts bytes without retaining them, source revision remains equal, but UI reaches old success wording and fails the expected handoff assertion. Synthetic close IOException control PASS.
- [GREEN #50065991980/job 154348747148](https://github.com/turrope13/DALVETER/actions/runs/50065991980/job/154348747148): Android source compile, 2/2 targeted Compose/Robolectric API 34. Accept-and-discard stream gets only handoff wording; close failure keeps existing failure behavior. Source revision unchanged in both. No real filesystem provider, device, GPS, network or real coordinates. This tests the message, not durable output or physical-device provider execution.
- Scoped push workflow only: canonical candidate excludes this branch and PR gate is main-only. No full suite, package-task output, device, APK/AAB, uploaded artifacts, main changes or spend. Omit proof workflow on transfer. Rollback is simple one-line revert.
