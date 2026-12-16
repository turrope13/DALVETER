# DALVETER · сводный кандидат 008

17.12.2026 (UTC+03:00). [Черновик #119](https://github.com/turrope13/DALVETER/pull/119) над #108 `d56277782d52ac290636489f58e6612d6b3511ef`, отчёт предыдущего неудачного полного прогона сохранён. Точная совместно проверенная версия: `8b801bffed0a18d5ecc248ec6400ed2c2e2aa731`.

## Объединённые изменения

- #118: подтверждённый результат удаления трека больше не затирается чтением устаревшего выбранного ID. Штатное отсутствие актуального файла всё ещё видно; ревизия, подтверждение, удаление и данные не менялись. Исторический таймаут #108 совпадал по месту ожидания, но исходное состояние системы тогда не зафиксировано.
- #112: явное доступное имя строки переключателя темы на том же узле, что состояние переключателя. Наследуется [отдельная](https://github.com/turrope13/DALVETER/actions/runs/49932543734/job/153899605938) проверка неизменных app-байтов на Android 35 x86_64 при шрифте 200% (один именованный узел, один тап, состояние сохранилось после нового процесса). Интегрированная версия не запускалась на устройстве, TalkBack/audio не проверены.
- #111+#116: вкладка «Готово к публикации» показывает корректные локальные записи; обычная вкладка сохраняет фильтр после возврата. Сервер, отправка и схема данных не менялись. Для `CommunityScreen.kt` перенесена только финальная версия #116.
- #109: аудит связей фото и каталога на уровне исходников; перенесены Python-аудит, его тесты, два отчёта и одна строка прежнего preflight. Лицензионные права на фото, кодеки и итоговый размер пакета этот аудит не подтверждает.

Все 17 исходных/тестовых/документальных blob совпали с донорскими; базы совпали по каждому пути либо подтверждено отсутствие нового файла. Изменение существующего field workflow — только добавление одной точной ветки к push-списку. PR→main и native workflow/allowlist не менялись. Не добавлены #115/#117, временные workflows, скрипты диагностики устройства или пакеты.

| PR | Проверенный SHA |
|---|---|
| #109 | `7c37e447e52ea044cf981aa7b2ab4d698d049d92` |
| #111 | `86ffa7fa982c43da2a57b2e1fb496bcac2c96f85` |
| #112 | `d7c228ee69c5a7b2968ffa9f21c04c5168533093` |
| #116 | `e7327dc500633d534fc817234eca2c6c32273076` |
| #118 | `ce8990320778075c2cd62e62b1ad31944fcc7854` |

| PR | Путь | Git blob |
|---|---|---|
| #109 | `.github/workflows/dalveter-lab-preflight.yml` | `362b67a5ebba01b4ea1f370544d030c257479634` |
| #109 | `research/audit_android_knowledge_assets.py` | `0b2da6317a5eb451f8cfc9350c466bbeef579e25` |
| #109 | `research/reports/2026-12-17_ANDROID_RESOURCE_SOURCE_INTEGRITY_001.md` | `1730deeb3ec79b035b5ccd27bdc54c477260d625` |
| #109 | `research/reports/2026-12-17_LAB_RESOURCE_INTEGRITY_GATE_001.md` | `89c9b10f9bc7a43e09ae6aa41c4311bad745522d` |
| #109 | `research/test_audit_android_knowledge_assets.py` | `a0d3dcf7d94cb59f6046b4c6e96874c8e729621e` |
| #111 | `app/src/main/java/ru/dikora/app/data/community/CommunityDraftBrowse.kt` | `cda963dd458404d0ac80f5ae9253c57fc6c25172` |
| #111 | `app/src/test/java/ru/dikora/app/data/community/CommunityDraftSectionFilterTest.kt` | `e6184d1a041f49f52fe8a130078d62350ce8ea28` |
| #111 | `research/reports/2026-12-17_COMMUNITY_READY_STATUS_FILTER_001.md` | `fbcde7a2e0aa6463dc8c0013c2cad29f8244afe0` |
| #112 | `app/src/main/java/ru/dikora/app/ui/screens/PersonalControlCenterScreen.kt` | `f3474fe5a529e8450e5b888765c3d78574f4b7c8` |
| #112 | `app/src/test/java/ru/dikora/app/ui/screens/ControlCenterThemeAccessibilityTest.kt` | `6dcc88230faaf02cc2c3869b876203a1fa99edce` |
| #112 | `research/reports/2026-12-17_CONTROL_CENTER_THEME_ANDROID_LABEL_002.md` | `8029fb75761fa3579650b954032c9aaf16d0dc1f` |
| #116 | `app/src/main/java/ru/dikora/app/ui/screens/CommunityScreen.kt` | `e840ca1740ecd8b7ce5889080a48ddf149a207cc` |
| #116 | `app/src/test/java/ru/dikora/app/ui/CommunityReadyDraftsUiTest.kt` | `b95e322adc169713e0cf76a316f968ce7044b5f7` |
| #116 | `research/reports/2026-12-17_COMMUNITY_READY_COMPOSE_STATE_001.md` | `9a345b86efdaee5f292695c26538bf17a2f82194` |
| #118 | `app/src/main/java/ru/dikora/app/ui/screens/TrackRecordingPanel.kt` | `c658d97562630bd367ffb83b743d6bebf1b68dfe` |
| #118 | `app/src/test/java/ru/dikora/app/ui/screens/TrackRecordingPanelTest.kt` | `22e6670d76cd8e3322bb56921413cc7e1652451e` |
| #118 | `research/reports/2026-12-17_TRACK_DELETE_STALE_INVENTORY_FEEDBACK_001.md` | `07a5532a324bda5941e629ab8b6065324a501825` |

## Результат на точном SHA

- [Полный Android JVM + Lint **PASS**](https://github.com/turrope13/DALVETER/actions/runs/49934255854/job/153905513403): 1 343 PASS, 1 SKIP, 0 FAIL, 134 Lint warnings, 32 info, 0 error/fatal. В [XML](https://github.com/turrope13/DALVETER/actions/runs/49934255854/artifacts/17062547719) треки 9/9, Community 3/3 модель и 2/2 Compose, тема 2/2. Единственный SKIP — `RealQwenInferenceTest`. Граф задач и выходные папки подтвердили отсутствие APK/AAB.
- [Host и provenance **PASS**](https://github.com/turrope13/DALVETER/actions/runs/49934255854/job/153905512823). [Detached exact resource/Lab **PASS**](https://github.com/turrope13/DALVETER/actions/runs/49934290653/job/153905629568): 138 unittest, 686 статей, 133 обложки, 8 строк галерей, 141 файл, 0 замечаний. [Workflow policy + Actionlint + offline Zizmor **PASS**](https://github.com/turrope13/DALVETER/actions/runs/49934290653/job/153905630250): 32 YAML, 0 замечаний policy, 0 несупрессированных Zizmor, 51 существующее исключение.
- Подпись, APK/AAB, нативная сборка на интегрированном SHA, реальное устройство, изменение настроек GitHub, публикация и main — NOT_RUN. Проверка ARM64/JNI/16 КБ на #95 историческая, не переносится как exact-проверка #119. Публичное восстановление не открыто. Работа с каталогом только read-only; хранение и пользовательские данные не менялись.
