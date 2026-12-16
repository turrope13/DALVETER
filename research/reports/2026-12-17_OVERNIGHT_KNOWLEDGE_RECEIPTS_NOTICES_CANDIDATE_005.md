# DALVETER — сводный кандидат 005: подборки, квитанции записи, лицензии и доступность

Ветка `validation/overnight-knowledge-receipts-notices-20261217`, база [#85](https://github.com/turrope13/DALVETER/pull/85) `1a2b0f94674da7feb41754b9ed85dab75d198606`. Проверенный предыдущий код `43537e829218d8add219c378d0c9d979bb6b9558`; разница до этой базы — только прежний checkpoint и отчёт.

## Состав и отдельные доказательства
- [#88](https://github.com/turrope13/DALVETER/pull/88) `371b9352bf8cadcd3fdb9637b7b46c1872cccf31`: тематические метки уже сохранённых карточек становятся доступны внутри коллекции (подборки). Никакого изменения контента, спорных идентификаторов, порядка и формата. [192/192 JVM](https://github.com/turrope13/DALVETER/actions/runs/49922558906/job/153864761282) на `664c27bfbbb6e6930f8a119324d93d5ea849d29d`.
- [#86](https://github.com/turrope13/DALVETER/pull/86), [#89](https://github.com/turrope13/DALVETER/pull/89), [#90](https://github.com/turrope13/DALVETER/pull/90) внесены **одним** кумулятивным `BackupArchive.kt` из головы #90 `0d14a4b8ece2a9e0ea004b868ce94f62c7282c2b`, с четырьмя app/test путями в сумме и тремя этапными отчётами. Внутренний helper не засчитывает неподтверждённые записи для восьми модулей и не запускает затронутые зависимые записи после отказа. [10/10 JVM](https://github.com/turrope13/DALVETER/actions/runs/49924323185/job/153870971847) на `aed5f65f0910c116c71eebc35ae8492c40f74df6`: унаследованные GEAR/PLANNER, новые матрицы, оба публичных отказа, два положительных сценария. Не подключает writer, не включает восстановление, не доказывает общий staging/rollback.
- [#92](https://github.com/turrope13/DALVETER/pull/92) `ed4291ef2b401b4320822c83ee913df4180e2a1c`: добавляет четыре локальных файла лицензий/пояснения и перечисляет их в действующем диалоге. [Runtime closure на #85](https://github.com/turrope13/DALVETER/actions/runs/49922508451/job/153864581837) и [2/2 JVM + точные upstream bytes](https://github.com/turrope13/DALVETER/actions/runs/49923864152/job/153869379356) на `86034d146192f90787850093219b24679538e336`. Три блоба официальных лицензий независимо перепроверены по pinned releases. Это не оценка лицензий всей поставки.
- [#91](https://github.com/turrope13/DALVETER/pull/91) `8b9a0fe0526c5cbee8a60d1593c190f935df709e`: одна доступная строка переключения темы в Центре управления. [4/4 Compose JVM (1×/2×)](https://github.com/turrope13/DALVETER/actions/runs/49924502197/job/153871604161) на `30dad20172f74e58a57853059056c603d98aaea5`; устройство и TalkBack не проверены.

## Git и ограничения

20 уникальных исходных/тестовых/отчётных путей, родительские Git blobs сверены. Производственные и тестовые blobs совпадают с точными запусками. Документация взята с опубликованных голов PR. Не импортированы #94 и любые отдельные тестовые workflow, SAF/устройство/native harness, работа над ключами или изменение главной ветки. Из прежних workflow меняется только фильтр push — одно точное новое имя в двух файлах.

| PR | Путь | Родительский blob | Перенесённый blob |
|---|---|---|---|
| #88 | `app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeCollectionBrowse.kt` | `f2ea82ac07c86e8df4b78bc3bd184e5012ef7b0b` | `0f4d4801e26c26f1e3c43d5234c8b164a7004599` |
| #88 | `app/src/test/java/ru/dikora/app/data/knowledge/KnowledgeCollectionBrowseTest.kt` | `e0a3d626859b46b9609a4796208f377d1f4febde` | `7c084a93c715dd4bf6796fc5893ffcc066b9bd3d` |
| #88 | `research/reports/2026-12-17_KNOWLEDGE_COLLECTION_SUBJECT_SEARCH_001.md` | `absent` | `3b884c9a68a22ac3442c2fe12c1c98bcca121e04` |
| #91 | `app/src/main/java/ru/dikora/app/ui/screens/PersonalControlCenterScreen.kt` | `67806aacab9489a7681923663d3934c7bfbe516c` | `5c005f26c7bca1fe2555250644c917cf21a2b835` |
| #91 | `app/src/test/java/ru/dikora/app/ui/screens/ControlCenterThemeAccessibilityTest.kt` | `absent` | `9f74b1d804acaf7183732607269a1a6507deac3d` |
| #91 | `research/reports/2026-12-17_CONTROL_CENTER_THEME_ACCESSIBILITY_001.md` | `absent` | `d541c54c9ea16db4cb38c1d2f30ce3bdd6e1696c` |
| #92 | `app/src/main/assets/licenses/androidsvg_1_4_apache.txt` | `absent` | `2f6599bc6145a483121ce9d8f27731785dbd1ddd` |
| #92 | `app/src/main/assets/licenses/map_renderer_licenses_notice.txt` | `absent` | `3a93a037fb1fd5471445db076f9cbdee86649801` |
| #92 | `app/src/main/assets/licenses/mapsforge_0_25_0_gpl.txt` | `absent` | `94a9ed024d3859793618152ea559a168bbcbb5e2` |
| #92 | `app/src/main/assets/licenses/mapsforge_0_25_0_lgpl.txt` | `absent` | `65c5ca88a67c30becee01c5a8816d964b03862f9` |
| #92 | `app/src/main/java/ru/dikora/app/ui/screens/DalveterLicensesDialog.kt` | `c9cb223bc9fd504a9450d826f35daeea4de1dff0` | `f6b9a014afb85fb5650632c5e9b1f6c9d911762d` |
| #92 | `app/src/test/java/ru/dikora/app/ui/screens/DalveterRendererNoticesTest.kt` | `absent` | `cba4a0fa227b790e978cd78a5a74422ea8f27bef` |
| #92 | `research/reports/2026-12-17_RENDERER_RUNTIME_NOTICES_001.md` | `absent` | `d277ec0f62db772f70d85fb6210016bbcb451220` |
| #90 | `app/src/main/java/ru/dikora/app/data/backup/BackupArchive.kt` | `03f408cc50dfa397b9f0cbce53d1db57d04d91ee` | `151e756f278bbff2507ae95f9ea8b47a330b58a0` |
| #90 | `app/src/test/java/ru/dikora/app/data/backup/BackupArchiveTest.kt` | `a82293fd6d6ba05f5d2758a84fe96a51bc898575` | `e10f7b75b456100f9edcaf480530c24a27f42fd8` |
| #90 | `app/src/test/java/ru/dikora/app/data/backup/BackupGearWriteReceiptTest.kt` | `absent` | `a5b04fb51ad4caa4d12d6e28911b0e97d55bca9a` |
| #90 | `app/src/test/java/ru/dikora/app/data/backup/BackupPlannerWriteReceiptTest.kt` | `absent` | `61ea4b80207f7743b30a1031a2823c0beb057798` |
| #90 | `research/reports/2026-12-17_BACKUP_GEAR_WRITE_RECEIPT_001.md` | `absent` | `fb563917f434eb5343bce820d230b48635d62a0c` |
| #90 | `research/reports/2026-12-17_BACKUP_PLANNER_WRITE_RECEIPT_001.md` | `absent` | `b5b8d409d8e38677dfdaa50c39757d280362776e` |
| #90 | `research/reports/2026-12-17_BACKUP_SECTION_WRITE_RECEIPTS_001.md` | `absent` | `a327b22b54c18cf9e49d8a95baef384e705110c4` |

## Общие проверки

Точный проверенный SHA `99abbeb3cecaf9fb4a9034befec4ea3a0a6c96e7`:
- [Android JVM/Robolectric и Lint](https://github.com/turrope13/DALVETER/actions/runs/49925576210/job/153875393896) — **PASS**, 1 317 JVM pass, 1 skip, 0 fail; Android Lint 134 предупреждения, 32 info, 0 error/fatal. [XML и граф](https://github.com/turrope13/DALVETER/actions/runs/49925576210/artifacts/17057119539), post-check APK/AAB пройден.
- [Host/lab/provenance](https://github.com/turrope13/DALVETER/actions/runs/49925576210/job/153875394332) — **PASS**.
- [Нативная сборочная проверка ARM64](https://github.com/turrope13/DALVETER/actions/runs/49925576236/job/153875393304) — **PASS**, typed native policy, JNI, ELF и выравнивание 16 KB, без прикреплённых артефактов.

Этот последующий commit фиксирует два документа без повторного CI. Никаких изменений к тестируемым файлам или workflow.

 В source-only CI без сборки пакета; native использует прежний runner-only debug APK для ELF/JNI/16 KB без выгрузки. Подпись выпуска, публикация, физическое ARM64 устройство и реальная Qwen: **NOT_RUN**. Платные ресурсы, реальные пользовательские данные, массовая загрузка карт: нет. Откат — revert кандидатной правки; схемы и форматы данных не менялись.
