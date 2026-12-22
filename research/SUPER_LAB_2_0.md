# DALVETER SUPER LAB 2.0 — реестр инженерных компонентов (ЭТАП 002, §5)

Правило: не дублировать существующее — расширять и переиспользовать. Каждый компонент:
назначение, версия/источник, лицензия, ограничения, подтверждённые результаты.
Статусы: `CONFIRMED` = есть воспроизводимая квитанция; `PARTIAL` = есть данные, но не полный охват;
`PLANNED` = нет подтверждённых результатов (не выдавать за готовое).

| Engine | Компонент(ы) | Назначение | Источник/версия/лицензия | Ограничения | Результаты |
|---|---|---|---|---|---|
| **BUILD ENGINE** | `scripts/gradle_guard2.py` (диаг@45/65с, дебаунс 1.6с, sweep java, fd-read без fork) | Страховка Gradle/K2-прогонов по cgroup-памяти | собственный код, 2026-12-21; лицензия репо | пол 300 МБ (решение пользователя); cache-dip −20 МБ | CONFIRMED: убил v4/v6/v7/v8/v10/v11 по правилам, спас v10b от ложного раннего килла (дебаунс) |
| BUILD ENGINE | `scripts/run_k2_prod.py` (прямой K2, Xmx-лестница, env oop3) | Прямой запуск K2Compiler без Gradle-фона (476 МБ) | собственный; ladder 768→1015 | стена Compose >966.7 usable; потолок floor300 ≈971-974 | CONFIRMED: квитанции v6–v11 в `.cache/dalveter-runs/` (35 файлов) |
| BUILD ENGINE | `.github/workflows/k2-test-lint.yml` (коммит `954fea931`, ветка `arena/ci-k2-tests`) | CI: production K2 + testDebugUnitTest + lintDebug, sequential, без APK | наш коммит от f8dc; GitHub Actions (public = free unlimited) | сеть CI не изолирована (честно указать в отчёте) | PARTIAL: YAML проверен, триггеры не дублируют 34 существующих workflow; прогон НЕ выполнялся (ждёт SSH-push) |
| **TEST ENGINE** | `gradle/verify-no-packaging.init.gradle` (в репо) + `gradle/arena-tests.init.gradle` | Блок package/assemble/bundle/sign — APK/AAB=NOT_RUN по директиве | файлы репо/наш, init-скрипты Gradle | блокирует только упаковку, не тесты | CONFIRMED: использовались во всех локальных прогонах |
| TEST ENGINE | CI-job: `:app:testDebugUnitTest :app:lintDebug` + парсер XML→job summary + artifacts 30д | Полный JVM/Robolectric/Lint прогон на SHA | GitHub-hosted ubuntu-latest (4 vCPU/16GB) | первый прогон тянет зависимости (5–15 мин) | PLANNED (ждёт CI-1) |
| TEST ENGINE | Матрица 28 критериев + `PETRO_RECEIPT_INDEX.json` | Сверка приёмки по SHA | research/ (JuiceFS) | сравнивать только внутри одной версии | CONFIRMED: 0/28 принято; 05c: Lint 0 err/116 warn, JVM 1816/2/1 |
| **RECOVERY ENGINE** | `restore_lab.sh` (status/manifest/verify/restore[--fast]) + `lab_manifest.json` + `checkpoint.json` | Обнаружение рестарта, контрольные суммы, восстановление worktree/скриптов/SSH/тулчейна, очередь задач | собственный; JuiceFS = источник истины | /var/tmp не переживает рестартов (зафиксировано: потеря всего dalveter) | CONFIRMED (сценарий): worktree restore 1.4с, manifest+verify прошли; полный restore тулчейна — PLANNED (первый реальный рестарт) |
| RECOVERY ENGINE | `.cache/dalveter-runs/` (35 квитанций), `scripts/`-бэкап (6 файлов), `.git-credentials` (SSH-приватник, исключён из снапшотов) | Спасение важного при потере /var/tmp | JuiceFS 20ГБ (5.0 занято, 16 свободно) | единственный copy в /var/tmp запрещён | CONFIRMED: пережили рестарт контейнера |
| **SECURITY ENGINE** | Ограничения: 0 ₽, без токенов в чате/файлах/снапшотах, `permissions: contents:read` в workflow, без Figma/Work/Codex/DroidBridge, не менять main | Политика безопасности среды и кода | директива ЭТАП002 §10 | SSH-ключ в /var/tmp одноразов после рестарта (backup восстанавливает) | PARTIAL |
| SECURITY ENGINE | Существующие `dalveter-semgrep.yml`, `dalveter-provenance-security.yml` (workflow репо) | Сканы безопасности в CI | репо (34 workflow) | ветко-фильтры `development/*` — на arena/ci не запускаются | PLANNED: подключить по необходимости |
| **PERFORMANCE ENGINE** | GC/NMT-логи, `memory.stat`-телеметрия, законы памяти (usable=Xmx×30/31; vm≈1465−anon) | Профилирование памяти K2/среды | квитанции v6–v11 | NMT только для диагностики (оверхед −40с) | CONFIRMED: законы воспроизводимы на всех rung'ах |
| **DESIGN LAB** | Критерии из этапа приёмки: 320dp, 200% шрифт, тёмная/светлая, a11y, RuStore | P2-модернизация UI/UX | research/ + отчёт | требует CI/эмулятора для честной проверки | PLANNED |
| **MAPS LAB** | `StarterBasemapOverviewUiTest`, `StarterOfflineMapCatalogNavigationTest`, probe-тест; донор `MapSearchDispatchActorsUiTest` (6d03ee7c) отдельным файлом | Карта/поиск: Default vs NATIVE GraphicsMode | f8dc + донор отдельно | Robolectric ACTIVITY_WINDOW ≠ InputDispatcher API 35 — границу писать всегда | PARTIAL (без полного прогона CI) |
| **AI LAB** | `-PdalveterNativeAi=false` (диагностический прогон) + отдельный Native-проход после; `RealQwenInferenceTest` (SKIP в истории) | Локальный ИИ: сборка ARM64 ≠ запуск модели | PR #432/#419 (доноры отдельно) | SKIP ≠ PASS; без фейкового запуска модели | PARTIAL |
| **MODULE LAB** | `research/SOURCE_REGISTRY.json` (134 записи), лицензии (Natural Earth/Otra обязательны), `UPSTREAM_FILES.json`, `PRIORITY_REVISIONS.json` | Глобальный поиск открытых решений (13 Engine-направлений §7) | research/ (JuiceFS) | интегрировать только проверенное+совместимое+лицензионно допустимое | PARTIAL: 19 verified / 114 кандидатов в handoff |
| **KNOWLEDGE LAB** | `research/`: LATEST_CHECKPOINT.md, SUPER_LAB_HANDOFF.md, PETRO_*-доки, reports/, AGENTS.md | Контекст для продолжения другим ИИ | JuiceFS (переживает рестарты) | одиночные чтения `timeout 8 cat` (JuiceFS) | CONFIRMED |
| **RELEASE LAB** | `RELEASE_CHECKLIST.md`, `RELEASE_READINESS.md` (в репо); APK/AAB = NOT_RUN/BLOCKED | Путь к RuStore без непроверенных релизов | репо | публикация только после полной приёмки | PLANNED |
| **REPORT ENGINE** | Отчёт 16 пунктов (ЭТАП002 §11) + `PETRO_RECEIPT_INDEX.json` + артефакты CI 30д | Доказательная отчётность: подтверждённое/предположения/планы раздельно | — | NOT_RUN ≠ FAIL ≠ PASS; чужие квитанции отдельно | IN PROGRESS |

## Параллельные направления (§6) — статус-маппинг
- P0 (8 пунктов): очередь `P0-1..P0-8` в `checkpoint.json` — выполняются после CI-1 (нужны результаты прогона как база).
- P1 (12 функций): `P1-ALL` — после зелёного диагностического прогона.
- P2 (10 пунктов качества): `P2-ALL` — DESIGN LAB + отчёт §10.

## Инструменты среды (versions)
- JDK: Temurin 17 (restorable: Adoptium API), Gradle 8.9 (wrapper репо), Android cmdline-tools 11076708 + platform-35.
- Robolectric: android-all тянется Gradle'ом через `-ProbolectricRepoUrl` (GCS-зеркало Maven Central).
- Git: worktree-add detach от f8dc (JuiceFS-клон не переключать).
