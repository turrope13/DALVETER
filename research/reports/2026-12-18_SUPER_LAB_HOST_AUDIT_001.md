# DALVETER Super Lab · host audit checkpoint · 2026-12-18

## Статус

- Ветка: `arena/dalveter-super-lab-20261218`.
- База кандидата: `b4a1bfcac90081cbec77f8469b892661a655542f` (PR #422, open draft).
- Финальная кодовая ревизия после регрессионных правок: `d786d9190bc5ce513c26e910a49f9b48406baea9`.
- Targeted host-прогон: **PASS** для standalone Weather Diary и всех семи repaired-команд.
- Общий `scripts/local/check-all.sh`: **BLOCKED**, а не PASS, из-за отсутствующего входного `integration/upstream/DALVETER_ASSETS_FINAL.zip`.
- Android `testDebugUnitTest` и `lintDebug` локально не подтверждены: предыдущие попытки не завершились из-за resource pressure на KSP/compile; offline-режим также не нашёл `kotlin-compose-compiler-plugin-embeddable:2.0.21`.
- APK/AAB, эмулятор, push, merge и изменения `main`: **NOT_RUN**.

## Продуктовое исправление

`app/src/main/java/ru/dikora/app/data/weather/WeatherDiaryQuery.kt`:

- Для name-only attribution из подсчёта одноимённых мест исключаются только валидные незвязанные GPS-only места (`mapPlaceId == null`, обе координаты finite и в допустимых диапазонах).
- Linked места и места с повреждёнными координатами по-прежнему вызывают fail-closed ambiguity.
- Assertion в `Cycle035Checks.kt` не ослаблялся; фиктивный upstream ZIP не создавался.

`scripts/local/WeatherDiaryLocationChecks.kt` дополнен явными host-регрессиями:

1. валидное одноимённое GPS-only место не создаёт name-only неоднозначности для ручного места;
2. linked same-name и linked place с координатами сохраняют ambiguous/fail-closed поведение;
3. координаты `Double.NaN` не могут быть проигнорированы для name attribution.

## Финальные targeted проверки

Все команды запускались после последней продуктовой и тестовой правки. Полные логи: [targeted-set.log](2026-12-18_SUPER_LAB_HOST_AUDIT_001/targeted-set.log).

| Проверка | Результат |
| --- | --- |
| Standalone `WeatherDiaryLocationChecks.kt` | **14 PASS**, exit 0; [weather-diary.log](2026-12-18_SUPER_LAB_HOST_AUDIT_001/weather-diary.log) |
| `scripts/local/check-cycle-035.sh` | **56 сценариев**, exit 0 |
| `scripts/local/check-unified-010.sh` | **39 сценариев**, exit 0 |
| `scripts/local/check-unified-013.sh` | **18 сценариев**, exit 0 |
| `scripts/local/check-weather-repository-host.sh` | **26 сценариев**, exit 0 |
| `scripts/local/check-cycle-046.sh` | **38 сценариев**, exit 0 |
| `scripts/local/check-cycle-047.sh` | **65 сценариев**, exit 0 |
| `scripts/local/check-cycle-064.sh` | **9 сценариев**, exit 0 |

Для standalone использовался `kotlinc -jvm-target 17` с реальными исходниками `LocalTextQuery.kt`, `PlaceCoordinates.kt`, `PlaceStorage.kt`, `WeatherMapPlacePolicy.kt`, `WeatherModels.kt`, `WeatherCachePolicy.kt`, `WeatherMutationGuard.kt`, `WeatherDiaryQuery.kt` и `WeatherDiaryLocationChecks.kt`; затем `java -jar`.

## Общий gate

Финальный запуск `bash scripts/local/check-all.sh` завершился с **exit 1** на `scripts/local/check-integrated-vectors.py`:

```text
FileNotFoundError: .../integration/upstream/DALVETER_ASSETS_FINAL.zip
```

В этом запуске gate дошёл до integrated vectors, поэтому предшествующие команды завершились с exit 0. Команды после отсутствующего ZIP **не выполнялись**. Integrated vectors не имеют PASS; общий gate не повышен. Полный лог: [check-all.log](2026-12-18_SUPER_LAB_HOST_AUDIT_001/check-all.log).

## Дополнительные ранее подтверждённые host-результаты

Это отдельные предыдущие прогоны, не замена финального targeted set:

- backup safety: **84 PASS / 0 FAIL**;
- host JVM: **131 PASS / 0 FAIL**;
- navigation: **57**, map/field: **47**, offline search: **6**, CONNECT: **227**, journal duration: **5** сценариев PASS.

`scripts/local/arena-headless-env.sh` повторно проверил pinned official artifacts и checksums: Temurin `17.0.21.1+2`, Kotlin `2.0.21`, adb `37.0.3-16887417`. Он не выполняет license acceptance, packaging или эмулятор.

## Локальные коммиты и ограничения

Код и harness зафиксированы только локально:

- `80d0af6ce5b35f836a396bd7986c143231194b13` — fail-closed name-only attribution;
- `468927ae308c3ef67fc4d2f929ec54b7469b4a57` — repaired host source lists и headless setup;
- `d786d9190bc5ce513c26e910a49f9b48406baea9` — дополнительный valid GPS-only регрессионный тест.

`git diff --check` и `bash -n` для изменённых shell-скриптов: **PASS**. Security scanners (`semgrep`, `gitleaks`, `shellcheck`, `actionlint`, `zizmor`, `osv-scanner`, `mobsf-scan`, `detekt`, `ktlint`) в этой среде не установлены; security scan не заявляется.

Следующий шаг — получить реальный upstream ZIP из авторизованного источника и повторить общий gate. До полного Android CI/lint, проверки на устройстве и отдельного разрешения владельца релиз не готовится.
