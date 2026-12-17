# DALVETER — Android

Нативное Android-приложение на Kotlin и Jetpack Compose для выездов на природу: журнал, места и карты, планирование, снаряжение, безопасность, погода, база знаний, AI и резервное копирование.

## Текущая линия разработки

Смотрите [контрольную точку](research/LATEST_CHECKPOINT.md) и [отчёты по проверенным версиям](research/reports/). Проверенный кандидат исходников [#149, точный SHA `0dd73fe`](https://github.com/turrope13/DALVETER/commit/0dd73fee92e98cdf423521983094a4fe399df6d6): [Android JVM/Lint и независимые host-проверки](https://github.com/turrope13/DALVETER/actions/runs/49943369082) прошли. Android JVM: 1 364 теста прошли, 1 пропущен; Lint без ошибок (134 предупреждения, 32 замечания уровня info). Это кандидат, не опубликованная сборка: прогон без упаковки и не удостоверяет установку, подпись, устройство или готовность к RuStore.

## Что доступно и что пока отдельно

- **Сообщество:** профиль, черновики и подготовка материалов хранятся локально; серверные аккаунты, лента и публикация не подключены. Локальная подготовка не означает отправку.
- **Погода:** можно вести дневник наблюдений и читать имеющиеся локальные данные. Поставщик живого прогноза MET [не подключён в приложении](research/reports/2026-12-17_MET_DORMANT_OPT_IN_DISPATCH_PREFLIGHT_001.md); автономные тесты его внутренней защиты не включают сервис и не подтверждают получение прогноза.
- **Резервные копии:** локальный архив можно создать и проверить. Кнопка восстановления из архива в пользовательском интерфейсе пока отключена; проверенный архив и внутренние тесты не подтверждают готовность публичного восстановления.
- **Локальный AI:** реальный Qwen проверялся отдельно через JNI [на Linux](https://github.com/turrope13/DALVETER/pull/122), не на телефоне. Эта проверка не означает работу модели на Android/ARM64 или её наличие в пакете. [Отдельная попытка на Android 8](https://github.com/turrope13/DALVETER/pull/137) закончилась до подтверждения установки или запуска.
- **Форматы маршрутов:** отдельный [черновик KML](https://github.com/turrope13/DALVETER/pull/144) и его [целевой прогон Android](https://github.com/turrope13/DALVETER/pull/151) не входят в кандидат #149. Они не подтверждают поддержку сохранения KML-маршрутов в этой версии.

Данные старой контрольной версии **016**: [отчёт о передаче](FINAL_DEVELOPMENT_REPORT.md), [состояние архива](DEVELOPMENT_STATE.json), [старые проверки](TEST_REPORT.json) и [старый список задач](REMAINING_TASKS.md). Архивный номер не равен Android versionCode. Эти файлы и снимки `integration/verification/` относятся к указанным архивам, не к текущему кандидату.

## Сборка

См. [инструкции](BUILD_INSTRUCTIONS.md). Используйте локальный Gradle 8.9, JDK 17, Android Platform 35 и для стандартной сборки Build Tools 34.0.0. Не загружайте дистрибутив через обёртку с внешним перенаправлением. Диагностический вариант отключает JNI llama.cpp и предназначен для испытаний. Целевые debug-проверки на Android относятся к отдельным веткам; они не подтверждают установку текущего подписанного ARM64-релиза. Версия с JNI требует проверенной локальной копии llama.cpp, NDK и CMake.

## Структура

- `app/src/main/` — Kotlin, Compose, JNI, манифест, ресурсы и данные базы знаний.
- `app/src/test/`, `app/src/androidTest/` — тесты.
- `app/schemas/` — схемы Room. При изменении базы нужны явная миграция, экспорт схемы и тесты; не использовать destructive fallback.
- `gradle/`, `*.gradle.kts`, `gradlew*` — сборка и каталог зависимостей.
- `scripts/` — контроль нативной сборки и обслуживание каталога знаний/фотографий.
- `.github/workflows/` — действующие проверки GitHub и отдельные лабораторные конфигурации. Проверяйте точный SHA, сценарий и ограничения конкретного прогона.
- `docs/` — выбранные материалы о лицензиях, данных и актуальных критериях проверки. Исторические локальные отчёты сохранены в docs.

## Проверки и права

Результаты актуальных JVM и host-проверок привязаны к SHA в [контрольной точке](research/LATEST_CHECKPOINT.md); TEST_REPORT.json относится к архиву 016. Android-сборка и [ручные проверки](docs/CYCLE_007_DEVICE_ACCEPTANCE.md) остаются обязательными для выпуска.

Сведения об источниках изображений хранятся в `app/src/main/assets/knowledge/photo-credits.json`. См. [лицензирование карт](docs/DIKORA_MAP_DATA_LICENSING.md) и [контракт каталога знаний](docs/KNOWLEDGE_V2_CONTRACT.md). Перед выпуском отдельно проверить условия источников данных и лицензии точных версий зависимостей.

## Автономная локальная разработка DALVETER

Без Android SDK и без сетевых запросов доступны независимые JVM-проверки и аудит каталога: `bash scripts/local/check-jvm.sh` и `bash scripts/local/check-all.sh`. Это не замена проверке полного Android-приложения. Ранний отчёт [DALVETER_LOCAL_060](docs/local-lab-055-060/cycle-report.md) сохранён для истории.

## DALVETER LOCAL LAB

Run `python3 scripts/lab/run.py` from the project directory for independent offline checks. The command produces `lab-results/report.md`, `report.json`, per-check logs, and a catalog review queue. It never invokes Gradle or a network downloader. An offline PASS is not an Android release approval. For a future local Android build, supply all dependencies and vendored llama.cpp; use the CMake option `-DDALVETER_OFFLINE_BUILD=ON` to disallow its upstream fallback.
