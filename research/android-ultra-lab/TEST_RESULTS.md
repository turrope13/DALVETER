# TEST_RESULTS — сводка всех запусков цикла 2026-12-21

Статусы: PASS · FAIL · PARTIAL · NOT_RUN · BLOCKED.

## Локальные (песочница)

| Проверка | Команда | Статус | Доказательство |
|----------|---------|--------|----------------|
| JVM-смоук | `scripts/local/check-jvm.sh` | **PASS** 131/0 | лог check-all.log |
| Полный gate (1) | `check-all.sh` шаги 1–37 | **PASS** | check-all.log |
| Полный gate (2) | шаги 40–118 | **PASS** | check-remainder.log, 0 traceback |
| Догоняющие наборы | barometer/track-gpx/armory×5 | **PASS** 7/7 | вывод в сессии |
| Интегральные векторы | `check-integrated-vectors.py` | **BLOCKED** | нет upstream-архива (sha256 зафиксирован) |
| Plus Code (javac) | `check-plus-code.sh` | **BLOCKED** → выполняется в CI | нет javac в jdk4py |
| Восстановление среды | `restore-environment.sh` | **PASS** exit 0 | статус-файлы android-lab |
| Health-check | `health-check.sh --strict` | **PASS** RESULT: OK | вывод в сессии |
| Эмулятор/устройство | — | **NOT_RUN** (нет KVM/SDK) | см. COMPATIBILITY_MATRIX |

## CI (GitHub Actions, ветка arena/3ea62175-dalveter)

| Ран | Коммит | Статус | Что выяснено |
|-----|--------|--------|--------------|
| 50790034766 | a521395 | **FAIL** | KSP-плагин не зарезолвился (трансиентная сеть раннера; версия существует в Maven Central — проверено поиском) |
| 50791049607 | 6cf1fe0 | **FAIL** | зеркало помогло: Gradle/Kotlin/AGP дошли до native CMake; падение — нет локальных исходников llama.cpp (известный блокер проекта) |
| 50792973785 | 8cef980 | ⏳ | добавлен провижининг llama.cpp@b4445 + javac-проверка |

Промежуточные результаты ранов (опубликованы в `reports/android-ultra-lab`):

| Артефакт | Ран 1 | Ран 2 |
|----------|-------|-------|
| Unit tests | 0 (не дошли) | 0 (не дошли) |
| Lint | unavailable | unavailable |
| APK/AAB | нет | нет |
| gitleaks | **3 findings** | (в отчёте) |
| Semgrep | 0 findings | (в отчёте) |
| SBOM | 0 components (резолв упал) | (в отчёте) |
| gradle-build.log | 20 КБ | 25 КБ (ошибка cmake) |

## Ожидаемые результаты рана 3 (после провижининга llama.cpp)

- assembleDebug + bundleDebug + testDebugUnitTest + lintDebug — цель;
- при успехе: APK/AAB в artifacts, apk-audit.json с реальным манифестом,
  unit-тесты JUnit/Robolectric с подсчётом, lint-сводка;
- при новой ошибке: диагностика по gradle-build.log и следующая итерация.

## Честные NOT_RUN цикла

- Инструментальные тесты на устройстве/эмуляторе (джоб определён, ручной запуск).
- Android Profiler/Perfetto/Macrobenchmark (требуют устройство).
- Screenshot/visual regression (следующий цикл, CI).
- «Открытие проекта в Android Studio» — GUI+CDN недоступны (CLI-режим задействован).
