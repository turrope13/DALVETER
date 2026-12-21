# Инфраструктура — сеть, CI, облачные среды (цикл 2026-12-21)

## 1. Сетевая политика песочницы (доказана экспериментально)

Метод: `curl -s -o /dev/null -w "%{http_code}"` + `curl -v` для диагностики TLS.

| Хост | HTTP | Диагноз |
|------|------|---------|
| github.com | 200 | разрешён |
| api.github.com | 200 | разрешён |
| registry.npmjs.org | 200 | разрешён |
| pypi.org / files.pythonhosted.org | 200/404 | разрешён (404 на корне — норма) |
| codeload.github.com | 200 (tarball) | разрешён — можно качать архивы репозиториев |
| dl.google.com | 000 | TCP соединяется, ClientHello → `SSL_ERROR_SYSCALL` (фильтр по SNI) |
| services.gradle.org, repo1.maven.org, plugins.gradle.org | 000 | закрыт |
| maven-central.storage-download.googleapis.com | 000 | закрыт (доступно только в CI) |
| objects.githubusercontent.com / release-assets.githubusercontent.com | 000 | релизы GitHub недоступны (302 → обрыв) |
| raw.githubusercontent.com | 000 | закрыт (заменено contents API) |
| deb.debian.org | 000 | apt недоступен |
| ghcr.io, registry-1.docker.io, quay.io | 000 | реестры образов закрыты |
| global.rel.tunnels.github.com | 000 | туннели Codespaces закрыты |

Вывод: `network_class = ALLOWLIST_ONLY` (см. ENVIRONMENT_STATUS.json).
Обход не применялся (без прокси/туннелей/SNI-трюков) — требование п.3.

## 2. Как обходится ограничение легально

1. **Официальные реестры в allowlist**: PyPI (jdk4py — JDK, androguard, …),
   npm (kotlin-compiler от JetBrains, ripgrep-WASM).
2. **GitHub API** для метаданных и contents API (вместо raw.githubusercontent).
3. **GitHub Actions** как облачная сборка: у раннера полный доступ к Google
   Maven, NDK, services.gradle.org, KVM.
4. **Возврат результатов**: текстовые отчёты коммитятся workflow в ветку
   `reports/android-ultra-lab` и забираются обычным `git fetch`; бинарные
   артефакты (APK/AAB) — через веб-интерфейс Actions (пользователь).

## 3. CI-архитектура

- `.github/workflows/android-ultra-lab.yml` (на рабочей ветке):
  - триггеры: push ветки лаборатории (по путям app/gradle/workflow) + workflow_dispatch;
  - джобы: `build-and-test` (APK, AAB, unit tests, lint, androguard, gitleaks,
    Semgrep, SBOM, публикация отчёта) и `emulator` (по запросу, KVM);
  - `permissions: contents: write` только для публикации отчёта;
  - экономия: concurrency-cancel, retention 7/14 дней, кэши Gradle/Robolectric.
- Паттерн отчётов унаследован из проекта (суммаризация TEST-*.xml → counts),
  но воркфлоу создан новый, чтобы не задействовать/не ломать 349 существующих.
- Зеркало Maven Central (Google CDN) добавлено в `settings.gradle.kts` как
  последний fallback-репозиторий (commit 6cf1fe0) — первичные репозитории
  сохраняют приоритет.

## 4. Облачные рабочие станции

| Вариант | Статус | Причина |
|---------|--------|---------|
| GitHub Actions | ✅ используется | бесплатно без лимита для публичного репо |
| GitHub Codespaces | ❌ заблокирован | API доступен (создать можно), туннель подключения 000 → машина была бы «простаивающей» — не создаётся |
| Dev Containers | 📋 готов (recovery/devcontainer.json) | требует Docker (в песочнице нет) |
| code-server / OpenVSCode | ❌ не установлен | сборка VS Code качается с github releases (заблокировано) |
| XFCE/noVNC/Xvfb | 📋 не требовался | нет GUI-задач; туннельный доступ всё равно закрыт |
| Автовосстановление из GitHub | ✅ | restore-environment.sh + ветки репозитория |

## 5. Квоты и мониторинг

- `recovery/health-check.sh [--strict]`: CPU/RAM/диск/сеть/кэши/rate limit.
- GitHub core quota цикла: старт 4213/5000 → использовано ~950 запросов
  в основном на чтение веток/workflows (остаток >60% на конец цикла).
