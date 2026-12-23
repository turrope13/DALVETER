# DEPENDENCY COMPATIBILITY MATRIX (ЭТАП007 §11)

Обновлено: 2026-12-23. Источник истины: `gradle/libs.versions.toml`, `app/build.gradle.kts`,
`gradle/wrapper/gradle-wrapper.properties`, CI-квитанции. Любое обновление — только в
экспериментальной ветке с полным циклом compile/tests/lint/migrations/compat/security.

## Текущий согласованный набор (CI: 54db82b51+ / 2161 tests, lint 0/33)

| Компонент | Версия | Совместимость | Замечание |
|---|---|---|---|
| Gradle | 8.9 | ✓ требование AGP 8.7 | wrapper |
| AGP | 8.7.3 | ✓ Gradle 8.9, compileSdk 35 | lint: AGP 9.5.3 существует → **NO** (major) |
| Kotlin | 2.0.21 | ✓ KSP-цепочка согласована | не поднимать в одиночку |
| KSP | 2.0.21-1.0.28 | ✓ ровно под Kotlin 2.0.21 | **блокирует Room 2.8.x** |
| Compose BOM | 2024.12.01 | ✓ Kotlin 2.0.21 | кандидат 2026.12.00 = **HIGH-RISK, эксп. ветка** |
| activity-compose | 1.9.3 | ✓ | следующий кандидат **1.13.1** (низкий риск, отдельный блок) |
| Room | 2.6.1 | ✓ Kotlin 2.0/KSP 1.0.28 | **2.8.5 = FAILURE (KSP) — НЕ повторять** без kotlin+ksp цепочки |
| Robolectric | 4.16.1 | ✓ sdk=34 в тестах, SDK 35 в проекте | |
| androidx.test core | 1.7.0 | ✓ | обновлён ЭТАП005, проверен |
| JUnit | 4.13.2 | ✓ | |
| compileSdk / targetSdk | 35 | ✓ AGP 8.7 | targetSdk 36 = PLANNED (research отдельно) |
| minSdk | 26 | ✓ | |
| NDK | 26.3.11579264 | ✓ только при dalveterNativeAi=true | проверен native CI (16KB zipalign ✓) |
| CMake | 3.22.1 | ✓ | |
| JDK (CI) | 17 (temurin) | ✓ | локально: zulu 17.0.21.1 |

## Правила (§11)
1. Не обновлять всё одновременно в стабильной ветке; по одному кандидату за цикл.
2. Для каждого: реальная необходимость → совместимость → безопасность → производительность → миграции → компиляция → тестирование.
3. Room 2.8.5: причиной отказа KSP (kotlin 2.0.21 + ksp 1.0.28 устарели для room 2.8.x) — повтор только с синхронным подъёмом kotlin+ksp в эксп. ветке.
4. 33 предупреждения lint разобрать (GradleDependency 15, UsableSpace 11 ACCEPTED, AGP 3, VectorRaster/VectorPath 2, OldTargetApi 1, ChromeOsAbiSupport 1), но это НЕ показатель готовности.
5. Экспериментальная ветка: `exp/dep-*`, не мержить без полного цикла.

## Очередь кандидатов (по приоритету)
1. `activity-compose 1.13.1` — низкий риск (patch/minor androidx).
2. `targetSdk 36` — PLANNED, требует анализа поведенческих изменений.
3. `compose-bom 2026.12.00` — HIGH-RISK (2 года дельты), только эксп. ветка.
4. `AGP 9.x` — NO (major + Gradle 9 требование).
5. `kotlin 2.1/2.2 + ksp` цепочка — только как prerequisite для Room 2.8+, отдельный эксперимент.
