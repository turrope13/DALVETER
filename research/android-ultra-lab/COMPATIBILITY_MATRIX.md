# COMPATIBILITY MATRIX — 2026-12-21

Матрица совместимости проверенных версий. «Проверено» = фактический запуск,
а не предположение по документации.

## Ядро toolchain

| Компонент | Версия | Требует | Совместимо с | Проверено |
|-----------|--------|---------|--------------|-----------|
| JDK | 17.0.9 (Temurin) | linux x86_64 | kotlinc 2.0.21, AGP 8.7 (min 17), Gradle 8.9 (17–21) | ✅ java -version, все check-* |
| kotlinc | 2.0.21 | JDK 17 | проект kotlin=2.0.21 (точное совпадение), -jvm-target 17 | ✅ check-jvm.sh 131/0 |
| Gradle | 8.9 | JDK 17 | AGP 8.7.3 (min Gradle 8.9) | ✅ в CI (wrapper + sha256) |
| AGP | 8.7.3 | JDK 17, Gradle 8.9, SDK 35 | compileSdk 35, KSP 2.0.21-1.0.28 | ⏳ CI (сборка) |
| Kotlin | 2.0.21 | — | KSP 2.0.21-1.0.28, Compose compiler plugin (Kotlin 2.0 built-in) | ✅ локально / ⏳ CI |
| KSP | 2.0.21-1.0.28 | — | Room 2.6.1 | ⏳ CI (был сбой резолва в ран1 — зеркало добавлено) |
| compileSdk / targetSdk | 35 | build-tools 35.0.0 | minSdk 26 | ⏳ CI |
| NDK | 26.3.11579264 | CMake 3.22.1 | abiFilters arm64-v8a, C++17 | ⏳ CI |
| Compose BOM | 2024.12.01 | Kotlin 2.0 | activity 1.9.3 | ⏳ CI |
| Robolectric | 4.14.1 | JVM, android-all-instrumented | unitTests.includeAndroidResources | ⏳ CI |

## Локальный контур vs облачный контур

| Возможность | Локально (песочница) | GitHub Actions |
|-------------|----------------------|----------------|
| Компиляция Kotlin | ✅ kotlinc | ✅ |
| JVM-тесты (check-*) | ✅ 100+ наборов | ➖ (дублирование) |
| Gradle-сборка AGP | ❌ сеть (Google Maven) | ✅ |
| Unit-тесты JUnit/Robolectric | ❌ (нет SDK/Gradle) | ✅ |
| Android Lint | ❌ | ✅ |
| Debug APK / AAB | ❌ | ✅ (artifacts) |
| Аудит APK (androguard) | ❌ (нет APK) | ✅ |
| Секреты/статанализ | ⚠️ частично (grep) | ✅ gitleaks + Semgrep |
| Эмулятор / инструментальные | ❌ нет KVM/SDK | ✅ KVM на раннерах (джоб) |
| Android Studio / IDE | ❌ GUI+CDN | ⚠️ редактирование через веб IDE не установлено |
| apt / Docker | ❌ сеть | ✅ (но не используется) |

## Известные несовместимости и риски

1. **kotlinc без env.sh**: пакет npm не создаёт симлинк `kotlinc` (bin-поле
   содержит только kotlinc-js) → скрипт bootstrap создаёт симлинки в
   `$ULTRA_LAB_HOME/bin`; без `source env.sh` проверка версии падает.
2. **jdk4py не содержит javac**: для .java файлов (FieldPlusCodeChecks.java)
   javac недоступен — наборы, использующие javac, не запускались в этом цикле
   (проверить при следующем цикле; kotlinc .kt-наборы покрывают основной gate).
3. **KSP-резолв в CI (ран 1)**: маркер плагина не найден при первом запуске
   (версия существует в Maven Central — подтверждено поиском); добавлено
   fallback-зеркало Google CDN (commit 6cf1fe0). Статус рана 2: см. TEST_RESULTS.
4. **Релизы GitHub недоступны локально** → любые Go/бинарные тулзы ставить
   только в CI.
5. **Robolectric ≠ устройство**: результаты JVM-симуляции не выдаются за
   испытания на Android (правило проекта сохранено).
