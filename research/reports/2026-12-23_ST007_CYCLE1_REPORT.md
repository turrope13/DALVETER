# ЭТАП007 — CYCLE 1 REPORT (2026-12-23, 07:10–08:10 UTC)

Ветка: `arena/ci-prod-003`. Стартовый SHA: `d285b3e41` (зелёный, 2161/0/0/1, lint 0/33).

## Направление A — ACCELERATION ENGINE
- **`scripts/ci/precheck.py`** (Уровень A): git diff --check, conflict markers, XML/JSON/YAML
  well-formedness, **ktlint 1.5.0 syntax pass** (style = warn, parser-ошибки = FAIL),
  resource refs (R.drawable/R.raw → res/), dalveterNativeAi flag sanity.
  Проверен на позитиве (PASS) и негативах (broken.kt, bad.xml, bad.json → FAIL).
  Ограничение задокументировано: **не заменяет компиляцию** (пойманная CI'ем ошибка
  Float/Int type mismatch precheck'ом не покрывается — level B остаётся обязательным).
- **Receipt-канал починен** (ранний фейл раньше молчал): `git add` с отсутствующим
  lint-файлом не добавлял НИЧЕГО → 'no receipt to push'. Теперь поштучный add —
  gradle.log с `e: file:` пушится всегда (без этого compile-ошибка 54db82b51 была бы не диагностируема).
- ktlint 2.0.0 нативный бинарь падает (VarHandleWrapper NPE) → используется **1.5.0**.

## Направление B — Visual Quality Engine
- **`.github/workflows/dalveter-ui-screenshots.yml`** + `gradle/preview-screenshots.init.gradle`:
  запуск DalveterLaunchTest + JournalVisualMatrixTest с `DALVETER_PREVIEW_DIR`,
  capture PNG (JVM-rendered, помечено как НЕ реальный Android), upload artifacts,
  публикация в ветку `arena/ui-screenshots` (постоянные raw-ссылки).
- **Первый успешный capture**: artifact `ui-screenshots-95b9b9b91…` = **4.5 MB PNG**
  (welcome/home/profile/home-night/profile-night/planner-compact). Publish-шаг падает —
  добавлена диагностика (publish-diag artifact) в `9fc573991`.
- Режимы §7 (dark/font/size/reduced-motion) — следующий итерация пайплайна.

## Направление C — Native AI (первый результат ✓)
- Существующий `dalveter-ai-studio-native-parity.yml` **расширен** (не дублирован):
  триггеры + `arena/ci-prod-003` c paths-фильтром (cpp/jni/build.gradle.kts/native scripts),
  + `workflow_dispatch`, + concurrency `native-${ref}`.
- **Результат: run `1cd28c5fa` = SUCCESS** — NDK 26.3 + CMake 3.22.1 provision,
  `test-native-verification.sh`, `assembleDebug -PdalveterNativeAi=true -PdalveterNativeAbi=arm64-v8a`,
  JNI check (`scripts/check-native-jni.sh`), 16KB zipalign ✓, sha256 APK.
- Статусы НЕ объединять (§8): **Native compilation verified ✓ / JNI verified ✓ /
  Model loading NOT_RUN / Real inference NOT_RUN / Android runtime NOT_RUN**.

## Направление D/QA — нестабильные тесты (§10)
- **`research/FLAKY_TESTS_REGISTRY.md`**: реестр с частотами (AiAssistantDraft 1/3,
  WeatherCityPilot class-level, WeatherHeadless `missingDark100` 20s timeout в 95b9b9b91,
  BundledLayers, StarterMapPointer, DalveterLaunch; закрытые: PlannerDirtyDismiss ✓,
  WeatherHeadless c166607de; RealQwen = BY DESIGN ≠ подтверждение инференса).
- **`.github/workflows/dalveter-flaky-probe.yml`**: N повторов одного класса в одном ране
  + pass/fail в step summary; первый прогон на 54db82b51 отработал (все 5 упали на
  compile-ошибке — ожидаемо, probe корректно классифицирует «deterministic» = все N).

## Design Lab / UI (§4/§5)
- **`DikoraStateView`** (dv-state-views): EMPTY/LOADING/ERROR/INFO, liveRegion, heading,
  action 48dp, stacked layout (width<360 || fontScale≥1.3), без анимаций (reduced-motion
  friendly). Не дубль: DikoraEmptyState = крупный полноэкранный, StatusPanel = статус-панель,
  StateView = компактный inline-семейство loading/error/action.
- **Интеграция в Home overview**: «Данные мест ещё не подтверждены» → LOADING,
  «Нет сохранённых мест» → EMPTY + detail + иконка Place.
- **`DikoraStateViewUiTest`**: loading progress + liveRegion, empty action callback (dark),
  error@fontScale2 на 320dp, stacked-threshold контракт.
- Ранее в ЭТАП006: drawer-группы ✓, scrim-токены ✓ (d285b3e41).

## §11 — `research/DEPENDENCY_MATRIX.md`
Полная матрица текущего набора (Gradle 8.9/AGP 8.7.3/Kotlin 2.0.21/KSP 1.0.28/BOM 2024.12.01/
Room 2.6.1/Robolectric 4.16.1/SDK 35/NDK 26.3) + очередь кандидатов
(activity-compose 1.13.1 → targetSdk 36 → BOM 2026.12.00 HIGH-RISK → AGP9 NO → kotlin+ksp chain).

## CI-статистика цикла
| SHA | K2 | Native | Screenshots | Probe |
|---|---|---|---|---|
| 1cd28c5fa | ✓ 2161/0 | **✓ SUCCESS** | — | — |
| 95b9b9b91 | ✗ флак WeatherHeadless missingDark100 | — | ✗ publish (capture ✓ 4.5MB) | — |
| 54db82b51 | ✗ compile DikoraStateView:72 Float/Int | — | ✗ (та же причина) | ✓ отработал (5/5 fail = deterministic) |
| 9fc573991 | в прогрессе | — | в прогрессе | — |

## Блокеры / открыто
1. Screenshots publish в `arena/ui-screenshots` — диагностика в 9fc573991.
2. AiAssistantDraft — probe-серия на зелёном коде (после 9fc573991).
3. Maps/GPS (§9) и PACKAGE B–G — не начаты.
4. Компоненты Design Lab 2.0: 1/5 (dv-state-views) — остались bottom-sheet, quick-actions, motion, swipe-commit.

## Расходы
0 ₽. Использованы: GitHub Actions free runners (k2 + native + screenshots + probe параллельно),
artifact storage, git-ветка для скриншотов. Платных ресурсов нет.
