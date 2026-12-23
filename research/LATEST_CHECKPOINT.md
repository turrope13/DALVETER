# DALVETER · ЭТАП007 checkpoint (обновлён 2026-12-23T12:10Z)

Ветка `arena/ci-prod-003`, эталон **`353432c94` = tests=2167 failures=0 errors=0 skipped=1 pass=2166, lint 0/33, K2 SUCCESS** (dv-motion принят: DikoraMotion.kt + Home hero shortcuts + DikoraMotionUiTest).

## Визуальный пайплайн (§7) — РАБОТАЕТ ПОЛНОСТЬЮ
- Capture (JVM/Robolectric) → artifact 4.5MB PNG (30 дней) → **publish в `arena/ui-screenshots` = постоянные ссылки**:
  `https://raw.githubusercontent.com/turrope13/DALVETER/arena/ui-screenshots/runs/<sha>/{home,home-night,profile,profile-night,welcome,planner-compact}.png`
- Диагностика publish: ветка `arena/shots-status` (`status/last.log` = sha/publish_status/png_count/at; `status/publish-diag.log` = set-x трейс с REDACTED-токеном).
- Исправлено в пайплайне (уроки): (1) glob bash не нашёл PNG под `runner.temp` → `find`; (2) `GITHUB_TOKEN` не экспортировался в env шага; (3) git clone вырезает credentials из remote URL → `remote set-url`; (4) URL аутентификации должен быть `https://TOKEN@host/...` (userinfo ДО host — старое выражение давало `https://github.com/TOKEN@host/...` → push молча 404); (5) set -x печатал токен в diag-файл → push-protection GitHub блокировал push с диагностикой → `sed -u` redaction в потоке trace; (6) push-ошибки в функции глотались (set -e отключён в if-контексте) → `|| return 1`.

## ЭТАП007 статус
- **A (§2):** `scripts/ci/precheck.py` level A PASS (синтаксис/XML/JSON/YAML/ktlint-parser/KNOWN_MISTAKES/guard); типы НЕ ловит → level B (CI compile) обязателен.
- **B (§7):** пайплайн выше — закрыт.
- **C (§8):** Native AI CI SUCCESS `1cd28c5fa`; Native compilation/JNI ✓; Model loading/Real inference/Android runtime = NOT_RUN (статусы не объединять).
- **D (§19):** dv-state-views `90b860d39` ✓, dv-motion `353432c94` ✓; осталось: bottom-sheet, quick-actions, swipe-commit.
- **§10:** флак-реестр `research/FLAKY_TESTS_REGISTRY.md`; probe `dalveter-flaky-probe.yml` (матрица N прогонов); открытые: AiAssistantDraft 1/3, BundledLayers episodic, WeatherHeadless ComposeTimeout-семейство (missingDark100/200, missingLight100 — рецидивы), MAP tap.
- **§11:** `research/DEPENDENCY_MATRIX.md`.
- **§16:** `research/reports/2026-12-23_ST007_CYCLE1_REPORT.md`; cycle2 = этот checkpoint + отчёт ниже.

## Среда (не менять)
- guard: `python3 gradle_guard2.py <wd> <log> <summary> <cg_max_MB=7000> <va_min_MB=1944> <env.json> -- <cmd>`; env `/var/tmp/dalveter/lab/env-cache.json`; gradle `~/.cache/dalveter-lab/gradle-dist/gradle-8.9/bin/gradle`; init `-I gradle/verify-no-packaging.init.gradle -I gradle/arena-tests.init.gradle`; `--max-workers=1 --no-parallel --no-daemon --console=plain`.
- receipt: `+refs/heads/arena/ci-receipts:...`; push через `commit-tree -p` не триггерит CI; поштучный `git add`.
- push только SSH; не пушить при in-progress; `[skip ci]` гасит ран; precheck перед каждым add.
- `/var/tmp` не переживает рестарт; JuiceFS = `timeout 8 cat`/grep по одному файлу.

## Следующие шаги
1. dv-bottom-sheet (§4 компонент, интеграция в PlacesScreen — BottomSheet в проекте отсутствует, новая функциональность PACKAGE B).
2. dv-quick-actions / dv-swipe-commit (§4; Swipe Commit — с альтернативным действием).
3. BEFORE/AFTER по экранам на постоянных ссылках (§7), расширение матрицы (шрифты100/150/200%, состояния).
4. §6 PACKAGE A/Home (§18 — несколько экранов уже: welcome/home/profile/home-night/planner).
5. Реестр флаков: серия ≥5 для AiAssistantDraft на зелёном build.
6. Цикл-отчёт §16 каждые30 мин (за остановленные периоды не выдумывать).
