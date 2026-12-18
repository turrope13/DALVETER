# Android 35 / №068 — direct-entry run completion

Workflow: [50241968183](https://github.com/turrope13/DALVETER/actions/runs/50241968183)  
Head: `8fd6e9f87fb8a192c0b900a8640c3ee6bc047691`.

## Observed result

The run reached Android 35 boot, diagnostic compilation, installation and the guarded navigation step. The navigation step exited with code 1 and message:

`Incomplete direct-entry coverage; see exact stage receipt`

Cleanup completed successfully:

- temporary APK/build directory removed;
- package uninstalled;
- disposable AVD removed;
- allowlisted artifact uploaded.

Artifact: [DALVETER-068-direct-entry-evidence](https://github.com/turrope13/DALVETER/actions/runs/50241968183/artifacts/17202408207), digest `afa91a066198ce6f18bbb29e2b32c386af68b12a2a643d97c68c7165de8ba764`, expires 2026-12-21.

## Verdict

This is **not a product failure verdict** and not a PASS for navigation. The harness deliberately fails closed when the required route coverage is incomplete. Until `direct-entry.json` is inspected and the blocked stage is diagnosed, #420 remains incomplete.

The run did not publish APK/AAB or modify product source. No retry is authorized by this report; first diagnose the exact receipt and selector/focus condition.
