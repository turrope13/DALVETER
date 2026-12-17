# DALVETER · точка остановки и архив

17 декабря 2026, разработка и регулярные отчёты приостановлены по запросу владельца. Задачи агентов остановлены; начатые ранее проверки читаются как историческое доказательство, новые циклы разработки не запущены. Архив, чистая ветка и отдельные наработки не влияют на `main`.

## Основной исходник и полная копия

- [№039, PR #293](https://github.com/turrope13/DALVETER/pull/293), точный исходник `25512a442b3cadb751f0ce8e9b9758679f9603c0`: [CI 50114415236](https://github.com/turrope13/DALVETER/actions/runs/50114415236) — 1 558 JVM PASS, 1 SKIP, 0 FAIL; Lint 0 ошибок/fatal, 134 предупреждения и 31 информационное; host/provenance PASS; упаковки нет.
- [Ветка-архив до очистки](https://github.com/turrope13/DALVETER/tree/archive/pre-cleanup-dalveter-20261217) сохраняет тот же коммит целиком. [Неизменяемая ссылка на дерево](https://github.com/turrope13/DALVETER/tree/25512a442b3cadb751f0ce8e9b9758679f9603c0). [Индекс архива](ARCHIVE_FILE_INDEX.tsv): 303 файла, размер исходного содержимого 12 101 285 байт, причины и хеши оригинальных Git blobs. Это не оценка размера APK или экономии хранилища всего Git-репозитория.
- [Headless Lab #275](https://github.com/turrope13/DALVETER/pull/275), [Visual Gallery](https://github.com/turrope13/DALVETER/tree/6335f8b784050739b6a7d158ffa4b2887cf474f1/research/visual/gallery), [Release Lab #277](https://github.com/turrope13/DALVETER/pull/277), [AI Super Lab #220](https://github.com/turrope13/DALVETER/pull/220). Неопубликованные картинки с неподтверждёнными правами не загружены; тесты и способы воспроизведения сохранены отдельно. Локальные SDK/Gradle cache, устройства и настройки доступа не переносятся в Git.

## Сохранённые параллельные ветки (не входят в №039)

| Наработка | Сохранено и проверено |
| --- | --- |
| Доступность согласия локального ИИ | [#291](https://github.com/turrope13/DALVETER/pull/291), точный `78cd2b10340aa10ef1e145e9cbe3a46f47bf16c7`; [полный source CI](https://github.com/turrope13/DALVETER/actions/runs/50114080563) 1525 PASS, 1 SKIP, Lint 0; устройство/TalkBack не проверялись. |
| Проверка личного архива без создания второй копии | [#292](https://github.com/turrope13/DALVETER/pull/292) 4/4; [перенос с сохранением #280/#259](https://github.com/turrope13/DALVETER/tree/ca8a7ada28601cdc26e8e8149bff74abeeaf1c15), [отдельный CI: 8/8 PASS](https://github.com/turrope13/DALVETER/actions/runs/50115465786). Публичное восстановление остаётся заблокированным; не сливать заменой всего старого файла. |
| Кнопка обновления погоды при неподтверждённой точке | [#294](https://github.com/turrope13/DALVETER/pull/294), `9ab88ccd1c4349ee34b75c380e5975e412f92a05`; [4/4 целевых сценария](https://github.com/turrope13/DALVETER/actions/runs/50114566887), без вызова живого поставщика. |
| Отсечение старого результата при смене группы справочника | [Ветка, точный коммит](https://github.com/turrope13/DALVETER/tree/a9263cf5f00f2b1bfac533601b9b1ea3f59a219b); [целевой CI](https://github.com/turrope13/DALVETER/actions/runs/50115180496) завершился успешно. Не объединён. |
| Дата обслуживания снаряжения | [Точный коммит проверки](https://github.com/turrope13/DALVETER/tree/92aea6402e6f26401643b869afdcf007769f1274); [CI](https://github.com/turrope13/DALVETER/actions/runs/50114866190) 2 FAIL из 24; один тайм-аут Compose, второй — исключение в тесте. Продуктового исправления нет. |
| Защита черновика маршрута и диагностика Compose | [#282](https://github.com/turrope13/DALVETER/pull/282) заблокирован тайм-аутом тестовой среды; [отдельная диагностика №038](https://github.com/turrope13/DALVETER/blob/cbf269713bee10cb9464a852906de07fc4f75c82/research/reports/2026-12-17_CANDIDATE_038_COMPOSE_ISOLATION.md) 4/4 и 12/12, исправление продукта не вносилось. |

Вернуться к разработке только по новой команде. Новых APK/AAB, испытаний с личными данными или публикации в RuStore не было.
