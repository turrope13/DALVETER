# DALVETER · сводный кандидат 007

Дата: 17.12.2026 (UTC+03:00). [Черновик #108](https://github.com/turrope13/DALVETER/pull/108) над #102 `f917d9bc578dab635221e59752995c874f556809`. Код приложения #102 совпадал с проверенным #95 `99abbeb3cecaf9fb4a9034befec4ea3a0a6c96e7`. Точная версия проверки интеграции: `67126f16efe56c9e7618ce40a4fad0ea2be7b8cb`.

## Что объединено

- #98 + #101: внутренние read-only сверки снимка и источники GEAR/PLANNER. Основные сохранения оставляют те же канонические байты. Публичный restore и его admission/gates не менялись; ни применения восстановления, ни отката нескольких хранилищ, ни доказательства повторного чтения после рестарта.
- #100: объяснение «Данные и доступ» об офлайн-режиме установленной модели, первоначальной загрузке, добровольном OpenRouter и управляемом CONNECT. Изначально подтверждена компиляция Kotlin; не доказана доступность или полнота внешней политики.
- #104: два чистых JVM-теста согласия на облачные подсказки. Транспорт, пользовательские данные и фактическое число вызовов HTTP не проверялись и не менялись.
- #106: одна локальная проекция избранной подборки; на тестовом каталоге в 686 записей действия «текст», «фильтр» дали по 0 дополнительных чтений каталога вместо 686 каждое. Основной поиск, его фоновая отмена, правила поиска и разрешение архивных/неоднозначных ID не менялись. Время кадра не измерялось.

Проверены 17 нетто-файлов: совпадение родительских Git blob (или отсутствие у новых записей), совпадение 12 app/test blob с проверенными ревизиями, совпадение всех 17 blob в кандидате. Scoped workflows #98/#101/#106, диагностика #97 и ветки устройств не перенесены.

| PR | Проверенный SHA |
|---|---|
| #98 | `5e0da461a41bb1495da45f4785d2ab6ad2ae8ac2` |
| #100 | `5ec11568834105e08aa6c8a17eb8e0e441fd2bbb` |
| #101 | `86738137c0c48b1a72d89a4f1a99ef587b990084` |
| #104 | `26af420d6676be189cb64529779251066433bad8` |
| #106 | `54bb0ceacaee424514e91a73e88913b7a91fad77` |

| PR | Путь | Git blob |
|---|---|---|
| #98 | `app/src/main/java/ru/dikora/app/data/backup/RestoreLiveReadbackVerifier.kt` | `e23cdc447c36998090e1113fe80f75b901a8a5e6` |
| #98 | `app/src/main/java/ru/dikora/app/data/backup/RestoreSnapshotStore.kt` | `1ae40b99cd8457755848cc3372a79347802127c3` |
| #98 | `app/src/test/java/ru/dikora/app/data/backup/RestoreLiveReadbackVerifierTest.kt` | `1eb3dae666b55f1be608e80ab24d45682064ceb4` |
| #98 | `research/reports/2026-12-17_RESTORE_LIVE_READBACK_EVIDENCE_001.md` | `bbe6f25af5b94a77b9cbbee81234871b47a3dfc0` |
| #100 | `app/src/main/java/ru/dikora/app/ui/screens/Screens.kt` | `7fe6a88992802556043d50caf8c83e3e462cbefa` |
| #100 | `research/reports/2026-12-17_IN_APP_DATA_NOTICE_DISCLOSURE_001.md` | `bee97aae6a8a6cff5034498722c4c14cb422d386` |
| #101 | `app/src/main/java/ru/dikora/app/data/backup/RestorePrimaryReadbackSources.kt` | `887e04300f295e55588a3e311ea715a1e7b16db3` |
| #101 | `app/src/main/java/ru/dikora/app/data/gear/GearStorage.kt` | `25340ffa1a656e1c399b5fe82551f3b0d115f97d` |
| #101 | `app/src/main/java/ru/dikora/app/data/planner/PlannerStorage.kt` | `f0a9212c6fb11616164e3fda173468719b6c3b5b` |
| #101 | `app/src/test/java/ru/dikora/app/data/backup/RestorePrimaryReadbackSourcesTest.kt` | `08bcd64a51113eecc063ca04724b9a3f2d318c07` |
| #101 | `research/reports/2026-12-17_RESTORE_PRIMARY_READBACK_SOURCES_001.md` | `8a9f55c2281c0172e90c50a73c963c9e49ecdede` |
| #104 | `app/src/test/java/ru/dikora/app/data/ai/AiCloudConsentTransitionTest.kt` | `e5f5ff0a558b9060609c7c9e0c4c53ac1ce08591` |
| #104 | `research/reports/2026-12-17_OPENROUTER_PURE_CONSENT_REGRESSION_001.md` | `55a880680562fdc1ac4e1070e4ae0fd052f6a7cd` |
| #106 | `app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeCollectionBrowse.kt` | `10842160309d9860174f615450afb6c11ba2f54c` |
| #106 | `app/src/main/java/ru/dikora/app/ui/screens/KnowledgeScreen.kt` | `2b1e8ceb6c434d6dd7ef2ebd4c6b6fde78cf5026` |
| #106 | `app/src/test/java/ru/dikora/app/ui/screens/KnowledgeCollectionQueryWorkTest.kt` | `22a1772c1b70f1f3a50d348452f5b98270a946be` |
| #106 | `research/reports/2026-12-17_KNOWLEDGE_COLLECTION_QUERY_WORK_001.md` | `90716410d3edd148acfc3e49d9fba473be88e655` |

## Верификация точного SHA

- [Host / provenance PASS](https://github.com/turrope13/DALVETER/actions/runs/49930360240/job/153892012142): локальные регрессии, 10 Python-проверок и инвентаризация (0 findings).
- Workflow policy PASS, 32 файла, 0 findings, PyYAML 6.0.3. Проверено чтением точного архива GitHub в память без CI-дубликата. Изменена только строка списка веток в существующем source-only workflow. Native YAML, список шести точных native ref, политика команд и обычный PR→main gate остались неизменными. ARM64/ELF/JNI/16 KB запускались только на ранее проверенном #95, не на этой интеграции.
- [Полный Android JVM, попытка 1: FAIL](https://github.com/turrope13/DALVETER/actions/runs/49930360240/job/153892012737): 1 334 PASS, 1 SKIP, 1 FAIL. Все 18 новых тестов прошли (#98 8, #101 7, #104 2, #106 1). Android Lint 0 ошибок/fatal, 134 warnings, 32 info. [XML/граф](https://github.com/turrope13/DALVETER/actions/runs/49930360240/artifacts/17060773314).
- Единственный сбой: `TrackRecordingPanelTest.refreshKeepsSelectedIdentityAndDeleteRequiresConfirmation`, 15 секунд на строке 148 (ожидание «Локальный трек удалён», helper строка 49). Android-исходники и тест треков не менялись; этот же участок падал в старом #58 и расследовался в #80. Наличие/отсутствие файла и фактическое сообщение при сбое не зафиксированы; причина пока не доказана.
- [Повтор только упавшего Android-job на тех же байтах, попытка 2: BLOCKED](https://github.com/turrope13/DALVETER/actions/runs/49930360240/job/153897974429): Gradle wrapper не смог скачать Gradle 8.9 за 10 с; JVM/Lint не запускались. Повтор ничего не подтверждает и не снимает первый сбой. Отдельная диагностика приоритета сообщений ведётся с синтетическими данными; интеграция не переписывалась.

Main, настройки GitHub, подписывание, APK/AAB, устройства и публикация NOT_RUN. Draft не продвигается. Откат — отдельный revert только этой ветки; схемы/пользовательские данные не менялись.
