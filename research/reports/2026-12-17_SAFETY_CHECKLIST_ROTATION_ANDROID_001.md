# Android 35 Safety checklist rotation

- Product source: `59b487806d0c32ae33621f2a1f465e4b74a43875` (#158; donor #152). Exact source gate [49949819517](https://github.com/turrope13/DALVETER/actions/runs/49949819517) PASS.
- Test-only draft [#165](https://github.com/turrope13/DALVETER/pull/165), sole harness `b0db42c5aa4fe4fa1982a92c858da0c1176c8de9`. [Run 49951680379](https://github.com/turrope13/DALVETER/actions/runs/49951680379), job `153964857392`, attempt 1. **Overall FAIL**, partial Android UI evidence below; no second run started.
- [Independent evidence ZIP](https://github.com/turrope13/DALVETER/actions/runs/49951680379/artifacts/17070251623), SHA-256 `e4a6734837955e7fff4abd3425932fb04c07cd9903f94d6fabba7a22e4fc5c78`.

| Check | Result |
|---|---|
| Source guard, 10 selector tests, disposable no-native debug assembly, Android 35 x86_64 boot | PASS |
| Offline guest opens real Safety → Checklists → Before Departure, adds a single neutral synthetic item | PASS; exact item visible and verified from read-only snapshot. No plan or contact present. |
| Draft text visible before and after actual landscape rotation | PASS; both XML files show focused application editor with exact `DV-CHECKLIST-ORIGINAL-DRAFT`. PNGs change 1080×1920 → 1920×1080 and hierarchy rotation 0 → 1. |
| Before/after-rotation persisted original | PASS; same whole synthetic row and XML SHA assertion returned before reaching Cancel. Draft was not persisted and checklists contained no draft. |
| Cancel interaction and final read-back | FAIL at first post-tap UI wait, `Cancel closes edit not reached; last app labels: []; hierarchy errors: 0`. Last hierarchy belongs solely to full-screen landscape Gboard (`com.google.android.inputmethod.latin`), not a confirmed app dismissal. Final post-Cancel row and final safety/radio probes were NOT_RUN. |
| Permission change, alert/deadline/contact, forced storage error, release/signing, real device | NOT_RUN; outside scope. Preflight denied notification and no location/no alarm/no notification assertions passed; do not generalize to unexecuted final checks. |

Only synthetic evidence/diagnostics uploaded; no APK/AAB, keys, raw preferences, production changes or costs. Never click Save in the edit dialog. No assertion of an app crash or product Cancel regression. A future separately authorized retry should handle the real landscape IME deterministically (dismiss if active, then re-home only by reacquiring the same app edit dialog with exact draft) before tapping Cancel; keep every storage, offline and safety assertion strict.

## Sole authorized harness retry

- Harness `35dddf3cd46234a3eaa43852d7a8140cecbcc8e7`, same exact `59b487806d0c32ae33621f2a1f465e4b74a43875` source. [Run 49953145786, job 153969740671](https://github.com/turrope13/DALVETER/actions/runs/49953145786/job/153969740671): overall **FAIL**. Source guard, 10 selectors, disposable assembly and Android 35 boot passed again.
- [Independent evidence ZIP](https://github.com/turrope13/DALVETER/actions/runs/49953145786/artifacts/17070363270), SHA-256 `467a440006122c7e0f9080c4eac450a9c4df8b3dad271aacccc3304ab3c2ccaf`. Exact retained draft and actionable app Cancel were visible over two sampled app frames at actual rotation 1; the extra read-only comparison immediately before tap also passed. Gboard did not own either pre-tap sampled app window, so the harness did **not** issue Back (no Gboard pre-tap capture in ZIP). After the explicit Cancel-coordinate tap, the final reported window again belonged to full-screen Gboard, with no DALVETER nodes; the same strict post-Cancel wait timed out. The proof does not distinguish a keyboard focus/interception race from dialog dismissal followed by IME focus.
- Post-Cancel item/UI/persistence and final offline probes remain **NOT_RUN**. No claim of a product regression, no third runner, no edits to product or user data.
