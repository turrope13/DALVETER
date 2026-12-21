# ROADMAP — ARENA ANDROID ULTRA SUPER LAB

Статусы: ✅ сделано в цикле 2026-12-21 · ⏳ в процессе · 📋 следующий цикл.

## Э1. Инвентаризация и фундамент ✅
- [x] Аудит системы, сети, прав, квот GitHub (ENVIRONMENT_STATUS.json)
- [x] Изучение AGENTS.md, Super Lab 002–012, BLOCKERS, 349 workflows, веток/PR
- [x] Ветка `arena/3ea62175-dalveter`, main не тронут

## Э2. Локальный toolchain ✅
- [x] JDK 17 (jdk4py/Temurin), kotlinc 2.0.21 (официальный npm JetBrains)
- [x] Python-зависимости проекта + androguard + pyyaml
- [x] `source env.sh`, симлинки kotlinc, versions.lock

## Э3. Тестовая лаборатория ⏳→✅
- [x] check-jvm.sh: 131/0
- [x] check-all.sh часть 1 (шаги 1–37): все наборы PASS
- [x] Остаток gate (шаги 40–193) — отчёт `reports/CHECK_ALL_20261221.md`
- [ ] Шаг 38 `check-integrated-vectors.py`: **BLOCKED** — нет
      `integration/upstream/DALVETER_ASSETS_FINAL.zip` (sha256 из DEVELOPMENT_STATE:
      a892e112…97f2, 46 595 111 байт; в git/Drive не найден) → восстановить из
      архива владельца и перезапустить

## Э4. Облачная сборка (CI) ⏳
- [x] Workflow android-ultra-lab.yml (APK+AAB+тесты+lint+безопасность+SBOM)
- [x] Механизм возврата отчётов в ветку `reports/android-ultra-lab`
- [x] Диагностика рана 1 (KSP-резолв) + fallback-зеркало (6cf1fe0)
- [ ] Ран 2 зелёный: assembleDebug + bundleDebug + testDebugUnitTest + lintDebug
- [ ] Скачать APK пользователем, аудит apk_audit.json с реальным APK

## Э5. Эмуляция ⏳
- [x] Доказано: в песочнице /dev/kvm нет; Docker/apt/SDK недоступны
- [x] Джоб эмулятора определён (KVM-udev, API 30, connectedDebugAndroidTest)
- [ ] Первый ручной запуск emulator-джоба (workflow_dispatch emulator=true)
- [ ] Регрессионный набор на 2 API-уровнях (26 и 35) — после зелёного первого

## Э6. Безопасность ⏳
- [x] gitleaks + Semgrep в CI (ран 1: 3 находки gitleaks, 0 semgrep — триаж)
- [x] apk_audit.py (manifest/permissions/exported/certs/secrets)
- [x] CycloneDX SBOM из Gradle-отчёта
- [ ] Триаж 3 находок gitleaks; включить блокирующий режим после чистки
- [ ] OWASP MASVS-чеклист по APK-аудиту

## Э7. Производительность 📋
- [ ] Macrobenchmark/Baseline Profile в CI (требует устройство/эммулятор)
- [ ] бюджеты уже описаны в scripts/qa/PERFORMANCE_BUDGETS.json — подключить к CI-отчёту
- [ ] Замеры до/после для каждого оптимизационного изменения

## Э8. UI/UX Lab без Figma 📋
- [ ] Screenshot/visual regression (Paparazzi/Roborazzi — Maven-зависимости, ставить в CI)
- [ ] Библиотека переиспользуемых Compose-компонентов (design/)
- [ ] Проверки контрастности/шрифта 200%/тёмной темы на эмуляторе CI

## Э9. Контекст и агенты 📋
- [x] Честная модель: 1 агент + параллельные процессы + независимые CI-джобы
- [ ] Подключение Context Mode MCP, если появится бесплатный endpoint моделей
- [ ] Карта архитектуры (ai/ARCHITECTURE_MAP.md) на основе FTS5-индекса проекта

## Э10. Слияние 📋
- [ ] PR `arena/3ea62175-dalveter` → main (только с явного разрешения)
- [ ] После merge: включить schedule (ночной прогон) и триггеры на main
