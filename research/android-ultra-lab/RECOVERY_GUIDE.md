# RECOVERY GUIDE — восстановление лаборатории после потери машины

Все скрипты идемпотентны: повторный запуск поверх рабочей среды не ломает её
(проверено фактически 2026-12-21: `restore-environment.sh` → exit 0 на
уже установленной среде).

## Быстрое восстановление (песочница с разрешённой сетью github/npm/pypi)

```bash
git clone https://github.com/turrope13/DALVETER.git
cd DALVETER
git checkout arena/3ea62175-dalveter   # или основная ветка после merge
bash research/android-ultra-lab/recovery/restore-environment.sh
source /home/user/android-lab/env.sh   # или: source "$ULTRA_LAB_HOME/env.sh"
bash research/android-ultra-lab/recovery/verify-environment.sh
bash research/android-ultra-lab/recovery/health-check.sh --strict
```

Что делает `restore-environment.sh` (5 шагов):

| Шаг | Скрипт | Результат |
|-----|--------|-----------|
| 1 | `bootstrap.sh` | venv, jdk4py 17.0.9.2 (JDK 17), npm kotlin-compiler@2.0.21, env.sh, versions.lock |
| 2 | `setup-android.sh` | проба dl.google.com: при доступе — SDK 35+build-tools; при блоке — статус `blocked` (не фейл) |
| 3 | `setup-ai-tools.sh` | ripgrep(WASM), Semgrep; заблокированные тулзы фиксируются как evaluated_not_installed |
| 4 | `setup-testing.sh` | pillow/numpy/geographiclib/pyyaml + смоук-тест |
| 5 | `verify-environment.sh` | `ENVIRONMENT_STATUS.generated.json` (PRESENT/MISSING/BLOCKED по каждому компоненту) |

Переменные: `ULTRA_LAB_HOME` (по умолчанию `/home/user/android-lab`).

## Восстановление после полной потери репозитория

1. Ветки и отчёты живут на GitHub: `arena/3ea62175-dalveter` (код лаборатории),
   `reports/android-ultra-lab` (история CI-отчётов, `index.txt` содержит
   метки запусков `runs/<UTC>-<run_id>/`).
2. Бинарные артефакты (APK/AAB) — в Actions artifacts, retention 7 дней;
   если истекли — перезапустить workflow (бесплатно): Actions UI или
   `gh workflow run "Android Ultra Lab (arena) — build, tests, security" --ref arena/3ea62175-dalveter`.
3. Контрольные суммы исходников: `git rev-parse HEAD`; ключевые артефакты
   прошлых циклов — в `DEVELOPMENT_STATE.json` (sha256).

## Восстановление на машине с полным интернетом (без ограничений)

Тот же `restore-environment.sh` дополнительно сможет шаг 2:
он скачает cmdline-tools с dl.google.com и установит SDK 35. Для Android Studio
(п.6) на такой машине:

```bash
# Android Studio (ручная установка, официальный tarball с developer.android.com)
# + sdkmanager "platforms;android-35" "build-tools;35.0.0" "ndk;26.3.11579264" "cmake;3.22.1"
# + Gradle Wrapper (./gradlew) — версия зафиксирована в gradle/wrapper/gradle-wrapper.properties
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

В песочнице без сети этот путь заменён на GitHub Actions (см. главный документ §2).

## Dockerfile / Dev Container

`recovery/Dockerfile` и `recovery/devcontainer.json` — воспроизводимый образ
окружения (JDK17+kotlinc+python-тулзы). В песочнице **не собирались**
(Docker и реестры образов недоступны — доказано), но пригодны на машине
с Docker; эквивалент содержимого уже проверен裸-установкой через bootstrap.sh.

## Проверка восстановления в чистой среде

Этот цикл — фактическая чистая установка: песочница стартовала без Java,
Kotlin, Python-пакетов и кэшей; всё установлено из нуля и проверено запуском
тестов. Повторный запуск поверх установленного подтвердил идемпотентность.
