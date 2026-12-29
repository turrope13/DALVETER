# DALVETER Weather Gateway (MET Norway Locationforecast 2.0)

Отдельный серверный проект погодного шлюза DALVETER (бюджет 0 ₽). **Не встраивается в Android APK** и **не открывает публичный слушатель по умолчанию**.

## Происхождение донорских файлов
- `weather_cache.py`: основан на донорском `SEPARATE_UNMERGED_DONOR/weather_cache.py` (git blob `9f4347c4a5386b08117efa3a46782e26aa4731ee`). Сохранены: allowlist 83 опорных городов, SQLite-резервация >= 3 ч, глобальный лимит >= 1 с, условный `If-Modified-Since` / `304`, строгий JSON, защита редиректов, запрет логов IP. Добавлены: потокобезопасное подавление дублей (singleflight), `ThreadingHTTPServer`, `schemaVersion=2` с `sourceTime`/`receivedAt`/`expiresAt`/`timezone`/`locationLabel`, валидация `next_1_hours`/`next_6_hours`/`symbol_code`, маршрут `/v1/health`, WAL-режим SQLite.
- `centers.json`: основан на `SEPARATE_UNMERGED_DONOR/centers.json` (git blob `502b1edf306bc7253db08672746fbb5d1c73988f`), координаты 83 опорных городов сохранены 1-в-1, добавлены проверенные IANA-часовые пояса `tz`.
- `test_weather_cache.py`: расширен с 8 до 12 модульных и loopback-HTTP тестов.

## Запуск офлайн-тестов (без сети и без запросов к MET)
```bash
python3 -m unittest -v test_weather_cache.py
```

## Локальный запуск (только loopback 127.0.0.1)
Запуск заблокирован по умолчанию, пока оператор явно не подтвердит условия MET и путь к постоянной БД SQLite:
```bash
export DALVETER_MET_OWNER_ACCEPTED=1
export DALVETER_MET_CACHE_PATH=/var/lib/dalveter/weather_cache.sqlite3
export DALVETER_MET_PORT=8769
python3 weather_cache.py
```

## Публичное размещение (НЕ включено по умолчанию)
Для внешней доступности шлюз должен оставаться привязанным к `127.0.0.1:8769` за reverse proxy (Caddy/Nginx) с:
- обязательным TLS 1.2+/1.3 (valid certificate, без HTTP downgrade);
- rate limiting на уровне прокси (например, `limit_req_zone` по IP без сохранения IP в логах приложения);
- запретом любых маршрутов кроме `GET /v1/weather` и `GET /v1/health`.
