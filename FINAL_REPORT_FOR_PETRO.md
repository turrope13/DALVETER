# FINAL_REPORT_FOR_PETRO — grok/weather-quality-g001 (G002)

## База, PR и результат
- База V129 (merge-base с проверочной веткой): `3e323f83569e18f668f9c72a3d86981629e66815`
- Сообщение этого коммита: `V129 R2: exercise checklist conflict from confirmed UI-created fixture`
- В задании эта точка названа V129 R3. SHA совпал. Текст коммита — R2, не R3. Другую точку не подменял
- Проверочная ветка: `integration/dalveter-v129-r3-checklist-fishing-union-20261230`
- Её tip на момент проверки: `58b7cf12f73ddfe1965d1e9651baacb2889b2265`. Эту ветку не двигал и не сливал
- `git merge-base HEAD origin/integration/dalveter-v129-r3-checklist-fishing-union-20261230` = `3e323f83569e18f668f9c72a3d86981629e66815`
- Предыдущий HEAD ветки Grok: `9a19ad2dc60cdeae8d044dd08f5b63050ad7820f`
- Функциональный коммит G002: `71afcdbb27e12508b051d4290b1419901447b97d`
- Первый функциональный коммит ветки: `5a0fe692dacecb24a949e79abc421e9eb4ff67bc`
- Итоговый HEAD — коммит, который записывает этот отчёт (на один коммит новее `71afcdbb`)
- main не менялся. Слияния нет. APK/AAB не собирались
- Черновик: https://github.com/turrope13/DALVETER/pull/443
- База PR переведена с `main` на `integration/dalveter-v129-r3-checklist-fishing-union-20261230`. До перевода GitHub показывал 672 файла (дифф к старому main). После перевода, до G002, было 6 файлов. Автослияние не включалось. PR остаётся draft
- Бюджет: 0 ₽. Платных ключей нет. Публичный сервер не открывался. Запрос прогноза к `api.met.no` и GPS пользователя не выполнялись
- Context Mode как плагин Grok Build не поддерживается. Использованы точечное чтение и уже скачанный Gradle-кэш. Лимиты не обходились

## Дифф относительно V129 / проверочной ветки
`git diff --name-only 3e323f83569e18f668f9c72a3d86981629e66815...HEAD`

- `FINAL_REPORT_FOR_PETRO.md`
- `app/src/main/java/ru/dikora/app/data/weather/WeatherCompactAdapter.kt` (новый)
- `app/src/main/java/ru/dikora/app/data/weather/WeatherGatewayContract.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/WeatherHubScreen.kt`
- `app/src/test/java/ru/dikora/app/data/weather/WeatherCompactAdapterTest.kt` (новый)
- `app/src/test/java/ru/dikora/app/data/weather/WeatherGatewayCommitBoundaryTest.kt`
- `app/src/test/java/ru/dikora/app/data/weather/WeatherGatewayHostContractTest.kt` (новый, G002)
- `.github/workflows/dalveter-weather-g002.yml` (новый, G002)

Это не «только пять файлов»: пять погодных файлов и отчёт уже были после перенацеливания PR. G002 добавил хостовый контрактный тест и минимальный CI, потому что полное Gradle-прохождение на этой машине невозможно. Чужие модули в дифф не входят.

## Контракты, которые проверены кодом
- Пустое поле остаётся `null`. Ноль влажности из разбора MET остаётся нулём. Давление без поля не становится 0
- `MetForecastAdapter.decode` не вставляет часы между 12:00Z и 15:00Z. `current` и `daily` из compact-документа не создаются
- `precipitationMm` (next_1_hours) и `precipitationNext6hMm` (next_6_hours) остаются разными полями. Сумма в модель и на экран не пишется. На неделе подписи «Макс. осадки за 1 ч» и «Макс. осадки за 6 ч», не суточная сумма
- Значение в (0, 0.001) на экране идёт через `weatherSixHourPrecipitationAmount` и печатается как `< 0,001`, а не как `0`
- График температуры не соединяет линию через пропущенный индекс или дыру больше трёх базовых шагов (`forecastLineShouldBreak`). График осадков — столбцы только одного ряда: 1 ч, если таких точек ≥ 2, иначе 6 ч. Смешивания нет
- Москва, `2026-12-29T20:30:00Z` = 23:30 29.12: точка 20:00Z остаётся 29.12, точка 21:30Z уходит на 30.12
- Владивосток, `2026-12-29T21:30:00Z` = 07:30 30.12: точка 13:30Z (ещё 29.12) не входит в семь суток вперёд; 14:00Z и 20:00Z остаются 30.12. Температуры 5 и 6 не смешиваются со вчерашней 4
- Свежий кэш отдаётся без нового запроса (`ValidCache`), в том числе если сеть уже выключена
- `validUntil` в прошлом — не CURRENT. Экран показывает последнее число и текст «не текущая погода», источник не скрывается
- Нет согласия и пустой кэш: `NoConsent`, `fetch` не вызывается, запись пустая
- Смена выбора региона внутри `fetch`: `ChangedLocationPending`, в хранилище ничего не попадает
- `CancellationException` пробрасывается, запись не создаётся
- Долгота ответа 30.3140 вместо 37.6135: `InvalidSchema`, чужие координаты не сохраняются
- Сеть выключена и кэша нет: `OfflineWithoutData`, `fetch` не вызывается
- `IOException` с текстом «время ожидания»: `ProviderUnavailable` «Превышено время ожидания ответа.» Пустой кэш не заполняется. Прочая ошибка связи: «Не удалось подключиться к погодному сервису.»
- Хостовая заглушка хранилища повторяет порядок `transform`, затем `beforeCommit`, затем присваивание. Это не диск и не `SharedPreferencesWeatherStorage`. Порядок реального `updateGuarded` по-прежнему проверяется только `WeatherGatewayCommitBoundaryTest`, а он NOT RUN

## Экран
После этих проверок, без новой темы и без сетевого вызова:
- на карточке «сейчас» есть имя источника (`weather-now-source`), время точки и одна переносимая строка метрик
- предупреждение, что штормовые сводки этим источником не передаются, оставлено
- подписи «не текущая погода» и «Ближайший расчёт» не менялись
- при ширине < 340 dp или `fontScale` ≥ 1.5 графики заменяются таблицей `weather-hourly-accessible-table`. 320 dp и шрифт 200% попадают в этот режим. Тёмная тема идёт существующими цветами Swiss/`colorScheme`, отдельная тема не добавлялась
- строки часа имеют `heightIn(min = 48.dp)`. Цели вкладок 48 dp не трогались
- Оружейных расчётов, скрытого запроса и публичного шлюза в этих файлах нет. Research-шлюз остаётся вне APK

## MET — документы, не живой прогноз
Проверено в эту сессию, без вызова Locationforecast:
- https://api.met.no/doc/TermsOfService — последняя ревизия на странице: 2026-11-05, Geir Aalberg. Совпадает с `MetPilotCity.TERMS_REVISION`
- Опознание через User-Agent. Трафик ниже 20 запросов/с на приложение. Не повторять запрос до `Expires`. Использовать `If-Modified-Since`. Координаты не точнее 4 знаков. Мобильное приложение не должно обновляться в фоне
- https://api.met.no/doc/License — данные названы NLOD 2.0 и Creative Commons 4.0 BY. Указывать источник MET Norway. На проверенных страницах отдельного запрета коммерческого использования нет. Нельзя создавать впечатление, что MET одобряет использование (текст CC BY на странице условий). Иконки Yr на странице лицензии — MIT и в этот дифф не входят
- https://api.met.no/weatherapi/locationforecast/2.0/documentation — HTTP 200, только страница документации
- https://creativecommons.org/licenses/by/4.0/
- Доступность провайдера и живой прогноз: **не подтверждались**. Принятие условий владельцем этого не доказывает

## Команды и результаты этой сессии
Хост, не Gradle. `kotlinc` 2.0.21, JUnit 4.13.2. В компиляцию не входил Android-класс `SharedPreferencesWeatherStorage`: интерфейс для хоста взят отдельной незакоммиченной копией в `/tmp/hostiface`, потому что боевой `WeatherStorage.kt` тянет Android и барьер восстановления. Тест в репозитории реализует настоящий интерфейс и на CI компилируется вместе с боевым файлом.

```text
JUnit version 4.13.2
.......
Time: 0.154
OK (7 tests)
```

Состав 7, не «3 JVM-теста и поэтому Android зелёный»:
- `WeatherCompactAdapterTest` — 5 тестов (свежие null, отказы без чисел, ветер, дырки MET и чужие координаты, граница суток Москва/Владивосток, разрыв линии графика)
- `WeatherGatewayHostContractTest` — 2 теста (отзыв согласия, смена региона, отмена, чужая долгота, офлайн, таймаут, свежий кэш без повторного запроса)

```text
cd research/weather-gemini-v2/gateway
python3 -m unittest test_weather_cache.py test_petro_gateway_boundary.py
Ran 16 tests in 0.680s
OK
```

Шлюз в этих тестах loopback/синтетика. В APK он не входит. Это не живой MET.

Память этой машины в сессии: `MemTotal` 4024312 kB, `SwapTotal` 0.

Повторный полный `:app:compileDebugKotlin` не запускался. Сохранённый лог прошлого прогона на этой же машине, `/tmp/gradle-compile.log`: задача упала за 13m 49s. Наружу это `Couldn't transform method node: PlannerScreen`, причина `Caused by: java.lang.OutOfMemoryError: Java heap space` в JVM-бэкенде Kotlin. Это не ошибка компиляции погодных файлов. Более широкий heap в том прогоне процесс не пережил. На 4 ГБ без swap полный прогон снова не запускался.

## NOT RUN
Это не полная проверка Android. Не выдавать 7 хостовых тестов за неё.

| Прогон | Результат |
| --- | --- |
| Хост JUnit, 7 тестов выше | OK, 0.154 s |
| Python gateway 16 тестов | OK, 0.680 s |
| `:app:testDebugUnitTest` | **NOT RUN** |
| `WeatherGatewayContractTest` (старый, тянет `WeatherScreen.kt`) | **NOT RUN** |
| `WeatherGatewayCommitBoundaryTest` (Robolectric) | **NOT RUN** |
| `WeatherHubScreenComposeTest` (200%, 320 dp, тёмная тема, 48 dp) | **NOT RUN** |
| `:app:lintDebug` | **NOT RUN** |
| Robolectric целиком | **NOT RUN** |
| Сборка APK/AAB | не запускалась |

Старые тесты не удалялись, не пропускались флагами и не получали больший timeout.

## CI, который должен закрыть NOT RUN
Файл `.github/workflows/dalveter-weather-g002.yml`.
- `workflow_dispatch` и `pull_request` только в проверочную ветку, paths — погода, `WeatherHubScreen`, её Compose-тест и сам workflow
- `permissions: contents: read`. Секретов нет. Платного runner нет. `ubuntu-latest`. `timeout-minutes: 45` (потолок сфокусированных workflow, не 120 из `k2-test-lint.yml`)
- Флаги как в уже существующих профилях: `-PdalveterNativeAi=false -PdalveterReleaseV1=true -PdalveterReleaseNext=true`
- `-I gradle/verify-no-packaging.init.gradle` и `-I gradle/arena-tests.init.gradle` (`maxParallelForks = 1`, `forkEvery = 32`, `maxHeapSize = 512m`, `ignoreFailures = false`, запрет assemble/bundle/sign)
- `--no-daemon --no-parallel --max-workers=1`
- Тесты только перечисленные пять классов, включая Compose UI hub
- Затем `:app:lintDebug` с `if: always()`. `ignoreFailures` не добавлялся. Упавший тест не делает lint успешным завершением job
- `-Xmx3g` / `-Xmx6g` скопированы из `k2-test-lint.yml` для runner GitHub. На этой машине с 4 ГБ их запускать нельзя
- Если на runner нет `ANDROID_HOME`, шаг останавливается. Второй SDK workflow не скачивает. Это то же предусловие, что у `k2-test-lint.yml`

## Интеграция
1. Смотреть только https://github.com/turrope13/DALVETER/pull/443. База уже проверочная ветка. Не сравнивать с `main` и не мержить
2. Брать дифф от `3e323f83569e18f668f9c72a3d86981629e66815`, не от старого main
3. Не включать живой шлюз и не считать хостовый прогон доказательством MET. `networkAvailable` по умолчанию `true`, чтобы старые вызовы не меняли поведение; офлайн проверяется явным `{ false }`
4. `adaptCompactWeather` ничего не пишет в сеть и в хранилище
5. Прогноз не связывать с оружейными расчётами. Этот дифф их не импортирует
6. Зелёным считать только прогон workflow G002 или эквивалентный Gradle с теми же флагами и без ослабления тестов. До этого Robolectric, Compose UI и Lint остаются NOT RUN
