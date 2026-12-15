# DALVETER — Android

Нативное Android-приложение на Kotlin и Jetpack Compose для выездов на природу: журнал, места и карты, планирование, снаряжение, безопасность, погода, база знаний, AI и резервное копирование.

## Продолжение работы с контрольной версии 016

Начните с [отчёта о передаче](FINAL_DEVELOPMENT_REPORT.md), [текущего состояния](DEVELOPMENT_STATE.json), [проверок](TEST_REPORT.json) и [оставшихся задач](REMAINING_TASKS.md). Номер архива отличается от Android versionCode. Последующие архивы начинайте с 017. Снимки предыдущих версий в integration/verification относятся только к указанному номеру.

## Продолжение работы с контрольной версии 016

Начните с [отчёта о передаче](FINAL_DEVELOPMENT_REPORT.md), [текущего состояния](DEVELOPMENT_STATE.json), [проверок](TEST_REPORT.json) и [оставшихся задач](REMAINING_TASKS.md). Номер архива отличается от Android versionCode. Последующие архивы начинайте с 017. Снимки предыдущих версий в integration/verification относятся только к указанному номеру.

## Сборка

См. [инструкции](BUILD_INSTRUCTIONS.md). Используйте локальный Gradle 8.9, JDK 17, Android Platform 35 и для стандартной сборки Build Tools 34.0.0. Не загружайте дистрибутив через обёртку с внешним перенаправлением. Диагностический вариант отключает JNI llama.cpp и предназначен для испытаний. Установка на Android ещё не подтверждена. Версия с JNI требует проверенной локальной копии llama.cpp, NDK и CMake.

## Структура

- `app/src/main/` — Kotlin, Compose, JNI, манифест, ресурсы и данные базы знаний.
- `app/src/test/`, `app/src/androidTest/` — тесты.
- `app/schemas/` — схемы Room. При изменении базы нужны явная миграция, экспорт схемы и тесты; не использовать destructive fallback.
- `gradle/`, `*.gradle.kts`, `gradlew*` — сборка и каталог зависимостей.
- `scripts/` — контроль нативной сборки и обслуживание каталога знаний/фотографий.
- `.github/workflows/` — исторические конфигурации, сохранённые в исходниках; не используются при локальной разработке.
- `docs/` — выбранные материалы о лицензиях, данных и актуальных критериях проверки. Исторические локальные отчёты сохранены в docs.

## Проверки и права

Результаты автономных проверок и JUnit приведены раздельно в TEST_REPORT.json. Android-сборка и [ручные проверки](docs/CYCLE_007_DEVICE_ACCEPTANCE.md) остаются обязательными для выпуска.

Сведения об источниках изображений хранятся в `app/src/main/assets/knowledge/photo-credits.json`. См. [лицензирование карт](docs/DIKORA_MAP_DATA_LICENSING.md) и [контракт каталога знаний](docs/KNOWLEDGE_V2_CONTRACT.md). Перед выпуском отдельно проверить условия источников данных и лицензии точных версий зависимостей.

## Автономная локальная разработка DALVETER

Без Android SDK и без сетевых запросов доступны независимые JVM-проверки и аудит каталога: `bash scripts/local/check-jvm.sh` и `bash scripts/local/check-all.sh`. Это не замена проверке полного Android-приложения. Ранний отчёт [DALVETER_LOCAL_060](docs/local-lab-055-060/cycle-report.md) сохранён для истории.

## DALVETER LOCAL LAB

Run `python3 scripts/lab/run.py` from the project directory for independent offline checks. The command produces `lab-results/report.md`, `report.json`, per-check logs, and a catalog review queue. It never invokes Gradle or a network downloader. An offline PASS is not an Android release approval. For a future local Android build, supply all dependencies and vendored llama.cpp; use the CMake option `-DDALVETER_OFFLINE_BUILD=ON` to disallow its upstream fallback.
