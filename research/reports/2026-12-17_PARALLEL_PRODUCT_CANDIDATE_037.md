# DALVETER №037 — пятая параллельная интеграция

17.12.2026. Ветка `validation/parallel-product-candidate-037-20261217`, база документации `4b8e798b6af85bdc3e2af650b2effd2d0f194448` над проверенным №036 [#272](https://github.com/turrope13/DALVETER/pull/272). Точный исходник №036 `126622c14b85c8c3a4b187641e5a8cfd27f134d5` [общий CI 50102616973](https://github.com/turrope13/DALVETER/actions/runs/50102616973): 1513 JVM PASS / 1 SKIP / 0 FAIL; Lint 0 ошибок, host и запрет упаковки PASS.

| Донор | Изменение | Точная проверка донора |
|---|---|---|
| [#269](https://github.com/turrope13/DALVETER/pull/269) | Локальная модель показывает размер файла и доступное место и объясняет резерв, не выдумывая дефицит. Не меняет правила допуска или загрузки. | `0a43fae5fddeeaa2b54202af6442ae641037f61b`, [50101093333](https://github.com/turrope13/DALVETER/actions/runs/50101093333) 7/7 целевых |
| [#271](https://github.com/turrope13/DALVETER/pull/271) | Дневник не меняет тип выезда, если это скроет уже сохранённые события; нейтральные заметки не блокируют смену. | `a053dcc73dac44f6e5c91ae466b1bad31b4c0700`, [50102252081](https://github.com/turrope13/DALVETER/actions/runs/50102252081) 3/3 JVM |
| [#274](https://github.com/turrope13/DALVETER/pull/274) | Поиск в очереди чтения предлагает перейти на соседнюю вкладку с найденным, сохраняя запрос. | `1f6b7f061e4354ba0c7acb4ab9119638e94e1923`, [50103597699](https://github.com/turrope13/DALVETER/actions/runs/50103597699) 9 JVM + Compose compile, диалог на устройстве NOT_RUN |
| [#273](https://github.com/turrope13/DALVETER/pull/273) | Сбой GPS не стирает ручные координаты и расчёт отклонения. Старый GPS-фикс не используется как запасной. | `4a5b50164b28531ca42b1fdffaa2166ecbb0ccf8`, [50104102527](https://github.com/turrope13/DALVETER/actions/runs/50104102527) 2/2 JVM UI |

Сверены семь preimage-блобов по общему предку каждого донора, два новых теста отсутствовали в обеих базах (404). Все девять app-файлов перенесены точными блобами; конфликтов и ручного слияния нет. Из рабочих процессов изменён только allowlist существующего package-free CI. Донорские workflow, исходники третьих сторон, новые зависимости, лицензии и расходы отсутствуют.

- #269 `app/src/main/java/ru/dikora/app/ui/screens/AiLocalModelStatus.kt`: `c42f433629e3bb9996bc78a16f3130800b234fd4` → `00819a012bc6f7742f2dc88b3c102f948e135342`
- #269 `app/src/test/java/ru/dikora/app/ui/screens/AiLocalModelStatusTest.kt`: `844f9aba13bdab27e38f7ff859452588a93bf426` → `6bcf9ae4891f377e2e4539e7dfaf10af12598459`
- #271 `app/src/main/java/ru/dikora/app/data/journal/JournalRepository.kt`: `d18575208646180ea28870073a18780cadb1c023` → `095b725490bec715a3d0f829a88c874796b44f32`
- #271 `app/src/test/java/ru/dikora/app/data/journal/JournalRepositoryTest.kt`: `505b1e43609a18fc519ad675e827c99b5fa9fca2` → `87dcf80b4e4c7d04f416e157fb26c0eac62e8044`
- #274 `app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeReadingQueue.kt`: `17e17606e78c1e038e851c0563bb503d54be2ae4` → `98a3a5ccf3afbe1ac5670455d5d994c80dabbc81`
- #274 `app/src/main/java/ru/dikora/app/ui/screens/KnowledgeReadingQueueDialog.kt`: `03d07550733b5808301dc70924200b7e05cb719e` → `f20d2c26299ebe8f50a1f6a910f65b31b7cb073b`
- #274 `app/src/test/java/ru/dikora/app/ui/screens/KnowledgeReadingQueueMatchesTest.kt`: absent → `b875b0303d4347ca028f013581aba1e76c919e2f`
- #273 `app/src/main/java/ru/dikora/app/ui/screens/RouteNavigationPanel.kt`: `ac840d49852c029179a5684c5ee1c0f86bc74af2` → `d1adb577e27d3ce654f2a33516005fdc9557a3f9`
- #273 `app/src/test/java/ru/dikora/app/ui/screens/RouteGpsManualRetentionUiTest.kt`: absent → `6da4acd6c9e6ad85232e56dd7314d8ab5aa1cf1e`

Точный исходник `d16fd567283fd04a2b749ef1b8219d124b3ea649` — [общий CI 50105645405](https://github.com/turrope13/DALVETER/actions/runs/50105645405): Android JVM 1524 PASS / 1 SKIP / 0 FAIL; Lint 0 ошибок/fatal, 134 warnings и 31 info; host/provenance PASS; граф без упаковки, APK/AAB в выводах нет. Устройство, новый APK/AAB и RuStore NOT_RUN. Физический Android, реальные GPS и вывод/загрузка модели, APK/AAB, обновление, подпись и RuStore NOT_RUN. Не менять main или данные. Откат: отменить атомарную интеграцию в изолированной ветке; миграций нет.
