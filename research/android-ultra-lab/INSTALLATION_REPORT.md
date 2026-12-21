# Отчёт об установке — 2026-12-21 (цикл Arena Android Ultra Lab)

Бюджет: **0 ₽**. Все источники — официальные публичные реестры в разрешённой
сети песочницы (PyPI, npm, GitHub API).

## Установлено реально (проверено запуском)

| Компонент | Версия | Источник | Проверка |
|-----------|--------|----------|----------|
| JDK (Temurin 17.0.9+9) | jdk4py==17.0.9.2 | PyPI (`files.pythonhosted.org`) | `java -version` → OpenJDK 17.0.9 Temurin |
| Kotlin compiler | 2.0.21-release-482 | npm `kotlin-compiler@2.0.21`, publisher JetBrains (OIDC GitHub) | `kotlinc -version` → kotlinc-jvm 2.0.21 (JRE 17.0.9) |
| Python venv | 3.11.2 | системный | `python3 -m venv` |
| Pillow | 13.0.0 | PyPI | `import PIL` |
| NumPy | 2.4.6 | PyPI | `import numpy` |
| geographiclib | 2.1 | PyPI | требуется scripts/lab |
| PyYAML | 6.0.3 | PyPI | валидация YAML воркфлоу |
| androguard | 4.1.4 | PyPI | аудит APK в CI |
| ripgrep (WASM) | 0.3.1 | npm | без внешних загрузок при установке |
| gh / git / node / jq | 2.23.0 / 2.39.5 / 22.22.3 / системные | образ | `--version` |

## Установлено и проверено — скрипты лаборатории

`research/android-ultra-lab/recovery/`:
`bootstrap.sh`, `setup-android.sh`, `setup-ai-tools.sh`, `setup-testing.sh`,
`verify-environment.sh`, `restore-environment.sh`, `health-check.sh`.

Фактический прогон: `restore-environment.sh` → **exit 0** (повторный запуск
поверх уже установленного — идемпотентен), `health-check.sh` → **RESULT: OK**.

## НЕ установлено и причина (честно)

| Инструмент | Причина | Доказательство |
|------------|---------|----------------|
| Android SDK / cmdline-tools | dl.google.com: TLS-сброс по SNI | `curl -v` → SSL_ERROR_SYSCALL |
| Gradle 8.9 дистрибутив | services.gradle.org → 000 | curl; в CI Gradle Wrapper работает |
| Android Studio | нет GUI-среды + CDN Google заблокирован | — |
| Docker/Podman | реестры образов → 000, apt → 000 | curl |
| gitleaks/Trivy/OSV (локально) | бинарники только на objects.githubusercontent.com → 000 | curl; **в CI установлены и работают** |
| apt-пакеты (ripgrep и т.п.) | deb.debian.org → 000 | curl; заменено npm-WASM ripgrep |
| GitHub Codespaces | туннели githubusercontent → 000 | curl; подключение невозможно |
| Android Emulator локально | нет /dev/kvm + нет SDK | `ls /dev/kvm` → отсутствует |

## Не установлено осознанно (проверены условия — не подходит бесплатно)

OpenCode, Aider, Cline, Roo Code, Continue, OpenHands, SWE-agent, AutoGen,
CrewAI, LangGraph, Gemini CLI, GitHub Copilot CLI: открытый код не означает
бесплатный доступ к моделям — все требуют LLM-API/подписки/аккаунта, которых
в сессии нет (0 ₽, без триалов). Qwen Code/Gemini CLI — требуют OAuth
учёток, не предоставлены. См. `ai/AGENTS_AND_CONTEXT.md`.

## Установлено в CI (GitHub Actions, бесплатно для публичного репо)

JDK 17 (Temurin), Android SDK 35 + build-tools 35.0.0, NDK 26.3.11579264,
CMake 3.22.1, Gradle 8.9 (wrapper), gitleaks 8.24.3, Semgrep, androguard,
кэши Gradle и Robolectric-рантаймов.
