# Тестовая лаборатория (цикл 2026-12-21)

## Уровни тестирования и где выполняются

| Уровень | Инструменты | Где | Статус цикла |
|---------|-------------|-----|--------------|
| 1. Хост-JVM (без Gradle) | kotlinc 2.0.21 + самописные checks (scripts/local) | песочница | ✅ пройден |
| 2. Python-юниты | unittest (scripts/knowledge, scripts/qa/tests, scripts/local/test_*.py) | песочница | ✅ пройден |
| 3. Unit Android/Robolectric | JUnit 4.13.2 + Robolectric 4.14.1 через Gradle | CI | ⏳ ran 2 |
| 4. Lint | Android Lint (AGP) | CI | ⏳ ran 2 |
| 5. Инструментальные | androidTest (ExportImageDeviceCodecTest) + emulator KVM | CI (джоб emulator) | 📋 ручной запуск |
| 6. Визуальный | Paparazzi/Roborazzi (Maven-зависимости) | CI (следующий цикл) | 📋 |
| 7. Производительность | AndroidX Benchmark/Macrobenchmark, Perfetto | CI+устройство | 📋 |

Правило проекта сохранено: **Robolectric ≠ Android-устройство**; статусы
разделяются PASS / FAIL / PARTIAL / NOT_RUN / BLOCKED.

## Что реально пройдено в цикле (доказательства в reports/)

- `check-jvm.sh`: **131 passed, 0 failed** (27.9 s).
- `check-all.sh` шаги 1–37: knowledge-юниты 43, map/field 33, navigation 49,
  trip-map 18, gear review 22, gear care 21, planner 26, trip-history 23,
  knowledge discovery 32, sqlite guards 12+11, weather 221, backup 73,
  privacy 61, route area 26, route tile 16 и др. — все PASS.
- `check-all.sh` шаги 40–193 (остаток): см. reports/CHECK_ALL_20261221.md.
- Шаг 38 `check-integrated-vectors.py`: **BLOCKED** — отсутствует
  `integration/upstream/DALVETER_ASSETS_FINAL.zip` (46 595 111 байт,
  sha256 a892e1121bb169a7f33b4919e895fd6dd018776ee2b54c85b70bba12a9bd97f2;
  в git и Google Drive не найден). НЕ выдаётся за пройденный.

## Регрессионная политика

Каждый исправленный дефект получает проверку в scripts/local (где это
технически возможно) — существующая практика проекта (Cycle023…Cycle098)
сохранена; новые дефекты цикла добавляются туда же.

## Автоматическое обнаружение классов дефектов (п.11)

| Класс | Механизм |
|-------|----------|
| Критические ошибки/падения | unit-тесты CI + хост-JVM checks |
| Потеря данных | backup/restore checks (73+ сценария), journal sqlite guards |
| Утечки памяти | 📋 LeakCanary (следующий цикл, debug-сборка) |
| ANR/производительность | 📋 Macrobenchmark + Perfetto (следующий цикл) |
| Ошибки вычислений | field/geodesy checks + oracles (scripts/lab) |
| Нарушения безопасности | gitleaks, Semgrep, apk_audit, scripts/qa/security_audit.py |
| Неработающие функции | 100+ поведенческих checks |
| Ошибки интерфейса | Compose UI tests в составе unit-тестов CI; визуальный уровень 📋 |
| Проблемы совместимости | minSdk 26 targetSdk 35; эмулятор-джоб (API 30) + 📋 API 26 |
| Офлайн-режим | существующие offline-map/search checks проекта |
