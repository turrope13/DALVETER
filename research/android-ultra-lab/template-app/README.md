# New App Template — шаблон нового Android-приложения

Standalone Gradle-проект (не связан с модулем `:app` DALVETER). Версии
доказаны сборками CI 2026-12-21: AGP 8.7.3 · Gradle 8.9 (wrapper со
SHA-256) · Kotlin 2.0.21 · Compose BOM 2024.12.01 · compileSdk 35 · minSdk 26 · JDK 17.

## Структура

```
template-app/
├── gradlew + gradle/wrapper/        Gradle 8.9 (sha256 закреплён)
├── settings.gradle.kts              google + mavenCentral + fallback-зеркало
├── build.gradle.kts                 версии плагинов
├── app/
│   ├── src/main/.../MainActivity.kt Compose UI (Material 3)
│   ├── src/main/.../core/AppLogic.kt ЧИСТАЯ Kotlin-логика (без androidx)
│   └── src/test/.../AppLogicTest.kt JUnit 4 (4 теста)
└── local-check.sh                   локальный прогон core-логики без SDK
```

## Два контура разработки

### 1. Локально (песочница, без Android SDK) — business-logic итерации

```bash
source /home/user/android-lab/env.sh
bash research/android-ultra-lab/template-app/local-check.sh
# → TEMPLATE_LOCAL_CHECKS_PASS: 5/5
```

Компилирует `core/AppLogic.kt` kotlinc-ом и гоняет проверки — секунды,
ноль сети. Правило: **вся доменная логика живёт в `core/` без androidx-импортов.**

### 2. Облачно (GitHub Actions, бесплатно) — APK/тесты/lint

Workflow `.github/workflows/template-app-ci.yml` собирает:
`assembleDebug` + `testDebugUnitTest` + `lintDebug`, публикует APK-артефакт
и текстовый отчёт в ветку `reports/android-ultra-lab`.

Ручной запуск:
```bash
gh workflow run "Template App CI" --ref arena/3ea62175-dalveter
```

## Как начать новое приложение

1. Скопируйте `template-app/` в новый репозиторий (или папку) — получите
   рабочий скелет с проверенными версиями.
2. Переименуйте `applicationId`/`namespace` (`com.example.newapp`) и
   `rootProject.name`.
3. Пишите логику в `core/` (покрывайте тестами в `src/test`), UI — в Compose.
4. Запускайте `local-check.sh` на каждой итерации; полную сборку — в CI.
5. Расширяйте: Room, навигация, Retrofit-аналоги — добавляйте зависимости в
   `app/build.gradle.kts` (все — из google()/mavenCentral, бесплатно).

## Статус проверок шаблона (2026-12-21)

- `local-check.sh` — PASS 5/5 (kotlinc 2.0.21, JDK 17).
- Полная Gradle-сборка — в CI (см. TEST_RESULTS.md репозитория).
