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
| 50792973785 | 8cef980 | **PASS** ✅ | провижининг llama.cpp@b4445 сработал; полная сборка зелёная |
| 50795565316 | 413e9f3 | ⏳ (диспатч) | сканы до провижининга, фикс apk-audit + **джоб эмулятора (connectedDebugAndroidTest)** |

## Результат рана 50792973785 (полный успех сборки)

| Проверка | Результат |
|----------|-----------|
| Gradle (assembleDebug + bundleDebug + testDebugUnitTest + lintDebug, native AI ON) | **BUILD SUCCESSFUL in 10m 21s**, exit 0 |
| Unit-тесты JUnit/Robolectric | **1204 теста: 1203 passed, 0 failures, 0 errors, 1 skipped** (180 файлов) |
| Android Lint | 164 замечания: 134 Warning, 30 Information, **0 Fatal** |
| Debug APK | 47 070 100 байт, sha256 `1bfde2aede8902d6606089dad0ac8e1401ef870bf2a7f3d5f5678eae82c5f538` |
| Debug AAB | 44 122 440 байт |
| Gitleaks | 5 findings → **триаж: все ложные** (2 × xxhash-интринсики vendored llama.cpp, 3 × строки preference-ключей `favorite_*_ids_v1`); реальных секретов 0 |
| Semgrep (p/secrets, p/android) | 0 findings |
| SBOM CycloneDX | 168 компонентов из фактического Gradle-резолва |
| Host javac-проверка (check-plus-code) | выполняется в CI (в песочнице BLOCKED) |
| Артефакты | dalveter-debug-apk, dalveter-debug-aab, android-ultra-lab-reports (7–14 дней) |

Промежуточные результаты ранов 1–2 (опубликованы в `reports/android-ultra-lab`):

| Артефакт | Ран 1 | Ран 2 |
|----------|-------|-------|
| Unit tests | 0 (не дошли) | 0 (не дошли) |
| Lint | unavailable | unavailable |
| APK/AAB | нет | нет |
| gitleaks | 3 findings | (в отчёте) |
| Semgrep | 0 findings | (в отчёте) |
| SBOM | 0 components (резолв упал) | (в отчёте) |

## Честные NOT_RUN цикла

- Инструментальные тесты на устройстве/эмуляторе (джоб определён, ручной запуск).
- Android Profiler/Perfetto/Macrobenchmark (требуют устройство).
- Screenshot/visual regression (следующий цикл, CI).
- «Открытие проекта в Android Studio» — GUI+CDN недоступны (CLI-режим задействован).
