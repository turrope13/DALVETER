# LATEST_CHECKPOINT — 2026-12-21, цикл Arena Android Ultra Super Lab

## Идентичность

- Репозиторий: `turrope13/DALVETER` (публичный), ветка `arena/3ea62175-dalveter`
- База: `8ebff2b` (main). **main не изменялся.**
- Коммиты цикла:
  1. `a521395` — CI-workflow android-ultra-lab + apk_audit.py + dep_sbom.py
  2. `6cf1fe0` — fallback-зеркало Maven Central (Google CDN) в settings.gradle.kts
  3. `8cef980` — провижининг llama.cpp@b4445 в CI + javac-проверка в CI
- Ветка отчётов CI: `reports/android-ultra-lab` (index.txt + runs/<stamp>/)

## Что установлено (0 ₽)

JDK 17.0.9 (PyPI jdk4py) · kotlinc 2.0.21 (npm, JetBrains) ·
python-пакеты проекта + androguard + pyyaml + semgrep(локально) ·
ripgrep-WASM · 7 скриптов recovery + Dockerfile/devcontainer.

## Что проверено (факт, не план)

- check-jvm 131/0; полный gate — все выполнимые наборы PASS (463 python-юнита,
  0 падений); 2 шага BLOCKED средой (описаны с sha256/причиной).
- restore-environment.sh идемпотентен (exit 0 повторно), health-check OK.
- 3 CI-рана: 1 → сетевой сбой резолва KSP (диагностирован, версия существует);
  2 → зеркало сработало, ошибка llama.cpp (диагностирована, исправлено
  провижинингом); 3 → выполняется.
- Механизм отчётов CI работает: REPORT.md + логи забраны через git.

## Ключевые решения

1. Тяжёлый Android-контур — в GitHub Actions (бесплатно без лимита для публичного
   репо, полный интернет, KVM); песочница — локальный JVM-контур + документация.
2. Инструменты — только из allowlist-реестров (PyPI/npm/GitHub API).
3. Обход сетевых ограничений не применялся.

## Открытые позиции (блокеры цикла)

1. `DALVETER_ASSETS_FINAL.zip` — нужен архив владельца (sha256 в отчёте).
2. Ран 3 CI — дождаться результата, при успехе скачать APK (artifacts).
3. Первый запуск emulator-джоба (workflow_dispatch emulator=true).
4. Триаж 3 находок gitleaks.
5. Ночные запуски — только после merge в main (разрешение требуется).
