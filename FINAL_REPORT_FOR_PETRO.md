# FINAL_REPORT_FOR_PETRO — grok/weather-quality-g001

## База и результат
- База: `3e323f83569e18f668f9c72a3d86981629e66815`
- Сообщение базы: `V129 R2: exercise checklist conflict from confirmed UI-created fixture` (в задании указано V129 R3; SHA совпал, сообщение коммита — R2)
- Функциональный коммит: `5a0fe692dacecb24a949e79abc421e9eb4ff67bc`
- Итоговый HEAD ветки — коммит, который фиксирует эту строку (см. черновик PR)
- main и чужие интеграционные ветки не менялись
- Слияние не выполнялось. APK не собирался
- Бюджет: 0 ₽. Платные ключи не подключались. Публичный сервер не открывался. Запрос к `api.met.no` не выполнялся
- Context Mode как плагин Grok Build официально не поддерживается. Использованы локальный индекс-подход (точечное чтение) и Gradle-кэш зависимостей. Лимиты не обходились

## Что уже работало на базе
- Локальный разбор MET compact: температура, ощущаемая, ветер/порывы/направление, влажность, давление, облачность, осадки 1 ч и отдельно 6 ч. Пустые поля остаются `null`, тип осадков не выдумывается (`MetForecastAdapter`)
- Конверт шлюза schemaVersion 2, привязка к 83 опорным городам, IANA, атрибуция, отказ чужого региона/координат (`WeatherGatewayDecoder`)
- Кэш, свежесть, согласие, отзыв согласия до записи, смена региона A→B, 429/503, устаревание без подмены «сейчас» (`WeatherGatewayRepositoryBridge`, `WeatherUiState`)
- Экран Weather Hub: сейчас / часы / неделя / места / дневник, график температуры, 48 dp, 200% шрифт, 320 dp
- Провайдер приложения по умолчанию не ходит в сеть. Шлюз research остаётся loopback и выключен

## Чего не хватало и что добавлено
- Компактный локальный адаптер `adaptCompactWeather`: текущая точка (только шаг модели, не датчик), почасовой ряд и 7 суток. Нет интерполяции и чужого региона
- Ветер читается как «м/с · откуда N° (румб) · порывы», отсутствующая часть не заменяется нулём
- Неделя показывает ветер, влажность и давление только если они есть в точках
- График осадков: отдельно 1 ч, если точек ≥ 2, иначе 6 ч. Не строится при одном значении и при 200%/узком экране (остаётся таблица)
- Текст «сейчас» сокращён до одной строки метрик. Источник и время по-прежнему в плашке. Оставлено предупреждение, что штормовые сводки этим источником не передаются
- Отказы, без подстановки чисел:
  - таймаут (`IOException` с «время ожидания») → `ProviderUnavailable` с отдельным текстом, если кэша нет
  - прочая ошибка связи → прежний текст «Не удалось подключиться…»
  - сеть выключена (`networkAvailable = false`) → запрос не вызывается; пустой кэш = `OfflineWithoutData`, годный кэш = `StaleOffline`
  - пустой кэш / чужое место / неподтверждённое время → чисел нет

## Файлы
- `app/src/main/java/ru/dikora/app/data/weather/WeatherCompactAdapter.kt` (новый)
- `app/src/main/java/ru/dikora/app/data/weather/WeatherGatewayContract.kt`
- `app/src/main/java/ru/dikora/app/ui/screens/WeatherHubScreen.kt`
- `app/src/test/java/ru/dikora/app/data/weather/WeatherCompactAdapterTest.kt` (новый)
- `app/src/test/java/ru/dikora/app/data/weather/WeatherGatewayCommitBoundaryTest.kt`
- `FINAL_REPORT_FOR_PETRO.md`

## Источник MET (документация, не живой прогноз)
Проверена страница https://api.met.no/doc/TermsOfService , последняя ревизия на странице: 2026-11-05 (совпадает с `MetPilotCity.TERMS_REVISION`).
- Данные open data, атрибуция CC BY 4.0: https://creativecommons.org/licenses/by/4.0/
- Коммерческое использование прямо не запрещено. Нельзя выдавать сервис за Yr/NRK/MET Norway и использовать знак Yr
- API-ключа нет. Обязателен опознаваемый User-Agent (приложение и контакт)
- Кэш обязателен: не повторять запрос до `Expires`, использовать `If-Modified-Since`
- Координаты не точнее 4 знаков. Суммарно не выше 20 запросов/с на приложение без отдельного соглашения
- Locationforecast 2.0 compact: https://api.met.no/weatherapi/locationforecast/2.0/documentation
- Доступность самого провайдера с этой машины: **не проверялась**. Принятие условий владельцем это не подтверждает

## Тесты
| Прогон | Результат |
| --- | --- |
| `python3 -m unittest` `research/weather-gemini-v2/gateway` `test_weather_cache.py` + `test_petro_gateway_boundary.py` | **16/16 OK**, loopback/синтетика, без MET |
| `WeatherCompactAdapterTest` (3 теста) | **OK**. Собрано `kotlinc` 2.0.21 только из чистых JVM-файлов погоды и запущено `org.junit.runner.JUnitCore`. Это не Gradle |
| `:app:testDebugUnitTest` (адаптер, контракт шлюза, commit-boundary, `WeatherHubScreenComposeTest`) | **NOT RUN** |
| Robolectric целиком | **NOT RUN** |
| Compose UI целиком | **NOT RUN** |
| Lint | **NOT RUN** |

Причина NOT RUN: `:app:compileDebugKotlin` на этой машине (около 4 ГБ RAM, без swap) падает `OutOfMemoryError: Java heap space` при JVM-бэкенде, в том числе на `PlannerScreen`, уже при `-Xmx1900m`. При `-Xmx2600m` процесс Gradle был убит. Ошибки компиляции изменённых погодных файлов в логе нет. Старые тесты не ослаблялись и не удалялись.

Повтор для Петро, на машине CI:

```bash
./gradlew :app:testDebugUnitTest \
  --tests ru.dikora.app.data.weather.WeatherCompactAdapterTest \
  --tests ru.dikora.app.data.weather.WeatherGatewayContractTest \
  --tests ru.dikora.app.data.weather.WeatherGatewayCommitBoundaryTest \
  --tests ru.dikora.app.ui.WeatherHubScreenComposeTest
./gradlew :app:lintDebug
```

## Выборочная интеграция
1. Брать только эту ветку, не main.
2. Не включать шлюз и не ставить `networkAvailable` в true в проде, пока нет отдельного решения о живом MET.
3. `refreshRegion(..., networkAvailable = { true })` сохраняет прежнее поведение для текущих вызовов.
4. Новый адаптер ничего не пишет в сеть и не в хранилище. Его можно вызывать только для уже проверенного `WeatherForecast`.
5. Не связывать прогноз с оружейными расчётами: этот набор файлов их не импортирует.
6. После зелёного CI можно вливать отдельно от чужих веток.
