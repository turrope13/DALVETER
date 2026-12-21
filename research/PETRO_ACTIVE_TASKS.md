# DALVETER / active work

## Передача смены · 21.12, 17:10 МСК

- **Принято 1/28:** ТЗ‑01 проверено на точном 050aa607 (sealed offline compile). Незавершённые проверки не перенесены в PASS.
- **ТЗ‑10/25:** c71a3b3 — 1 833 PASS, 2 FAIL в Robolectric Default (исходные проверки сохранены), 1 Qwen SKIP; два Native сценария поиска прошли. Слой карты прошёл 6 целевых проверок на c71. Не доказаны дорожные пиксели/точное касание API35 на устройстве. A/B диагностика `6d03ee7c` проверена независимо по исходнику; её четыре метода ещё NOT RUN.
- **ТЗ‑03:** [c71 Lint](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50814040705/job/156819282297) — 0 ошибок, 115 предупреждений, 30 информационных. Состав старых предупреждений не сопоставлен.
- **ТЗ‑14:** `753eafe3` — объединённый кандидат MAP/Weather, 7/7 целевых проверок, включая запоздавший GPS и прежнее ручное обновление. Отдельно NOT RUN: выдача разрешения после ухода `76b74b68`, тот же пункт `0a059c9b`.
- **ТЗ‑07:** `88815b13` — 1/1 компактное предупреждение при 320 dp/200%; отдельный RED legacy pause `2527edbe` запущен, не принимать догадку за исход. Пауза/продолжение, состояния Room, и обычные сценарии проверяются независимо.
- **Шаг после Journal:** один локальный прогон 6d03ee после приватного проверяющего скрипта; затем фактический compileDebugAndroidTestKotlin preflight без упаковки. Не запускать одновременно тяжёлые Gradle. Локальный RUN не считать аппаратной/сетевой аттестацией.
- **Дизайн:** `01d00242` — только новый GPS-рисунок при тех же подписях и кнопке 48 dp; 4 UI-сценария/превью пока NOT RUN. На телефон прежний ARM64 Debug APK `9de4f16` не установлен. Main и релиз не менялись.
- Возобновление: сначала проверять настоящие живые процессы и свежие отчёты, а не создавать дубли; действующие сборки и покрытие пересматривать по SHA. Отдельные Work/Codex не создаются.


## 21.12.2026 · 16:27 МСК · восстановление после остановки

- **Локальный единственный тяжёлый тест:** `c71a3b3d` Native Robolectric проверка источника прикреплённого слоя + 5 прежних компактных/компасных тестов. Подтверждён run start; результат ещё не принят. Предыдущий `f0c388db`: фактический целевой RED, [точная квитанция](reports/2026-12-21_PETRO_MAP_LAYERS_ATTACHED_RED.md).
- **Публичный единственный тяжёлый CI:** [50810056981](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50810056981) точный `9de4f16` Lint, исправленная подготовка проверенного переносимого JDK/SDK. Не повторять тот же workflow без причины, не утверждать Lint pass без свежего отчёта.
- **Следующий локальный порядок** после MAP: один test-only `ad7f57fb` для второй несвязанной записи в Weather, отдельный компактный Journal после исправления lambda сообщения компилятора (старый `338fccbd` не дошёл до теста), затем полная регрессия общего источника если хватает диска. Изолированные ветки. Строгий офлайн-гейт Android не обходить; источник probe только для чтения, не установлен.
- **Модель** у внутренних агентов запрошена GPT-6.2 Astra Ultra, слоты переназначаются по фактическому выполнению. Нет внешнего Work/Codex. Точные подтверждённые результаты — в [LATEST_CHECKPOINT](LATEST_CHECKPOINT.md) и [индексе квитанций](PETRO_RECEIPT_INDEX.json). Следующая сверка по действующему получасовому расписанию, без дубликата.

| ID | Priority | Executor | Model requested | State | Evidence / next |
|---|---|---|---|---|---|
| SYS-01 | P0 | Dot directly | None | DONE | B1 lifted for built-in agents by the owner, external tasks and spending still prohibited. |
| M2 | P1 | Standard public GitHub runner | None | DONE | [V9](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50636936465), controller `143bee962533fa4ebb39bc9540c1df19571ee59c`, target `4285310500b5206a4ef6425d97d86a95969203bf` tree `0a05d8ea55344167d175f7d6cd0aa8cf0ec31b27`. 2 PASS / 2 FAIL: both Default time out, both Native pass; target sees no Default pointer or click. |
| M6 | P1 | Unassigned Android runner | None | WAIT | Current Dot host has no /dev/kvm, adb or emulator on PATH; no real Android or verified emulator session used. Do not equate Native Robolectric with Android. |

Prior V8 completed: 2 PASS / 2 FAIL, original and root observer each split Default/Native. No app assumption beyond actual evidence. Latest [queue](PETRO_WORK_QUEUE.md).

### Post-launch rolling assignments
Latest [findings](reports/2026-12-20_PETRO_NATIVE_LANES_001.md). Initial A2/D4/M4/I5/F1/Q5 reports received, plus A4/D5/I4 reports. F1 and I5 still need tests to count as fully verified.

| Task | Internal lane | Scope | Status at checkpoint |
|---|---|---|---|
| A6 | architect62 | Antimeridian ownership and existing route/map tests | Handoff issued; see live session |
| D6 | designer62 | Provenance and purpose of existing graphics | Handoff issued; see live session |
| M5 | maps | Offline import versus rendered pixels and credits | Handoff issued; see live session |
| I5-R1 | intelligence | Draft isolated late-event cancellation test | Handoff issued; see live session |
| F5 | product | Draft clock rollback at exact forecast receipt time | Handoff issued; see live session |
| Q4 | quality | Cross-check exact V9 JUnit selectors and fail-closed policy | Handoff issued; see live session |

[Saved test-only candidate](https://github.com/turrope13/DALVETER/commit/bfb84df3167ecd9c4dd3714121621bf7dcd959f6); host suites 1370 PASS, weather Robolectric and Android emulator/device not run. Additional lane reports and proposals are [durable](reports/2026-12-20_PETRO_NATIVE_LANES_001.md). Initial snapshots above are historical; continue independent handoffs from the live session while available, and restore from this checkpoint if the session ends.

### Restart checkpoint · 21:40 MSK
[Current six-lane handoff](reports/2026-12-20_PETRO_RESTART_002.md) supersedes the last historical active table. The owner-configured hourly Dot task is active; use live agent and Actions state before restoring any execution. [Journal chronology CI](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50664297993) is already in progress, so do not start a duplicate. [Weather GPS foreground candidate](https://github.com/turrope13/DALVETER/commit/bc2d5d07644d777624c1d604e1ec353ccb12193a) and [AI stale encyclopedia storage receipt](https://github.com/turrope13/DALVETER/commit/14ffef5a97d961f0c1ad71a4dfba497d4200b9f6) are isolated and untested on Android JVM at save. Next candidate runs must be serialized behind journal CI. Devices, economy and no external Work/Codex remain gated as in [policy](PETRO_ZERO_WORK_CODEX.md).

### Before the first hourly handoff (22:00 MSK)
[Inline journal CI](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50665870370) is already in progress, controller `95ca7b963a59a63473bc0eb6864cb29199499d37`, app `c3e1a9f401f9daff77d3ac754964b8840028454e`, tree `522bb577abb3e1d15943a09c62913bfb59438cb1`: exact four `JournalFinishDraftUiTest` cases, actual offline Android JVM when it runs, no APK/AAB. Verify the fresh report before creating another heavy job. Journal repository chronology **3/3 PASS** and compact map **4/4 PASS** on their respective exact independent trees; do not copy status to untested tree. [Home compact first-fold case](https://github.com/turrope13/DALVETER/commit/884c9cf2da42fd09a2a0d63553b739208860235a) is test-only / NOT_RUN. V2 Android35 is inert and not promoted, readiness still requires exact official package payload proof and display identity; QA v3 is a bounded preflight plan, not a result. The first recurring task should check live internal workers and any active run first, then resume independent work from [the saved checkpoint](reports/2026-12-20_PETRO_RESTART_002.md). Never start a second copy, external Work/Codex or any paid facility.

### Current handoff · 06:00 cycle, 21 December (MSK)

Verified at start: six useful internal roles started with requested GPT-6.2 Astra Ultra, independent context. No externally delegated Work/Codex: internal consumption not independently measured. Assignment history, not a claim that agents stay alive between wakes. Inspect live list before filling slots.

| Lane | Handoff |
|---|---|
| QA / full suite | Offline discovery verifier [21f260e](https://github.com/turrope13/DALVETER-test-builds/commit/21f260e71bd8233f1520403f99d24e9d09154acb), no Gradle discovery or full regression; detached controller is the next prerequisite. |
| Journal builder | [3c21999](https://github.com/turrope13/DALVETER/commit/3c2199921c6fed527d9259fead38e749ecca52e5) + [fff9e91](https://github.com/turrope13/DALVETER-test-builds/commit/fff9e918541e30b3550033cc353458bfb44d09af), independent static GO, NOT RUN; classify failures separately and do not claim a product cause from generic stages. |
| Independent auditor | Journal accepted for standalone diagnostics only. Layers controller hardened [e0f5d52](https://github.com/turrope13/DALVETER-test-builds/commit/e0f5d52a804355b4f006c68f20caf18e1670bece) after prior one-shot review; still no test result. Gear review checks actual fixture and compatibility. |
| Maps | Two real-touch modes [5df737b](https://github.com/turrope13/DALVETER/commit/5df737b1ce9dc68547932a0a15c1cd60874e88d6) test only; map pixels and device separate. |
| Weather / features | [50717845163](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50717845163) in progress at dispatch, one heavy runner, exact f6ca290 and b81fca9; 06:20 watcher. While waiting, [gear fraction candidate](https://github.com/turrope13/DALVETER/commit/27e76e0b2796c3dbb6d7d90195527f86098f8ff1) is test-only. |
| AI | 9/9 actual host metric tests on telemetry-only 6dbceb2; app runtime still unwired, no Qwen/device. |

Do not start a second Gradle run before the weather run is terminal. [Canonical dated evidence and exact limits](reports/2026-12-20_PETRO_RESTART_002.md).
