# DALVETER — кандидат 006: статическая подготовка релизных проверок

Основа [#95](https://github.com/turrope13/DALVETER/pull/95) `da8a4518d2c2ac42fdea1ee8aae03b9773530419`, точное предыдущее приложение `99abbeb3cecaf9fb4a9034befec4ea3a0a6c96e7`. Унаследованы [1 317 Android JVM PASS + 1 skip, Lint и host](https://github.com/turrope13/DALVETER/actions/runs/49925576210) и [сборочная ARM64 JNI/16 КБ](https://github.com/turrope13/DALVETER/actions/runs/49925576236) **на прежнем SHA**. Новая ветка не пересобирает приложение. Никаких app bytes/ресурсов, ключей, restore gate или продуктовых доноров #98+/ #100.

Донор: [#94](https://github.com/turrope13/DALVETER/pull/94) `1ae213411dfb6f73d744587c7943349c53690d56`, исходная статическая проверка `de9c81799cca67c0f43a5aec8460e467063db22d`, общий родитель #94/#95 `1a2b0f94674da7feb41754b9ed85dab75d198606`. Семь путей побайтно перенесены. Две ожидаемые адаптации: сохраняем шестой уже существовавший push ref #95 в field workflow и допускаем тот же точный ref в проверяющем native allowlist. Native YAML остаётся Git blob `312dd7b2367bfe6a2931d2097cbff997f071c295` — без новых событий, refs, ABI, команд, разрешений или upload. Новый staging ref не добавлен в сборочные workflow.

| Путь #94 | Blob до переноса на #95 | Blob донора | Способ |
|---|---|---|---|
| `.github/workflows/dalveter-android-validation.yml` | `396901b3215848bc4d2177a13dac877231776459` | `5d6b73db4fc6388b3d3eba4df34beeabcc285da3` | byte-identical |
| `.github/workflows/dalveter-backup-document.yml` | `ae492c6e475b541e862a7d0804c6ba2a47d6e632` | `cd3c7614e6ca278e7c3375a749371d558519440d` | byte-identical |
| `.github/workflows/dalveter-candidate-manifest.yml` | `f7e9b6a29204d3902e2ea4a807f0d90573ea3564` | `d5cf1c09650faab0f7be3e87b343442d834eac2d` | byte-identical |
| `.github/workflows/dalveter-candidate-quality.yml` | `190cbdeab8e5f26858c21bc50ac7a808ae71fe2a` | `9c18e3e65b34dedf8cc4c5bbb8362a3b4dd9abb4` | byte-identical |
| `.github/workflows/dalveter-field-reliability-validation.yml` | `e2f2de06e5638f2d5b92a49154820c8023f433f0` | `4e1e96c95e2c64a99f676b7e7bcb33e5ce4352c0` | one existing ref preserved |
| `.github/workflows/dalveter-native-android-validation.yml` | `a09f77087490c5dbd16951009698a33ecf8b2aa1` | `2229e2dd754c0ddcb8b489203fa700f926ae6cab` | byte-identical |
| `research/reports/2026-12-17_RELEASE_GATE_STAGING_001.md` | `absent` | `f814f30b61420b95b92affe45890d608461a7ca4` | byte-identical |
| `research/test_workflow_policy.py` | `1310d69421663985aa24aab5669f87ff92815f80` | `d91c45293223d257258453a6566099e908cd3dc4` | byte-identical |
| `research/workflow_policy.py` | `e379b74171350a050b71ce8a85aa3fd18cb1bc29` | `dfd5a358c97a245483c9166e419b363511aa7d7f` | one already-present native ref admitted |

- Package-free обычный `pull_request` в main, read-only, без claims о настроенном branch protection. Линейные точные Gradle-команды в обычных source-only job, запрет упаковки сохраняется. Два legacy debug APK job запускаются только на предыдущих разрешённых lab refs и не запускаются при default-branch dispatch.
- [Чек-лист выпуска](../../docs/rustore/RELEASE_PREPARATION_CHECKLIST_2026-12-17.md) закрепляет требования и открытые данные из [#96](https://github.com/turrope13/DALVETER/blob/7626de4c9f8e0f63166aca2c2a192ea8ef394581/research/reports/2026-12-17_RUSTORE_SUBMISSION_READINESS_001.md). Это документы; права/аккаунты/правила GitHub не настраиваются. Не утверждает юридическую полноту, готовность магазина, наличие контакта или политики конфиденциальности.
- [Точный static Lab PASS](https://github.com/turrope13/DALVETER/actions/runs/49927498420/job/153882071433): detached checkout `4d2c9fa375c4c61b263ee230da7dc6d14e0c74cd`; 133 Lab-теста, 32 YAML / 0 замечаний политики, Actionlint 1.7.7, offline Zizmor 1.16.3 (0 неснятых замечаний, 51 suppression с существующей конфигурацией), manifest/source-registry/upstream/release inventory прошли. Gradle не запускался; артефактов, пакетов, устройства, подписи, публикации или merge нет. Отдельный временный static driver не включён в draft.
- Откат: revert кандидатного коммита. Приложение и данные не менялись; release gate не включён в конфигурации GitHub.
