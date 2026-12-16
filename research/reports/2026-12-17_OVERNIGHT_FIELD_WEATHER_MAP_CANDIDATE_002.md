# DALVETER — сводный кандидат 002: погодный кэш и край офлайн-карты

Ветка `validation/overnight-field-weather-map-20261217`, точная база `7edf2dbfca8f25fc80c576a3effe737e284844fa` ([#68](https://github.com/turrope13/DALVETER/pull/68)). Проверенная кодовая база `dfe536331b2368de9c7a066a1d7b27190b99e9a0`; сравнение подтверждает, что от неё до непосредственной базы менялись только LATEST_CHECKPOINT и прошлый сводный отчёт.

- [#70](https://github.com/turrope13/DALVETER/pull/70) `1e3e3802dade3f7e33d265cf50aa4c8c04d389e2`: сохраняет последний корректный прогноз на ошибке обновления, отказе записи и при недоступном источнике, различает возраст прогноза и исход обновления. [Исходный отчёт](2026-12-17_WEATHER_CACHE_FALLBACK_001.md), [отдельные 36/36](https://github.com/turrope13/DALVETER/actions/runs/49912712054).
- [#73](https://github.com/turrope13/DALVETER/pull/73) `63f9013a7c52590409dccd78c15743337cc55293`: только два Compose-теста и отчёт поверх #70; временный workflow не перенесён. [Исходный отчёт](2026-12-17_WEATHER_FALLBACK_COMPOSE_001.md), [отдельные 2/2](https://github.com/turrope13/DALVETER/actions/runs/49913895271).
- [#74](https://github.com/turrope13/DALVETER/pull/74) `2cc6fb360e7f993427c53179b081b140c046653d`: офлайн-камера и размещение/нажатие на кластер используют знак ±180°, соответствующий границе Mapsforge. Поля координат и форматы хранения не меняются. [Исходный отчёт](2026-12-17_MAPSFORGE_DATELINE_SAVED_POINTS.md), [отдельные 135/135](https://github.com/turrope13/DALVETER/actions/runs/49914993967).

## Происхождение состава
Сравнены merge base и Git blobs рабочей базы. Все шесть изменённых путей совпадали с родительскими blobs до переноса; пять новых отсутствовали. В #73 дополнительно проверены все четыре app/test файла #70, от которых зависят Compose-сценарии: они идентичны. Никаких временных workflow источников, #69/#72 AI harness, #71 SAF harness или ещё не принятых #75 сценариев в кандидате. Два существующих workflow меняются только добавлением имени этой ветки в фильтр push.

| PR | Путь | Родительский blob | Перенесённый blob |
|---|---|---|---|
| #70 | `app/src/main/java/ru/dikora/app/data/weather/WeatherModels.kt` | `356dce8d417e0a9efe72e7055fbdf6325f816628` | `22ea2e9823f30c8155a4b87ec364bede52dd0e0b` |
| #70 | `app/src/main/java/ru/dikora/app/data/weather/WeatherRepository.kt` | `864030b3f0ef166a8de0aa52527911d22f7c5983` | `1866d6f549c22d66232cc9f20627c0c8ccfe4d7b` |
| #70 | `app/src/main/java/ru/dikora/app/ui/screens/WeatherScreen.kt` | `4b3a6b753c87b9621e6e4db814c4fddf8434fb11` | `51a7565eca7ace2a69bb7c47719ed481c1df83dd` |
| #70 | `app/src/test/java/ru/dikora/app/data/weather/WeatherDataIntegrityTest.kt` | `83d519603b1ca4a5899cf96fbca4824c0f45c777` | `f93cb04fa2e89f3ce474919ead001d59546fbb60` |
| #70 | `research/reports/2026-12-17_WEATHER_CACHE_FALLBACK_001.md` | `absent` | `3695110ec8bb664c8791d3a9e5c5177258503f10` |
| #73 | `app/src/test/java/ru/dikora/app/ui/WeatherForecastFallbackUiTest.kt` | `absent` | `dbfe1ba21b0157ef8d56b673ab8af782523ad6a7` |
| #73 | `research/reports/2026-12-17_WEATHER_FALLBACK_COMPOSE_001.md` | `absent` | `0080a144654dc121fb48c689519d35ac5380e600` |
| #74 | `app/src/main/java/ru/dikora/app/data/map/OfflineMapCoverage.kt` | `f47629bedbda6e3cc3e3661972f9b34b0260da0b` | `6b0e6b3e81d3033b19b66df98e70ca8a7ca76ebb` |
| #74 | `app/src/main/java/ru/dikora/app/ui/map/MapsforgeMapProvider.kt` | `82e8fcdc868699a0086739cdccbb1e0242b19b34` | `a3857d9e5984ca9cc8313faf3af30b25de7b5cf4` |
| #74 | `app/src/test/java/ru/dikora/app/ui/map/OfflineDatelineRendererTest.kt` | `absent` | `90227ac70e60eab4866b24409187ad983f014850` |
| #74 | `research/reports/2026-12-17_MAPSFORGE_DATELINE_SAVED_POINTS.md` | `absent` | `6f64a369bb81457a6ee4d90c790a1abe589cf5af` |

## Проверки
- Exact SHA `213e3e894cf81e69521a4df3122151d115893dc3` **PASS**: [Android JVM/Robolectric + Lint](https://github.com/turrope13/DALVETER/actions/runs/49916062614/job/153841943242) — 1 295 PASS, 1 пропуск (`RealQwenInferenceTest`, реальная модель не была в CI), 0 FAIL; Lint 134 warnings + 32 informational, 0 error/fatal. [XML и граф](https://github.com/turrope13/DALVETER/actions/runs/49916062614/artifacts/17054217321) проверены, бинарников в ZIP нет.
- [Host/lab/provenance](https://github.com/turrope13/DALVETER/actions/runs/49916062614/job/153841942735) **PASS**; [нативная ARM64 проверка](https://github.com/turrope13/DALVETER/actions/runs/49916062440/job/153841941083) **PASS**: pinned llama.cpp, ELF/JNI и выравнивание 16 KB, ни одного загруженного артефакта. Это сборочная проверка, не исполнение JNI на ARM64 или реальных Qwen-весов.
- Source-only workflow проверяет граф без package/assemble/install и сохраняет только XML и текстовый граф. Native использует прежний debug APK только внутри runner для ELF/JNI/16 KB, файл не выгружается. Устройство, реальная Qwen, release signing, APK для выпуска, публикация: **NOT_RUN**. Платных ресурсов, погодной сети, карт или реальных координат для тестов нет.
- Откат: не переносить кандидатный коммит; если перенос состоялся, отменить его целиком. База и ветки авторов не меняются. Драфт не сливать автоматически.
