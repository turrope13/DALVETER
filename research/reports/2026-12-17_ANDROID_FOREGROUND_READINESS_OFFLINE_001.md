# Android 35 launcher readiness before any future Mapsforge fixture transfer

This is a detached, offline test-harness proposal, not another device or download attempt. App, emulator YAML, #175 branch, main and release stay unchanged.

## Compare exact workflow blocks

| Prior proof | App-path order after emulator boot and APK install | Result |
|---|---|---|
| [#125 GPX preview](https://github.com/turrope13/DALVETER/actions/runs/49936956134) | Validate tiny checked-in fixture → Android offline flags → push/scan/hash locally → explicit DALVETER activity launch → guest action (120 s) → Home (generic 60 s) | PASS |
| [#131 GPX save/restart](https://github.com/turrope13/DALVETER/actions/runs/49938827933) | Same small local fixture → previous order and guest/Home limits → save/restart | PASS |
| [#141 Planner export](https://github.com/turrope13/DALVETER/actions/runs/49941011205) | Establish Android offline flags → local checks → ordinary activity launch → guest (120 s) → Home (generic 60 s); source data created in app, no host map transfer | PASS |
| [#175 Mapsforge](https://github.com/turrope13/DALVETER/actions/runs/49954867148) | Host HTTPS fixture was downloaded and pinned before proving Android offline guest; then Android offline flags → Downloads push/scan/hash → activity launch → guest (120 s) before Home | BLOCKED by observed Android-owned Pixel Launcher ANR; no guest, SAF or MapView proof |

The `Boot clean Android 35 emulator` workflow block is byte-identical across these four exact draft heads. The step has an 8-minute outer limit and a 360-second deadline for `sys.boot_completed=1`; every poll is independently time-bounded to 10 seconds and retries 5 seconds apart. After a final check, ordering is unlock key event → 1080×2400/440 experimental display setup → three zero animation settings → emulator/API 35 assertions → confirm package absent → install debug app → record commit/API/APK fingerprint. This does **not** prove stable Launcher or interactive DALVETER. Each product smoke has a 12-minute outer limit; product `launch()` uses regular `am start -W`. Generic guest UI checks waiting only for package labels could miss a system modal and consume the full 120-second window. #175 last [independent artifact](https://github.com/turrope13/DALVETER/actions/runs/49954867148/artifacts/17072315465) had system-owned English `Pixel Launcher isn't responding` with `Close app` and `Wait`. The modal establishes the observed blocker, not its root cause and not that the 29 MB transfer caused it. Do not extend the waiting time or change an emulator setting based on that assumption.

## Passive proposal, demonstrated on synthetic XML

The separate `research/tests/android-foreground/foreground_readiness.py` frame classifier has no emulator, shell, loader, network, file-write or modal-action code. An exact observed Android-owned modal returns `BLOCKED_SYSTEM_LAUNCHER_ANR` without interacting. An unknown, malformed, foreign, or ambiguous foreground is not accepted as DALVETER; mounted app content behind a known Android modal is not accepted. Require two consecutive app-owned, distinct-time frames with exact guest-choice semantics, and then independently require two Home frames after normal guest entry. Deadline still yields explicit generic `BLOCKED_FOREGROUND_TIMEOUT` instead of claiming app crash or product regression. Labels deliberately recognize the pinned known English launcher modal only; unsupported system text remains blocked/unknown by the normal deadline.

**PASS**: 13 local Python stdlib synthetic-fixture tests; run without networking, emulator access, or file writes (equivalent to `python3 -B -m unittest discover -s research/tests/android-foreground -v` for a checkout). **NOT_RUN**: actual emulator, launcher or device validation, workflow integration, outbound fixture requests or product changes.

## Proposed single new runner only if separately authorized

1. Keep the same bounded stock emulator boot, exact source guard and denied-location checks. Set and verify Android has no active default network. Launch normally.
2. Observe accepted guest-choice frames, tap only genuine DALVETER guest button, revalidate offline and prove fresh DALVETER Home frames. On any true system ANR or generic deadline preserve allowed UI diagnostics, report BLOCKED before fixture transfer, and stop. Never close, override, or touch a system modal.
3. Only in that confirmed state: issue the single capped public host HTTPS fixture request and verify the existing exact byte count/SHA, then install into disposable Downloads, check Android still has no network, and continue the existing real SAF/map test. If the checksum differs, stop without retry/mirror, and never upload map or APK.
