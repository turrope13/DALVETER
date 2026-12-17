# DALVETER · Android

Офлайн-приложение для выездов на природу: карты и маршруты, дневник, погода, планировщик, снаряжение, безопасность, справочник и локальный ИИ. Kotlin / Jetpack Compose.

## Где что находится

| Нужно | Путь |
| --- | --- |
| Исходники, манифест, ресурсы, база знаний и нативный код | [`app/src/main/`](app/src/main/) |
| JVM/Robolectric и проверки Android | [`app/src/test/`](app/src/test/), [`app/src/androidTest/`](app/src/androidTest/) |
| Схемы Room и история изменений хранения | [`app/schemas/`](app/schemas/), [отчёт о миграциях](DATA_MIGRATION_REPORT.md) |
| Gradle, версии зависимостей и условия сборки | [`gradle/`](gradle/), [инструкция](BUILD_INSTRUCTIONS.md) |
| Офлайн-проверки и действующие конфигурации CI | [`scripts/`](scripts/), [`.github/workflows/`](.github/workflows/) |
| Документация, лицензии и происхождение исходников | [`docs/`](docs/), [отчёт о лицензиях](LICENSES_REPORT.md), [реестр](research/SOURCE_REGISTRY.json) |
| Текущее состояние, история и откат | [Контрольная точка](research/LATEST_CHECKPOINT.md), [отчёты](research/reports/), [карта репозитория](development/REPOSITORY_LAYOUT.md) |
| Наработки из отдельных веток и прежние отчёты | [Точка остановки](research/PAUSED_HANDOFF.md) |

## Как проверить исходники

- Android/JVM: JDK 17, Gradle 8.9, Android SDK 35. Без создания пакета: `./gradlew -PdalveterNativeAi=false -I gradle/verify-no-packaging.init.gradle :app:testDebugUnitTest :app:lintDebug`.
- Независимые офлайн-проверки без Android SDK: `bash scripts/local/check-jvm.sh`. Список и ограничения расширенного набора: [`scripts/local/check-all.sh`](scripts/local/check-all.sh).
- [Правила разработки](AGENTS.md) и [статус готовности](research/LATEST_CHECKPOINT.md). Пройденный JVM-тест не заменяет проверку на телефоне, сборку или готовность к RuStore. APK/AAB до отдельной команды не создавать.

## Архив

[Снимок до очистки](https://github.com/turrope13/DALVETER/tree/25512a442b3cadb751f0ce8e9b9758679f9603c0) сохранён в GitHub; [перечень убранных из рабочей ветки файлов](research/ARCHIVE_FILE_INDEX.tsv) содержит исходные пути и Git-хеши. Галерея скриншотов и параллельные черновики тоже сохранены отдельно.
