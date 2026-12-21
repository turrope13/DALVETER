# ARENA ANDROID ULTRA SUPER LAB

Главный документ лаборатории. Дата цикла: **2026-12-21** (UTC).
Ветка: `arena/3ea62175-dalveter` (от `main@8ebff2b`). Бюджет: **0 ₽** (фактические расходы: 0).

## 1. Что это

Универсальная профессиональная среда разработки Android-приложений, построенная
вокруг репозитория DALVETER и пригодная для последующих проектов. Все компоненты —
бесплатные и открытые; каждый установленный инструмент проверен запуском, а каждый
недоступный — зафиксирован как BLOCKED с доказательством, а не обойдён молча.

## 2. Реальная архитектура (что подтверждено запуском)

```
┌────────────────────────── Песочница Arena (Debian 12, 2 vCPU, 3.8 GB RAM) ─┐
│  Локальный контур (без сети к Google/Maven):                              │
│   • JDK 17  — jdk4py 17.0.9.2 (Temurin, PyPI)                            │
│   • kotlinc 2.0.21 — официальный npm-пакет JetBrains (kotlin-compiler)   │
│   • Python 3.11 venv: pillow, numpy, geographiclib, pyyaml, androguard   │
│   • scripts/local/check-*.sh — 100+ реальных JVM-наборов проекта         │
│   • recovery/: bootstrap, restore, verify, health-check (идемпотентны)   │
│   • Сеть: ТОЛЬКО github.com, api.github.com, registry.npmjs.org, pypi.org│
└──────────────────────────────────────────────────────────────────────────┘
┌──────────────── GitHub Actions (публичный репо → бесплатно без лимита) ───┐
│  Облачный контур (полный доступ к Google Maven, NDK, эмулятору с KVM):    │
│   • .github/workflows/android-ultra-lab.yml                              │
│     – сборка debug APK + debug AAB (Gradle 8.9, AGP 8.7.3, NDK 26.3)     │
│     – unit-тесты JUnit/Robolectric, Android Lint                          │
│     – androguard-аудит APK, gitleaks, Semgrep, CycloneDX SBOM            │
│     – артефакты: APK/AAB/отчёты (Actions artifacts, 7–14 дней)           │
│     – текстовые отчёты → ветка reports/android-ultra-lab (через git)     │
│     – опциональный джоб эмулятора (KVM на раннерах)                       │
└──────────────────────────────────────────────────────────────────────────┘
```

Ключевое решение: песочница не может скачать Android SDK и Maven-зависимости
(см. §4), поэтому тяжёлый Android-контур перенесён в GitHub Actions — он бесплатен
для публичного репозитория, у него полный доступ к сети и KVM. Текстовые результаты
возвращаются в песочницу обычным `git fetch` (github.com разрешён), бинарные
артефакты скачивает пользователь из веб-интерфейса Actions.

## 3. Проверенные входы (п.19 — что реально сделано)

| # | Проверка | Результат | Доказательство |
|---|----------|-----------|----------------|
| 1 | Инвентаризация среды | ✅ | `ENVIRONMENT_STATUS.json`, `INSTALLATION_REPORT.md` |
| 2 | Компиляция Kotlin (kotlinc 2.0.21, JDK 17) | ✅ | `check-jvm.sh`: **131 passed, 0 failed** |
| 3 | Полный локальный gate `check-all.sh` | ✅/1 BLOCKED | `reports/CHECK_ALL_20261221.md` |
| 4 | Восстановление среды с нуля (повторный запуск) | ✅ | `restore-environment.sh` exit 0, статус-файлы |
| 5 | Health-check ресурсов | ✅ | `health-check.sh` RESULT: OK |
| 6 | CI: сборка APK/AAB, тесты, lint, сканы | ✅ **PASS** (ран 50792973785): BUILD SUCCESSFUL 10m21s, **1204 теста: 1203 passed / 0 failed / 1 skipped**, Lint 0 Fatal, APK 47,1 МБ (sha256 `1bfde2ae…f538`), AAB 44,1 МБ, SBOM 168, Semgrep 0, gitleaks 5→0 реальных | ветка `reports/android-ultra-lab` |
| 7 | Robolectric/инструментальные тесты | Robolectric ✅ в CI; инструментальные — джоб эмулятора (KVM), диспатч 50795565316 | CI |
| 8 | Запуск приложения | APK доступен в Actions artifacts (пользователь) | `dalveter-debug-apk` |

Подробности и честные статусы (PASS / FAIL / PARTIAL / NOT_RUN / BLOCKED):
`TEST_RESULTS.md`.

## 4. Жёсткие ограничения песочницы (доказаны, не предположения)

| Хост | Статус | Как проверено |
|------|--------|---------------|
| github.com, api.github.com | ✅ 200 | curl |
| registry.npmjs.org, pypi.org | ✅ 200 | curl |
| dl.google.com (SDK, Maven Google) | ❌ TLS reset по SNI | `curl -v`: TCP ок, ClientHello → SSL_ERROR_SYSCALL |
| services.gradle.org, repo1.maven.org | ❌ 000 | curl |
| maven-central.storage-download.googleapis.com | ❌ 000 | curl (зеркало доступно только в CI) |
| objects.githubusercontent.com (релизы GitHub) | ❌ 000 | curl: 302 → обрыв |
| deb.debian.org (apt) | ❌ 000 | curl |
| ghcr.io / docker.io / quay.io | ❌ 000 | curl; Docker не установлен |
| Туннели Codespaces (global.rel.tunnels.github.com) | ❌ 000 | curl → Codespaces создать можно, но подключиться нельзя |

Следствия: локально невозможны Android SDK, Gradle-сборка AGP и эмулятор;
все они реализованы в CI. Региональные ограничения и политика сети **не
обходились** (без прокси, туннелей, SNI-трюков).

## 5. Структура лаборатории

```
research/android-ultra-lab/
├── ANDROID_ULTRA_SUPER_LAB.md      ← этот файл
├── TOOL_REGISTRY.json              реестр инструментов (источник/версия/лицензия/проверка)
├── ENVIRONMENT_STATUS.json         машинный статус среды
├── COMPATIBILITY_MATRIX.md         совместимость инструментов и версий
├── FREE_RESOURCE_LIMITS.md         бесплатные лимиты и контроль расхода
├── INSTALLATION_REPORT.md          что реально установлено (отчёт)
├── TEST_RESULTS.md                 результаты всех запусков
├── RECOVERY_GUIDE.md               руководство восстановления
├── LATEST_CHECKPOINT.md            контрольная точка цикла
├── ROADMAP.md                      следующие шаги
├── infrastructure/                 сеть, CI-архитектура, коды ошибок
├── ai/                             мультиагентность, управление контекстом
├── testing/                        тестовая лаборатория
├── security/                       безопасность
├── performance/                    производительность
├── design/                         UI/UX без Figma
├── reports/                        локальные отчёты запусков
├── benchmarks/                     бюджеты и замеры
├── licenses/                       реестр лицензий
├── recovery/                       bootstrap.sh и все скрипты восстановления
└── tools/                          apk_audit.py, dep_sbom.py
```

## 6. Правила цикла

1. Не трогать `main` без отдельного разрешения; работать только в
   `arena/3ea62175-dalveter`.
2. Не дублировать существующие наработки (Super Lab 002–012, 349 workflows,
   scripts/local, development/master-docs) — использовать их.
3. Никаких секретов, токенов и ключей в Git; статусы только честные.
4. Каждый исправленный дефект получает регрессионный тест, когда это возможно.
5. Расходы: 0 ₽; запрещены платные API, триалы и обход ограничений.

## 7. Мультиагентность (честно)

В этой сессии работает **1 ИИ-агент** (я). Параллельно запускаются реальные
процессы: локальные тестовые наборы, два CI-джоба (сборка + эмулятор),
фоновые проверки. Платформа Arena не предоставляет мне API для запуска
дополнительных агентов, поэтому «10 направлений» (п.9) распределены как
роли-чеклисты в `ai/AGENTS_AND_CONTEXT.md`, а независимая проверка
обеспечивается отдельными CI-джобами и раздельными наборами тестов.
Фиктивные агенты не создаются.

## 8. Ограничения платформы (п.21)

- Нет планировщика/фонового расписания в этой сессии: отчётность «каждые 30 минут»
  и контрольные точки «каждые 3 часа» платформой не поддерживаются — вместо них
  каждый цикл завершается фиксированным отчётом, а CI запускается по событию
  (push/workflow_dispatch). `schedule:` в GitHub Actions работает только с
  ветки по умолчанию, а менять `main` запрещено — ночные запуски будут
  включены после разрешения на merge.
