# FINAL_REPORT_FOR_PETRO — grok/weather-quality-g001 (G002)

## База, PR и результат
- База V129 (merge-base с проверочной веткой): `3e323f83569e18f668f9c72a3d86981629e66815`
- Сообщение этого коммита: `V129 R2: exercise checklist conflict from confirmed UI-created fixture`
- В задании точка названа V129 R3. SHA совпал. Текст коммита — R2. Другую точку не подменял
- Проверочная ветка: `integration/dalveter-v129-r3-checklist-fishing-union-20261230`
- Её tip на момент проверки: `58b7cf12f73ddfe1965d1e9651baacb2889b2265` (один CI-файл поверх V129). Ветку не двигал и не сливал
- `git merge-base HEAD origin/integration/dalveter-v129-r3-checklist-fishing-union-20261230` = `3e323f83569e18f668f9c72a3d86981629e66815`
- Ветка на 1 коммит позади проверочной и на наши коммиты впереди. Это не дифф в 672 файла
- Предыдущий зафиксированный HEAD задания: `9a19ad2dc60cdeae8d044dd08f5b63050ad7820f`
- Промежуточный HEAD до этой сессии: `13362145ed4e5ca323182697575ba07fd026345a`
- Функциональный коммит этой сессии: `e3719a232ca2b3bad8bd8c2e81151ab10c18ad21`
- Итоговый HEAD — коммит, который записывает этот отчёт (непосредственно после `e3719a23`)
- main не менялся. Слияния нет. APK/AAB не собирались
- Черновик: https://github.com/turrope13/DALVETER/pull/443
- База PR уже `integration/dalveter-v129-r3-checklist-fishing-union-20261230`. Сравнение GitHub `compare` с этой базой: 8 файлов, не 672. 672 было сравнением со старым `main`. Автослияние не включалось. PR остаётся draft
- Бюджет: 0 ₽. Платных ключей нет. Публичный сервер не открывался. Запрос к `api.met.no` и GPS пользователя не выполнялись
- Context Mode как плагин Grok Build не поддерживается. Использованы точечное чтение, уже скачанный Gradle-кэш и один последовательный прогон

## Дифф относительно V129
`git diff --name-only 3e323f83569e18f668f9c72a3d86981629e66815...HEAD`

- `FINAL_REPORT_FOR_PETRO.md`
- `app/src/main/java/ru/dikora/app/data/weather/WeatherCompactAdapter.kt`
- `app/src/main/java/ru/dikora/app/data/weather/WeatherGatewayContract.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/WeatherHubScreen.kt`
- `app/src/test/java/ru/dikora/app/data/weather/WeatherCompactAdapterTest.kt`
- `app/src/test/java/ru/dikora/app/data/weather/WeatherGatewayCommitBoundaryTest.kt`
- `app/src/test/java/ru/dikora/app/data/weather/WeatherGatewayHostContractTest.kt`
- `.github/workflows/dalveter-weather-g002.yml`

Это не «только пять погодных файлов и отчёт». Пять погодных файлов и отчёт закрывают экран и шлюз. G002 добавил хостовый контрактный тест и workflow, потому что иначе отмена, смена региона и CI оставались только на словах. Чужие модули в дифф не входят. Проверочный коммит `58b7cf12` в этот дифф не влит.

## Что изменено в эту сессию
- График осадков больше не объявляет максимум `0,1 мм`, если данные меньше. Шкала равна реальному максимуму. Ноль остаётся нулём. Значение `(0, 0,001)` в подписи графика идёт через `weatherSixHourPrecipitationAmount` как `< 0,001`
- Ряд графика один: `precipitationMm`, если таких точек ≥ 2, иначе `precipitationNext6hMm`. Сумма не считается. Пропуск (null, NaN, отрицательное) не заполняется
- `weatherHourlyPrefersTable`: ширина < 340 dp или `fontScale` ≥ 1,5, а также нечисло — таблица. 320 dp и 200% попадают сюда. Экран вызывает эту функцию
- В workflow добавлен комментарий с локальным профилем 4 ГБ. Команда runner не ослаблена: те же флаги V1/NEXT, те же `-I`, timeout 45, без секретов и без сборки пакета

## Контракты
Проверены кодом и прогоном Gradle, не макетом:
- Пустое поле остаётся `null`. Ноль влажности из разбора MET остаётся нулём. Давление без поля не становится 0
- `MetForecastAdapter.decode` не вставляет часы между 12:00Z и 15:00Z. `current` и `daily` из compact-документа не создаются
- `precipitationMm` и `precipitationNext6hMm` остаются разными полями. На неделе подписи «Макс. осадки за 1 ч» и «Макс. осадки за 6 ч», не суточная сумма
- График температуры не соединяет линию через пропущенный индекс или дыру больше трёх базовых шагов
- Москва, `2026-12-29T20:30:00Z` = 23:30 29.12: точка 20:00Z остаётся 29.12, точка 21:30Z уходит на 30.12
- Владивосток, `2026-12-29T21:30:00Z` = 07:30 30.12: точка 13:30Z не входит в семь суток вперёд; 14:00Z и 20:00Z остаются 30.12. Температуры 5 и 6 не смешиваются со вчерашней 4
- Свежий кэш отдаётся без нового запроса (`ValidCache`), в том числе если сеть уже выключена
- `validUntil` в прошлом — не CURRENT. Экран показывает последнее число и текст «не текущая погода», источник не скрывается
- Нет согласия и пустой кэш: `NoConsent`, `fetch` не вызывается
- Смена выбора региона внутри `fetch`: `ChangedLocationPending`, в хранилище ничего не попадает
- `CancellationException` с `fetch` пробрасывается, запись не создаётся
- Долгота ответа 30.3140 вместо 37.6135: `InvalidSchema`, чужие координаты не сохраняются. Допуск адаптера — 0.00011°, не «любой город»
- Сеть выключена и кэша нет: `OfflineWithoutData`, `fetch` не вызывается
- `IOException` с текстом «время ожидания»: `ProviderUnavailable` «Превышено время ожидания ответа.» Прочая ошибка связи: «Не удалось подключиться к погодному сервису.»
- `networkAvailable` по умолчанию `true`. Старые вызовы не меняют поведение. Боевой `fetchForecast` по-прежнему идёт в `NotConfiguredWeatherProvider`, пока провайдер не включён. Этот дифф не добавляет скрытый запрос и не открывает шлюз
- Исключение внутри `transform` хранилище по-прежнему превращает в `Failure` и не пробрасывает. Это старый `SharedPreferencesWeatherStorage`, его не менял. Отмена до записи покрыта тестом шлюза

## Экран
- Карточка «сейчас»: источник (`weather-now-source`), время точки, одна переносимая строка метрик. Блок «Планирование выезда» снят
- Предупреждение, что штормовые сводки этим источником не передаются, оставлено
- Подписи «не текущая погода» и «Ближайший расчёт» не менялись
- При ширине < 340 dp или `fontScale` ≥ 1,5 графики заменяются таблицей `weather-hourly-accessible-table`. Строки часа имеют `heightIn(min = 48.dp)`
- Цвета нового графика: `colorScheme.tertiary` и `surfaceVariant`. Отдельной тёмной темы и ночного скриншота нет. Compose-тест тёмную тему не включает
- Оружейных расчётов в этих файлах нет

## MET — документы, не живой прогноз
Проверено в эту сессию, без вызова Locationforecast:
- https://api.met.no/doc/TermsOfService — ревизия на странице: 2026-11-05, Geir Aalberg. Совпадает с `MetPilotCity.TERMS_REVISION`
- User-Agent, ниже 20 запросов/с, не повторять запрос до `Expires`, `If-Modified-Since`, координаты не точнее 4 знаков, мобильное приложение не обновляется в фоне
- https://api.met.no/doc/License — NLOD 2.0 и Creative Commons 4.0 BY. Указывать источник MET Norway. На проверенных страницах отдельного запрета коммерческого использования нет. Нельзя создавать впечатление, что MET одобряет использование. Иконки Yr — MIT, в этот дифф не входят
- https://creativecommons.org/licenses/by/4.0/
- Доступность провайдера и живой прогноз: **не подтверждались**

## Команды и результаты
Память машины: `MemTotal` 4024312 kB, `SwapTotal` 0.

Первая попытка Gradle с кучей 896m умерла на `:app:compileDebugKotlin`: «ran out of JVM heap space», демон исчез. Это не падение погодного теста. Повтор с одной JVM:

```text
ANDROID_HOME=/opt/android-sdk ./gradlew --no-daemon --no-parallel --max-workers=1 --console=plain \
  -Dorg.gradle.jvmargs="-Xmx2500m -XX:MaxMetaspaceSize=384m -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError -Dfile.encoding=UTF-8" \
  -Pkotlin.compiler.execution.strategy=in-process \
  -PdalveterNativeAi=false -PdalveterReleaseV1=true -PdalveterReleaseNext=true \
  -I gradle/verify-no-packaging.init.gradle -I gradle/arena-tests.init.gradle \
  :app:testDebugUnitTest \
  --tests ru.dikora.app.data.weather.WeatherCompactAdapterTest \
  --tests ru.dikora.app.data.weather.WeatherGatewayHostContractTest \
  --tests ru.dikora.app.data.weather.WeatherGatewayContractTest \
  --tests ru.dikora.app.data.weather.WeatherGatewayCommitBoundaryTest \
  --tests ru.dikora.app.ui.WeatherHubScreenComposeTest
```

`BUILD SUCCESSFUL in 7m 11s`. XML `app/build/test-results/testDebugUnitTest/`:

| Класс | tests | failures | errors | skipped | time |
| --- | ---: | ---: | ---: | ---: | ---: |
| WeatherCompactAdapterTest | 6 | 0 | 0 | 0 | 0.109s |
| WeatherGatewayHostContractTest | 2 | 0 | 0 | 0 | 0.030s |
| WeatherGatewayContractTest | 7 | 0 | 0 | 0 | 0.054s |
| WeatherGatewayCommitBoundaryTest (Robolectric sdk 34) | 6 | 0 | 0 | 0 | 3.434s |
| WeatherHubScreenComposeTest (qualifier sw320dp, fontScale 2.0 в тесте) | 2 | 0 | 0 | 0 | 7.281s |

Итого 23, все OK. Это не весь `testDebugUnitTest` и не прежние 551.

Lint той же кучей, без arena-tests.init, `:app:lintDebug`: `BUILD SUCCESSFUL in 12m 12s`, exit 0. `lint-results-debug.xml`: errors 0, warnings 56, information 32. В файлах этого диффа одно предупреждение, и оно старое: `ModifierParameter` в `WeatherHubScreen.kt:71` (сигнатура с 29.12, коммит `d1e3476f9`). Подпись не переставлял.

Python, отдельно, не Android:

```text
cd research/weather-gemini-v2/gateway
python3 -m unittest test_weather_cache.py test_petro_gateway_boundary.py
Ran 16 tests in 0.644s
OK
```

Шлюз в этих тестах loopback/синтетика. В APK он не входит. Это не живой MET.

Хостовый `kotlinc` 2.0.21 до Gradle (заглушка `WeatherStorage` в `/tmp/hostiface`, не коммит): 8 тестов OK за 0.18s. Его не считать Android-проверкой. Android-результат — таблица XML выше.

## NOT RUN
| Прогон | Результат |
| --- | --- |
| Пять классов выше, Gradle | OK, 23/23 |
| `:app:lintDebug` | OK, 0 errors, 56 warnings |
| Python gateway 16 | OK |
| Остальной `:app:testDebugUnitTest` (не эти пять классов) | **NOT RUN** |
| Полный прежний контур 551 | **NOT RUN** |
| Отдельный прогон night/тёмной темы | **NOT RUN** |
| Живой MET и GPS | не запускались |
| Сборка APK/AAB | не запускалась |

Старые тесты не удалялись, не пропускались флагами и не получали больший timeout.

## CI
Файл `.github/workflows/dalveter-weather-g002.yml`.
- `workflow_dispatch` и `pull_request` только в проверочную ветку, paths — погода, `WeatherHubScreen`, её Compose-тест и сам workflow
- `permissions: contents: read`. Секретов нет. `ubuntu-latest`. `timeout-minutes: 45`
- `-PdalveterNativeAi=false -PdalveterReleaseV1=true -PdalveterReleaseNext=true`
- `-I gradle/verify-no-packaging.init.gradle` и `-I gradle/arena-tests.init.gradle` (`maxParallelForks = 1`, `forkEvery = 32`, `maxHeapSize = 512m`, `ignoreFailures = false`, запрет assemble/bundle/sign)
- `--no-daemon --no-parallel --max-workers=1`
- Те же пять тестовых классов, затем `:app:lintDebug` с `if: always()`. Упавший тест не делает job зелёным
- Куча runner `-Xmx3g` / `-Xmx6g` как в `k2-test-lint.yml`. На 4 ГБ её не запускать. Рабочий локальный профиль — комментарий вверху workflow и команда выше
- Если `ANDROID_HOME` пуст, шаг останавливается и второй SDK не скачивает

## Интеграция
1. Смотреть только https://github.com/turrope13/DALVETER/pull/443. База — проверочная ветка. Не сравнивать с `main` и не мержить
2. Брать дифф от `3e323f83569e18f668f9c72a3d86981629e66815`. Файлов восемь, не шестьсот семьдесят два
3. Не включать живой шлюз и не считать Python или хостовый kotlinc доказательством MET
4. `adaptCompactWeather` и `precipitationChartSeries` ничего не пишут в сеть и в хранилище
5. Прогноз не связывать с оружейными расчётами. Этот дифф их не импортирует
6. Зелёными на этой машине считать только 23 теста пяти классов и lintDebug с 0 errors. Остальной набор — NOT RUN, пока не прогнан workflow или тот же Gradle без ослабления фильтров

## G004-01 — узкий донор графиков
- Ветка донора: `grok/weather-charts-g004`
- База донора: `45c5c3f9e90cc81d82681d95896246576d6af254` (HEAD `grok/weather-quality-g001`, не main)
- PR 443 не мержился и этой правкой не расширялся
- Проверенный CI родителя: https://github.com/turrope13/DALVETER/actions/runs/52751261371 conclusion `success` на SHA `45c5c3f9e90cc81d82681d95896246576d6af254`. Шаги «Weather unit tests (no packaging)» и «lintDebug (no packaging)» оба success. Число тестов из лога CI в этот отчёт не переписывалось
- Причина правки: `InteractiveTemperatureChart` и `InteractivePrecipitationChart` были прямыми детьми `BoxWithConstraints`, поэтому Compose складывал их в одну точку
- Правка: оба графика внутри `Column` с `spacedBy(8.dp)` и тегом `weather-hourly-chart-stack`. Подписи разные: «Температура, °C» и «Осадки за 1 ч, мм» либо «Осадки за следующие 6 ч, мм». Сумма 1 ч и 6 ч не считается
- Семантика температуры: реальные min/max и число точек с температурой, фраза «пропуски не соединяются». Дыра по индексу по-прежнему режется `forecastLineShouldBreak`
- Семантика осадков: истинный максимум. След `(0, 0,001)` — «это не ноль». Отмеренный 0 назван нулём. «Пропуски не заполняются». Подпись не говорит «0,1 мм», если такого значения нет
- Карточка «сейчас», атрибуция, предупреждение штормов, давление и полная дата в этом доноре не менялись и тестом подтверждены как всё ещё видимые. Блок «Планирование выезда» этим коммитом не возвращался и не удалялся повторно: его уже нет на базе `45c5c3f9`
- Шлюз, форматтер ветра и контракт сети этим донором не менялись

Команда, 4 ГБ, одна JVM:

```text
ANDROID_HOME=/opt/android-sdk ./gradlew --no-daemon --no-parallel --max-workers=1 --console=plain \
  -Dorg.gradle.jvmargs="-Xmx2500m -XX:MaxMetaspaceSize=384m -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError -Dfile.encoding=UTF-8" \
  -Pkotlin.compiler.execution.strategy=in-process \
  -PdalveterNativeAi=false -PdalveterReleaseV1=true -PdalveterReleaseNext=true \
  -I gradle/verify-no-packaging.init.gradle -I gradle/arena-tests.init.gradle \
  :app:testDebugUnitTest --tests ru.dikora.app.ui.WeatherHubChartLayoutTest
```

`BUILD SUCCESSFUL in 2m 49s`. XML `TEST-ru.dikora.app.ui.WeatherHubChartLayoutTest.xml`, timestamp `2026-12-30T13:05:37`, tests=4 failures=0 errors=0 time=8.796s:

- `wideDaylightChartsStackWithoutOverlap` OK 8.048s — `w600dp`, `fontScale=1`, `UI_MODE_NIGHT_NO` из `resources.configuration`, не из `LocalDensity`. Низ температуры минимум на 8 dp выше верха осадков, левые и правые края совпадают, ширина ≥ 400 dp
- `wideNightChartsStackWithoutOverlap` OK 0.280s — qualifier `night`, `UI_MODE_NIGHT_YES`, тема `DikoraAppearanceTheme(isSystemInDarkTheme())`. Та же геометрия
- `narrowWidthAnd200PercentFontUseConfigurationTable` OK 0.298s — `w320dp`, `resources.configuration.fontScale=2`. Таблица есть, оба графика отсутствуют
- `wideWidthAt200PercentFontStillUsesConfigurationTable` OK 0.168s — `w600dp` и `fontScale=2` всё ещё таблица

Скриншоты: **NOT RUN**. `captureToImage()` на этой Robolectric-сессии дал `ComposeTimeoutException: Condition still not satisfied after 2000 ms` (файлы `wide-day.NOT_RUN.txt` и `wide-night.NOT_RUN.txt` до удаления вызова). Геометрия от этого не зависит. Физический realme и TalkBack не проверялись.

Lint той же кучей, `:app:lintDebug`: `BUILD SUCCESSFUL in 11m 3s`, exit 0. `lint-results-debug.xml`: errors 0, warnings 56, information 32. Новых предупреждений в графиках нет. Старое `ModifierParameter` на `WeatherHubScreen.kt:71` не трогалось.

Файлы донора относительно `45c5c3f9`:
- `app/src/main/java/ru/dikora/app/ui/screens/WeatherHubScreen.kt`
- `app/src/test/java/ru/dikora/app/ui/WeatherHubChartLayoutTest.kt`
- `.github/workflows/dalveter-weather-g002.yml` — в фильтр добавлен только `WeatherHubChartLayoutTest`
- `FINAL_REPORT_FOR_PETRO.md`, `TEST_RESULTS.json`, `SHA256SUMS`

Интеграция: cherry-pick коммита донора на базу, где уже есть эти два графика. Не мержить всю `grok/weather-quality-g001`, если нужен только столбец графиков. Не считать этот прогон полным релизным тестом.

## Не начато в этой сессии
- G004-02 визуальное качество остальных экранов: NOT STARTED
- G004-03 карта и обзор: NOT STARTED
- G004-04 производительность: NOT STARTED
- G004-05 матрица IMPLEMENTED/VERIFIED по пяти вкладкам и поиск открытых библиотек: NOT STARTED

