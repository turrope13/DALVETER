# DALVETER · локальная проверка явного обновления погоды · 2026-12-21

**Статус: RED воспроизведён; GREEN 12/12.** Область: `LOCAL_ONLY_NO_OS_EGRESS_ATTESTATION`. Реальные тела тестов выполнены в Robolectric API 34 / Native с подставным провайдером и синтетическими данными. Это не приёмка Android, не проверка MET Norway или другого живого API и не доказательство отсутствия сетевого выхода на уровне ОС.

Предыдущая сохранённая точка: [518a1afb](https://github.com/turrope13/DALVETER/commit/518a1afbff0038b6163d37ffe5913744109dedaf). Этот отчёт не меняет приложение, флаги, ветку интеграции или допуск публичного погодного провайдера.

## Точные входы и результаты

| Этап | App SHA / дерево | Scope и итог |
|---|---|---|
| RED | `872bee8f631ad5c7dc5c639370509960e5d2e4ea` / `1931445a82527f07f3b4062661d6d12b442ebea6` | 1 свежий тест, 0 PASS / **1 ожидаемый FAIL** / 0 ERROR / 0 SKIP; Gradle 1, **5m06s**. |
| GREEN | `968e0a26fde485c601fa0f6836ff7fe6f4139d29` / `382963ebaa10c3b7c72291e113ad440e3eeb8864` | 12 свежих тестов, **12 PASS** / 0 FAIL / 0 ERROR / 0 SKIP; Gradle 0, **5m14s**. |

- Точные родительские исходники: RED `16963715bcba8b2b393991e0fe1822e4e4c64341`; GREEN `1e7e9e679f00f26177e311464e749340e4b8a3e0`. В каждом дочернем коммите изменён только один импорт `SemanticsActions` в общем тесте. Его Git blob в обеих ветках побайтно одинаков: `7060c1464c112c0f91a15c6939593701e3eb4541`. Две вспомогательные серии GREEN (`WeatherForecastFallbackUiTest` и `WeatherMapRefreshUiTest`) имеют изменения относительно RED; равенство относится к общему контрольному тесту, не ко всем вспомогательным тестам.
- Сохранённые локальные исходники повторно сверены по HEAD и дереву; рабочие деревья чисты на момент проверки. Оба сохранённых дерева без APK/AAB. Время каждого XML не раньше отметки соответствующего старта; наборы и статусы ниже подтверждены чтением файлов без изменения и без публикации их содержимого.
- Один и тот же `coldOpenAndUncachedSelectionWaitForExplicitProviderRequest` на RED остановился до ручного обновления: `java.lang.AssertionError`, `COLD_OPEN`, `expected:<0> but was:<1>`; в точном тесте строка 122 проверяет число вызовов, строка 126 запускает контроль первого входа. На GREEN этот же метод прошёл. Изменение читает локальный прогноз при входе и выборе места; вызов провайдера остаётся явным. На GREEN также прошли проверки прежних данных, перевода часов, смены места и обновлений без карты в предусмотренных режимах.

## Контрольные суммы свежих XML

| Этап, тестовый набор | Выполнено / исход | SHA-256 закрытого XML |
|---|---|---|
| RED · WeatherExplicitRecheckUiTest | 1 FAIL (ожидаемый) | `4d6afe5242fc17e2188521a8fd5305d3e8a8f08fdace92b1b3f04ee966adbbf2` |
| GREEN · WeatherExplicitRecheckUiTest | 4 PASS | `dc3fd4b233a9c66cb7133d888ea93f787e8c9efd6d59dcfbe74c59fba117ed4a` |
| GREEN · WeatherForecastClockRollbackUiTest | 2 PASS | `a00ff87adbf029b8aa2a3dffd41cdec345386003a35da50140353cc718aec5d9` |
| GREEN · WeatherForecastFallbackUiTest | 2 PASS | `9d9844b79864053e966326d2831c89ee64e4f221d532c950df6c43bc7ba0b5de` |
| GREEN · WeatherMapRefreshUiTest | 4 PASS | `e4b9a0d4385d8c3908e2eccaf8566c87e99b2b854708d150483174f5970397dc` |

| Этап | SHA-256 списка селекторов | SHA-256 закрытого лога Gradle |
|---|---|---|
| RED | `f65d3a42c78d54e272ea92fa8f03e1f83bc0e8ac9348e9f2a0a8d31ea72d257e` | `1be4ac85a8020e3c3d4d688a58f4633dc93eb6b8c35183f9c3366c35a9a6a8c7` |
| GREEN | `2f31b84a9f4cfeb032afd034209dac6e5ab778409cce7ff05a5d74c8501ed04a` | `22f8fc4cedfae2a380a6be6cda941aa7fbaae1d382a3b34dfff5ad2e7d71f3a0` |

Открытые границы: контроль egress на уровне ОС, emulator/realme, живой API и точная проверка будущего интегрированного дерева **NOT RUN**. Сырые XML, логи и локальные пути не публикуются.
