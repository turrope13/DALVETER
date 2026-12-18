# DALVETER №068 — Android 35: future Safety WARNING and cancellation

Source unchanged: `5ff1e934996712b07248fb018af50e535a16e968`. Disposable public Ubuntu/KVM Android 35 emulator; native AI disabled for the ephemeral debug build. No release signing or publication.

| Attempt | Observed result |
|---|---|
| [50239720607](https://github.com/turrope13/DALVETER/actions/runs/50239720607), harness `0b6cdb0064479a73c24969a9e3e217d9f5e5ebe7` | FAIL before app launch: airplane=1, Wi-Fi=0, raw mobile_data=1 caused the old settings gate to reject the state; effective default network was not sampled by that gate. |
| [50241066718](https://github.com/turrope13/DALVETER/actions/runs/50241066718), [job 154953524449](https://github.com/turrope13/DALVETER/actions/runs/50241066718/job/154953524449), harness `5c933d6c1b8848c0df8e321b308c661b456b6015` | FAIL in step 10 at the menu assertion, after the effective offline prefix, real launch, guest selection, confirmed Home and the automated tap on «Открыть меню». No third attempt. |

Retry: exact-source check, selector unit tests, KVM/build, Android 35 boot and install all passed. Prefix required two successive samples with flight mode enabled, Wi-Fi off and exactly one `Active default network: none` record. Execution advanced past that guard; raw cellular preference alone was not a connectivity criterion.

Actual failure at inline Python line 227: `smoke.wait_for(lambda t: "Close navigation menu" in smoke.labels(t), 20)`. No hierarchy read errors. Last app labels: `DALVETER`, `Главная`, `Дневник`, `Знания`, `Карта`, `Карта и места`, `План`, `Профиль`, `Снаряжение`. The expected drawer marker was not observed within the bound. The evidence does not distinguish missed tap, unavailable/different semantics, or drawer behavior; no application or scheduler defect is established.

**NOT_RUN:** Safety screen, normal grant flow, date/time pickers, future deadline persistence, WARNING/DUE observation, cancellation and bounded absence/reappearance check, effective offline suffix. No extrapolation to reboot, physical phones or OEMs.

**Cleanup PASS:** package absence verification and independent AVD removal passed in both jobs; artifact upload allowed only text/JSON. Retry artifact ID `17202466112`, 1263 bytes, GitHub SHA-256 `dc1f4552677f766edb5e86d5d9fc533a6beec3e1093c38c4d09d347fd79cb228`. No APK/AAB uploaded.
