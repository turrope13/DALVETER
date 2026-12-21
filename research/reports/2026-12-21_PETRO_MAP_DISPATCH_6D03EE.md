# ТЗ‑10 — exact map search dispatch, two actors and graphics modes

Source `6d03ee7c532f98cc6528e16fb66be2f92cafff18`, tree `e4df8675ea8dc06f42e3eb9a9830750f94c752d8`, nearest production baseline c71a3b3. Test-only successor of 63dd0a86; does not change application or previous tests. Verified test blob `a0b62db7abc0a301f8ed0245b01c9e0439cb814a`.

Fresh local Gradle 8.9/JDK17/SDK35/Robolectric 4.14.1 validated offline input. One `:app:testDebugUnitTest` run, four exact selectors with --offline --rerun --max-workers=1; package graph prohibited. 5m45s, Gradle exit 1. One fresh single-suite XML SHA-256 `634656daa29fe587d48ca99f8870e0a1328cb643f4f38eb7fff219b5799e534d`, **2 PASS / 2 FAIL / 0 BLOCKED / 0 SKIP**.

| Graphics | Input path | Observed outcome |
|---|---|---|
| DEFAULT | ACTIVITY_WINDOW | FAIL / KEY_NOT_INSERTED |
| DEFAULT | COMPOSE_ROOT | FAIL / KEY_NOT_INSERTED |
| NATIVE | ACTIVITY_WINDOW | PASS / PANEL_OPENED |
| NATIVE | COMPOSE_ROOT | PASS / PANEL_OPENED |

Both graphics-mode pairs had matched geometry and an actual 16ms advance of the test clock. In both Default runs the expected DOWN/UP reached the initial and final Compose-root observations, no neighboring dialog appeared and the key for the search field was never inserted. Native opened the exact field through both input paths. This makes losing the event solely on one tested dispatch path unlikely; it does not prove child-button delivery, a reason the callback did not run, or an app defect under the real Android InputDispatcher.

First read-only receipt parser rejected Gradle plain-console's start line followed by the same task's terminal FAILED line. Reverification of the **original** sealed XML/log allowed only that exact two-line sequence or a lone FAILED marker for exit 1. It still required a single BUILD FAILED, exact case IDs, all geometry/timing witnesses, and source/mtime/mode checks. No rerun, no XML edit, no raw files exported, no adopted secondary package. Hard host network isolation not attested. Android 35/emulator/device test, query/result selection and road pixels continue separately.
