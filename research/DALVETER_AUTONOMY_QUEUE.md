## Android 8 и SAF — точные границы доказательств

- [Новые доказательства](reports/2026-12-18_ANDROID8_AND_IMPORT_EXPORT_EVIDENCE_001.md): чистый запуск API26 PASS, весь workflow FAIL только на AVD cleanup. Backup Save в UI PASS, независимые байты пока NOT_RUN. GPX импорт дошёл до SAF, селектор исправляется. Локальный ИИ ещё не открыт в подтверждённом прогоне.

## Эмуляторное покрытие 09:15 МСК

- [Новые доказательства](reports/2026-12-18_ANDROID35_PROGRESS_0915.md): №066 подтверждена отмена Backup SAF, №067 подтверждены Home 200%, обе ориентации и сохранение плана после нового процесса. Архив резервной копии и рендер синтетической карты отдельно. Host-генератор карты PASS, не Android render PASS.

## Эмуляторы: срез 09:05 МСК

- [Фактическое покрытие и отдельные статусы](reports/2026-12-18_ANDROID35_COVERAGE_STATUS_0905.md). У №065 offline/DUE и №066 GPS/GPX есть PASS; у ИИ и поворота/200% подтверждены лишь начальные действия. Backup SAF повтор проверяет жест внутри активного приложения; не считать восстановление включённым.

## Android 35, №066: GPS и экспорт GPX PASS

- [Фактические доказательства](reports/2026-12-18_ANDROID35_GPS_GPX_066_VERIFIED_001.md), exact run 50235681631: две точки, отмена сохраняет источник, новый GPX валиден по независимому размеру/хешу/парсингу. Импорт GPX и физический GPS ещё NOT_RUN. APK и GPX удалены и не опубликованы.

## Android 35, №065: эмуляторный smoke и просроченное DUE пройдены

- [Фактические доказательства](reports/2026-12-18_ANDROID35_EMULATOR_065_OFFLINE_DUE_RESULT_001.md), exact run 50233867245: 13/13 UI, отсутствие сети подтверждено и активный DUE найден для синтетического просроченного срока. Будущий срок, WARNING, физический телефон, реальные пиксели карты, GPS/GPX и SAF отдельно. APK удалён, не выгружен.

## Проверенная база №068 и матрица эмулятора

- Exact `5ff1e934996712b07248fb018af50e535a16e968` [#410](https://github.com/turrope13/DALVETER/pull/410), [CI](https://github.com/turrope13/DALVETER/actions/runs/50233907168) 1668 PASS / 1 SKIP, 0 ошибок и 134 предупреждения. [Матрица экранов](reports/2026-12-18_EMULATOR_SCREEN_COVERAGE_MATRIX_001.md) и [точные прогоны](reports/2026-12-18_DALVETER_HOURLY_0845.md). Не переносить эмуляторные результаты между SHA без доказательств.

## Проверенная общим CI база №067

- Exact `9ec6075e14e96816055baf13dd72db3c70588f2c`, [#405](https://github.com/turrope13/DALVETER/pull/405), [CI](https://github.com/turrope13/DALVETER/actions/runs/50231739007) 1668 PASS / 1 SKIP, 0 ошибок Lint, два добавленных предупреждения выяснить до следующего этапа.

## Первый Android 35: чистая установка PASS, офлайн не подтверждён

- [Фактические доказательства](reports/2026-12-18_ANDROID35_EMULATOR_065_FIRST_EVIDENCE_001.md), 10 шагов пройдены, офлайн-гейт FAIL, DUE NOT_RUN. Перед повтором подтвердить фактическое состояние сети, APK не хранить и не выгружать.

## Параллельная эмуляторная приёмка

- [Состояние и точные прогоны](reports/2026-12-18_DALVETER_AUTONOMY_3_064.md). Android 35 №065, Backup SAF №066 и GPS/GPX №066 идут; API26 BLOCKED до APK. Реальные пиксели карты NOT_RUN. Основное CI №067 source-only.

## Проверенная база №066

- Exact `2f8e4a906f6923b7867f5abc5ce80ee7bcafa6c6`, [#401](https://github.com/turrope13/DALVETER/pull/401), [CI attempt 2](https://github.com/turrope13/DALVETER/actions/runs/50226617728/attempts/2) 1666 PASS / 1 SKIP; исходные AppNotIdle не скрывать.
- №067 `9ec6075e14e96816055baf13dd72db3c70588f2c`, [#405](https://github.com/turrope13/DALVETER/pull/405): [CI](https://github.com/turrope13/DALVETER/actions/runs/50231739007) pending. Эмулятор API35 — отдельно, проверяем №065.

## Отдельная приёмка Android 35 на эмуляторе

- Владелец разрешил временный тестовый debug APK только для описанного лабораторного прогона. [Границы и план](reports/2026-12-18_ANDROID35_EMULATOR_ACCEPTANCE_SCOPE_001.md). Основа №065; no release/APK upload/AAB. Общий CI кандидатов source-only. Emulator-run подготавливается, фактический результат ещё не получен.

## Ручная приёмка первого RuStore-релиза

- [Чек-лист Work, сверен с точным №065](reports/2026-12-18_FIRST_RUSTORE_ACCEPTANCE_001.md). Работа с физическим телефоном NOT_RUN, сборка не разрешена. Обновление из магазина неприменимо, перенос тестовых данных отдельный сценарий.

## №066: один точный повтор после независимой диагностики

- A/B тестового процесса [50229322145](https://github.com/turrope13/DALVETER/actions/runs/50229322145) PASS в A и B. Полный точный повтор [50226617728/attempts/2](https://github.com/turrope13/DALVETER/actions/runs/50226617728/attempts/2) pending; старый FAIL сохранить. №065 база, №067 только после полного PASS.

## Условие первого выпуска

- [Исходная версия](reports/2026-12-18_FIRST_RUSTORE_RELEASE_BASELINE_001.md): были только тестовые APK. Обновление из RuStore при первой публикации неприменимо; чистая установка обязательна. Обновление тестового APK без потери данных отдельно, если необходимо. APK/AAB без разрешения не создавать.

## №066: расследование цепочки Compose AppNotIdle

- Exact `2f8e4a906f6923b7867f5abc5ce80ee7bcafa6c6`: [50226617728](https://github.com/turrope13/DALVETER/actions/runs/50226617728), 1657 PASS / 9 FAIL / 1 SKIP, Lint без ошибок; host PASS. Оставить №065. Разобрать GPX и непересекающиеся тесты Route/Permission, не скрывать регрессию. №067 ждёт.

## №066: повтор после исправления отмены экспорта

- №065 остаётся проверенной базой. №066 exact `2f8e4a906f6923b7867f5abc5ce80ee7bcafa6c6`, [#401](https://github.com/turrope13/DALVETER/pull/401), [50226617728](https://github.com/turrope13/DALVETER/actions/runs/50226617728) pending. Старый [CI](https://github.com/turrope13/DALVETER/actions/runs/50224648800) 1664 PASS / 1 FAIL / 1 SKIP. #402 целевой 6/6, только два пути перенесены.
- №067 exact `9ec6075e14e96816055baf13dd72db3c70588f2c`, родитель `2f8e4a906f6923b7867f5abc5ce80ee7bcafa6c6`, ветка validation/parallel-product-candidate-067-20261218. После общего PASS №066; единственный донор #403 (2/2).

## Кандидат №066 опубликован на базе №065

- Exact `e0727b91c6a8b61ec70ddbcbfa3bd59413032305`, [#401](https://github.com/turrope13/DALVETER/pull/401), [CI](https://github.com/turrope13/DALVETER/actions/runs/50224648800) pending. Точные доноры #398 и #400, по 3/3 целевых проверки. Повышать только после общего PASS.

## Проверенная база №065

- Exact `851b7f36fc6ade24fa05c1adf2c09efc628f2b00`, [#399](https://github.com/turrope13/DALVETER/pull/399), [CI](https://github.com/turrope13/DALVETER/actions/runs/50221772060) 1661 PASS / 1 SKIP.
- Следом: #398, [целевой CI](https://github.com/turrope13/DALVETER/actions/runs/50222482894) FAIL 2/3, жди точного зелёного сценария. Резервное копирование в отдельной работе.

## Проверенная база №064

- Exact `280c6565cfce3fcedc548d2a9a4b41428cb3bba9`, [#396](https://github.com/turrope13/DALVETER/pull/396), [CI](https://github.com/turrope13/DALVETER/actions/runs/50220103939) 1660 PASS / 1 SKIP.
- №065 `851b7f36fc6ade24fa05c1adf2c09efc628f2b00`, [#399](https://github.com/turrope13/DALVETER/pull/399): [CI](https://github.com/turrope13/DALVETER/actions/runs/50221772060) pending. #398 отдельный донор, ждать целевой PASS.

## Кандидат №065 подготовлен

- Exact объект `851b7f36fc6ade24fa05c1adf2c09efc628f2b00`, родитель №064 `280c6565cfce3fcedc548d2a9a4b41428cb3bba9`, ветка `validation/parallel-product-candidate-065-20261218`. Публикация только после [общего PASS 50220103939](https://github.com/turrope13/DALVETER/actions/runs/50220103939). Только #397, без его workflow.

## Проверенная база №063

- Exact `7b159387068f7d0ee5fb3c29334e99cce3a83e5b`, [#395](https://github.com/turrope13/DALVETER/pull/395), [CI](https://github.com/turrope13/DALVETER/actions/runs/50218554260) 1659 PASS / 1 SKIP.
- №064 `280c6565cfce3fcedc548d2a9a4b41428cb3bba9` [#396](https://github.com/turrope13/DALVETER/pull/396): [CI](https://github.com/turrope13/DALVETER/actions/runs/50220103939) pending. Проверенный целевой донор #394; не повышать без точного полного PASS. Трёхчасовой контроль проведён, следующий 09:45 МСК.

## Проверенная база №062

- Exact `00f07a2e7b25e7290758cf9be688099770e13bbf`, [#393](https://github.com/turrope13/DALVETER/pull/393), [CI](https://github.com/turrope13/DALVETER/actions/runs/50216383687) 1656 PASS / 1 SKIP.
- №063 `7b159387068f7d0ee5fb3c29334e99cce3a83e5b`, [#395](https://github.com/turrope13/DALVETER/pull/395): [CI](https://github.com/turrope13/DALVETER/actions/runs/50218554260) pending. Погодный донор отдельный, ждать целевого PASS.

## Кандидат №063 подготовлен

- Exact объект `7b159387068f7d0ee5fb3c29334e99cce3a83e5b`, родитель №062 `00f07a2e7b25e7290758cf9be688099770e13bbf`, ветка `validation/parallel-product-candidate-063-20261218`. Публикация только после [общего PASS 50216383687](https://github.com/turrope13/DALVETER/actions/runs/50216383687). Только #392, без его workflow.

## Проверенная база №061

- Exact `dba13fac52fb581eedcabd57db8b1309473875c7`, [#391](https://github.com/turrope13/DALVETER/pull/391), [CI](https://github.com/turrope13/DALVETER/actions/runs/50214714913) 1653 PASS / 1 SKIP.
- №062 `00f07a2e7b25e7290758cf9be688099770e13bbf`, [#393](https://github.com/turrope13/DALVETER/pull/393): [CI](https://github.com/turrope13/DALVETER/actions/runs/50216383687) pending. #392 отдельный донор, ждать целевой PASS.

## Кандидат №062 подготовлен

- Exact объект `00f07a2e7b25e7290758cf9be688099770e13bbf`, родитель №061 `dba13fac52fb581eedcabd57db8b1309473875c7`, ветка `validation/parallel-product-candidate-062-20261218`. Публикация только после [общего PASS 50214714913](https://github.com/turrope13/DALVETER/actions/runs/50214714913). Только #390, без его workflow.

## Проверенная база №060

- Exact `a7e0be8d3c339cbbc21119918f62459345b67928` [#388](https://github.com/turrope13/DALVETER/pull/388), [CI](https://github.com/turrope13/DALVETER/actions/runs/50212114016) 1652 PASS / 1 SKIP.
- №061 `dba13fac52fb581eedcabd57db8b1309473875c7` [#391](https://github.com/turrope13/DALVETER/pull/391): [CI](https://github.com/turrope13/DALVETER/actions/runs/50214714913) pending. #390 изолирован, ждать точной целевой проверки.

## Проверенная база №059

- Exact `3ef561962c5d09287c6b15ee590e395a5800d288`, [#387](https://github.com/turrope13/DALVETER/pull/387), [CI](https://github.com/turrope13/DALVETER/actions/runs/50208708707) 1647 PASS / 1 SKIP.
- №060 `a7e0be8d3c339cbbc21119918f62459345b67928` [#388](https://github.com/turrope13/DALVETER/pull/388): [CI](https://github.com/turrope13/DALVETER/actions/runs/50212114016) pending. Источники: #385 и независимый тест Compose. Следом офлайн-маршруты; не повышать без точного полного PASS.

## Кандидат №060 подготовлен

- Exact объект `a7e0be8d3c339cbbc21119918f62459345b67928` (ожидаемая ветка validation/parallel-product-candidate-060-20261218), родитель №059 `3ef561962c5d09287c6b15ee590e395a5800d288`. Только после [общего PASS 50208708707](https://github.com/turrope13/DALVETER/actions/runs/50208708707). #385 и независимый тест Compose; без публикации досрочно.

## Проверенная база №058

- Exact `a533d0f48f2bba29c43b21c77786cac932d1add9` [#382](https://github.com/turrope13/DALVETER/pull/382): [CI](https://github.com/turrope13/DALVETER/actions/runs/50207214620) 1644 PASS / 1 SKIP.
- №059 `3ef561962c5d09287c6b15ee590e395a5800d288` [#387](https://github.com/turrope13/DALVETER/pull/387), [CI](https://github.com/turrope13/DALVETER/actions/runs/50208708707) pending. Точные доноры #383 и #386. #385 отдельный до проверки.

## №058 после целевой проверки рендерера

- Exact `a533d0f48f2bba29c43b21c77786cac932d1add9`, [общий CI](https://github.com/turrope13/DALVETER/actions/runs/50207214620) pending. После обеих PASS проверить #383 как отдельный продуктовый донор для №059. Legacy CI fail не скрывать.

## №058: отладка ожидания рендерера

- №057 остаётся проверенной базой. [№058 exact CI](https://github.com/turrope13/DALVETER/actions/runs/50204505602): host PASS, один Android FAIL. [Донор теста](https://github.com/turrope13/DALVETER/actions/runs/50206373606) pending, переносить только файл теста после целевого PASS.
- Следом: отдельный продуктовый #383 после проверки базы; выводов об end-to-end и реальном устройстве не делать.

## Точный повтор проверки кандидата №058

- №057 остаётся проверенной базой. Первоначальный №058: Android PASS / host FAIL. Исправление `61c1489963676ff9e6f2f572892dca87d05250df`, [CI 50204505602](https://github.com/turrope13/DALVETER/actions/runs/50204505602) pending. После обеих PASS сверить exact SHA и отчёты; офлайн-донор ещё отдельный.

## Проверенная база №057

- Exact `e7f3cd67038ec1ec747cef61b79a2c435560d54c` [#379](https://github.com/turrope13/DALVETER/pull/379): [50201029582](https://github.com/turrope13/DALVETER/actions/runs/50201029582) 1639 PASS / 1 SKIP.
- №058 `a0ac4f365c0112dcfc4824c93d9535bb8fd579c5` [#382](https://github.com/turrope13/DALVETER/pull/382): [50202603862](https://github.com/turrope13/DALVETER/actions/runs/50202603862) pending, доноры #380 и #381. Непроверенные офлайн-доноры не включены.

## Проверенная база №056

- Exact `27d1edfe105369f40bd344856f09c36faa675df3` [#376](https://github.com/turrope13/DALVETER/pull/376): [CI](https://github.com/turrope13/DALVETER/actions/runs/50196545387) 1634 PASS / 1 SKIP.
- №057 `e7f3cd67038ec1ec747cef61b79a2c435560d54c` [#379](https://github.com/turrope13/DALVETER/pull/379): [CI](https://github.com/turrope13/DALVETER/actions/runs/50201029582) идёт. Повышать только после точного общего PASS; рабочие направления: журнал, офлайн-карты, доступность.

## Проверенная база №055

- Exact `7ad35532c563e910ec349dbec7916d5ddd18f5b7` [#373](https://github.com/turrope13/DALVETER/pull/373): [CI](https://github.com/turrope13/DALVETER/actions/runs/50193485823) 1634 PASS / 1 SKIP.
- №056 `27d1edfe105369f40bd344856f09c36faa675df3` [#376](https://github.com/turrope13/DALVETER/pull/376): [CI 50196545387](https://github.com/turrope13/DALVETER/actions/runs/50196545387) `in_progress`. #375 отдельный донор; #371 полный редактор BLOCKED.

## Кандидат №056 подготовлен

- №055 `7ad35532c563e910ec349dbec7916d5ddd18f5b7` [#373](https://github.com/turrope13/DALVETER/pull/373), [CI](https://github.com/turrope13/DALVETER/actions/runs/50193485823) `in_progress`.
- №056 Git object `27d1edfe105369f40bd344856f09c36faa675df3`, `validation/parallel-product-candidate-056-20261218`, только после общего PASS №055. Точные доноры #372 и #374. #371 отдельный, полный редактор BLOCKED.

## Проверенная база №054

- `b1423c4b5f949392d3a842997fab3704b40e681a`, [#368](https://github.com/turrope13/DALVETER/pull/368): [точный повтор CI](https://github.com/turrope13/DALVETER/actions/runs/50188603252/attempts/2) 1630 PASS / 1 SKIP; историю тайм-аутов сохранять.
- №055 `7ad35532c563e910ec349dbec7916d5ddd18f5b7` [#373](https://github.com/turrope13/DALVETER/pull/373), [CI 50193485823](https://github.com/turrope13/DALVETER/actions/runs/50193485823) `in_progress`. #372 проверен отдельно. #371 полный диалог BLOCKED.

## Проверенная база №053

- Exact `1444a147a7a94b95230787127f039ccb38620eca` [#364](https://github.com/turrope13/DALVETER/pull/364): [CI](https://github.com/turrope13/DALVETER/actions/runs/50186516209) 1630 PASS / 1 SKIP.
- №054 `b1423c4b5f949392d3a842997fab3704b40e681a` [#368](https://github.com/turrope13/DALVETER/pull/368): [CI 50188603252](https://github.com/turrope13/DALVETER/actions/runs/50188603252) `in_progress`. Не повышать до общего PASS.

## Проверенная база №052

- Exact `05608b64267870da0f99c3f884ea6d76731a9f9d` [#362](https://github.com/turrope13/DALVETER/pull/362): [CI](https://github.com/turrope13/DALVETER/actions/runs/50183237096) 1627 PASS / 1 SKIP.
- №053 `1444a147a7a94b95230787127f039ccb38620eca` [#364](https://github.com/turrope13/DALVETER/pull/364): [CI 50186516209](https://github.com/turrope13/DALVETER/actions/runs/50186516209) `in_progress`. Не повышать до общего PASS.

## Проверенная база №051

- Exact `5a3ec0517a99119b42f3269575acc9b5bb240c8c` [#359](https://github.com/turrope13/DALVETER/pull/359): [CI](https://github.com/turrope13/DALVETER/actions/runs/50181293961) 1626 PASS / 1 SKIP.
- №052 `05608b64267870da0f99c3f884ea6d76731a9f9d` [#362](https://github.com/turrope13/DALVETER/pull/362): [CI 50183237096](https://github.com/turrope13/DALVETER/actions/runs/50183237096) `in_progress`. Не повышать до общего PASS.

## Проверенная база №050

- Exact `bdc5431886f2f3f1dd1adf6abc26362aa3282684` [#356](https://github.com/turrope13/DALVETER/pull/356): [CI](https://github.com/turrope13/DALVETER/actions/runs/50179367541) 1625 PASS / 1 SKIP, Lint без errors/fatal.
- №051 `5a3ec0517a99119b42f3269575acc9b5bb240c8c` [#359](https://github.com/turrope13/DALVETER/pull/359): [CI 50181293961](https://github.com/turrope13/DALVETER/actions/runs/50181293961) `in_progress`. Не повышать до общего PASS.

## Проверенная база №049

- Exact `d9fb5d7c2e6685fdb78de1c34bdcdf3224fb6d9f` [#352](https://github.com/turrope13/DALVETER/pull/352): [CI](https://github.com/turrope13/DALVETER/actions/runs/50176982321) 1621 PASS / 1 SKIP, Lint без errors/fatal, 134 предупреждения.
- №050 `bdc5431886f2f3f1dd1adf6abc26362aa3282684` [#356](https://github.com/turrope13/DALVETER/pull/356): [CI 50179367541](https://github.com/turrope13/DALVETER/actions/runs/50179367541) `in_progress`. Не повышать до общего PASS.

## Проверенная база №048

- Exact `176bf9e962c5f63bc35615f4b9c70c20effa4c2b` [#348](https://github.com/turrope13/DALVETER/pull/348): [CI](https://github.com/turrope13/DALVETER/actions/runs/50167466104) 1621 PASS / 1 SKIP, Lint 0 ошибок.
- №049 `d9fb5d7c2e6685fdb78de1c34bdcdf3224fb6d9f` [#352](https://github.com/turrope13/DALVETER/pull/352): [CI 50176982321](https://github.com/turrope13/DALVETER/actions/runs/50176982321) `in_progress`. Не повышать до общего PASS.

## Проверенная база №047

- Exact `f4181f16daf832d8e7a823c9005f207677eabf6f` [#346](https://github.com/turrope13/DALVETER/pull/346): [CI](https://github.com/turrope13/DALVETER/actions/runs/50165275788) 1620 PASS / 1 SKIP, Lint 0 ошибок, 135 предупреждений.
- №048 `176bf9e962c5f63bc35615f4b9c70c20effa4c2b` [#348](https://github.com/turrope13/DALVETER/pull/348): [CI 50167466104](https://github.com/turrope13/DALVETER/actions/runs/50167466104) `in_progress`. Карта и другие темы отдельно.

## Проверенная база №046

- `0599cfb50db197d5acac76574517c37b78db73ab`, [#343](https://github.com/turrope13/DALVETER/pull/343): [точный повтор CI](https://github.com/turrope13/DALVETER/actions/runs/50160035961/attempts/2) 1614 PASS / 1 SKIP; историю тайм-аутов сохранять.
- №047 `f4181f16daf832d8e7a823c9005f207677eabf6f` [#346](https://github.com/turrope13/DALVETER/pull/346), [CI 50165275788](https://github.com/turrope13/DALVETER/actions/runs/50165275788) `in_progress`. #345 отдельный донор, полный диалог NOT_RUN.

## Проверенная база №045

- `628d04c328604d2760a4b870729941b4b58c937a` [#338](https://github.com/turrope13/DALVETER/pull/338): [CI](https://github.com/turrope13/DALVETER/actions/runs/50156783382) 1611 PASS / 1 SKIP.
- Следом: отдельные работы по восстановлению выбранного города Weather, Gear packing draft и бюджетному проходу медиа экспорта.

## Проверенная база после повтора №044

- №044 `b727567e45352794f09fe33c5dbd8a0efa36160d` ([#337](https://github.com/turrope13/DALVETER/pull/337)): [общий PASS](https://github.com/turrope13/DALVETER/actions/runs/50154771537).
- №045 `628d04c328604d2760a4b870729941b4b58c937a` ([#338](https://github.com/turrope13/DALVETER/pull/338)): [CI 50156783382](https://github.com/turrope13/DALVETER/actions/runs/50156783382) `in_progress`.
- Следом: отдельные работы по офлайн-Weather, Gear и пользовательскому экспорту.

# Очередь DALVETER 3.0

Начальная точка: [кандидат №041, PR #304](https://github.com/turrope13/DALVETER/pull/304), проверенный код `ad27a3a5cf02040b3d4ce877ef4a6895928538cd`, docs `1912ba771f4221d1a564b95fcff6157c5e1bc5a5`. Каждый результат ниже, кроме явно подписанного исторического доказательства, ещё не является частью проверенного кандидата.

## Текущая проверенная база после повтора

- №043 `be1ae0bcbd43d99335cfa6b90ab85a3676f88588`: [общий PASS на повторе](https://github.com/turrope13/DALVETER/actions/runs/50146305493/attempts/2); сохранять историю первого FAIL.
- №044 `b6e3e3213a8b68d13da78e12439956ae54f2ea53` [#333](https://github.com/turrope13/DALVETER/pull/333) проверяется. Следующий этап на точном PASS, #331 независим.

## Актуальная проверенная база

- №042 / [#326](https://github.com/turrope13/DALVETER/pull/326), точный `9914a150d442ba5717222fb440208d5bdbb5fa0c`; [CI](https://github.com/turrope13/DALVETER/actions/runs/50144518698) PASS. №041 ниже сохраняется только как история.
- №043 / [#327](https://github.com/turrope13/DALVETER/pull/327), точный `be1ae0bcbd43d99335cfa6b90ab85a3676f88588`; [CI](https://github.com/turrope13/DALVETER/actions/runs/50146305493) pending.

## Приоритеты после 22:47 МСК

- 80% усилий на продукт, 20% на среду. №042 заменяет №041 только после полного CI на точном SHA; никакого merge в main автоматически.
- Следом: #322 полярное покрытие офлайн-карт (черновик, 43/43), #321 фиксация гипотезы Journal (доказать реальный сбой синтетически), погодный журнал и доступность Compose в независимых ветках.
- Studio: Compose Preview без упаковки и ACP/MCP отдельно; не запускать Profiler приложения без разрешённого процесса на подходящем устройстве.

## Следующая контрольная точка · 17.12.2026 22:44 МСК

1. Проверить Native Gradle Sync №041 с установленными llama.cpp b4445 и штатным локальным ИИ. Не запускать вторую тяжёлую задачу при низкой RAM.
2. Подтвердить общий CI на точном SHA №042, затем либо назначить новую проверенную базу, либо сохранить отдельно и исправить выявленные расхождения.
3. Проверить Compose Preview без упаковки и ACP initialize отдельно. Графический и программный прогресс учитывать раздельно.

## В работе · 17.12.2026 21:49 МСК

| Приоритет | Направление | Владелец изменений | Первая проверка |
|---|---|---|---|
| P0 | Резервные копии: подмена фото тем же размером | Данные; BackupArchive и его тест ([#309](https://github.com/turrope13/DALVETER/pull/309), RED подтверждён, GREEN 3/3 на d8ce2e2) | Синтетическая замена после preview должна блокировать экспорт, исходник остаётся цел |
| P0 | Локальный ИИ: старая форма и отзыв согласия | Приватность; [#311](https://github.com/turrope13/DALVETER/pull/311), [финальный GREEN 1582 PASS/1 SKIP](https://github.com/turrope13/DALVETER/actions/runs/50131761150) | Два модальных сценария, сохраняются только изменённые поля, отзыв не отменяется |
| P0 | Планировщик: потеря неизвестных полей связей при записи | Планировщик; sidecar и целевые тесты ([#312](https://github.com/turrope13/DALVETER/pull/312), GREEN 9/9 на 9fe35b1 и независимое ревью) | Сохранить побайтовый оригинал расширенного JSON; известные связи читаются |
| P0 | Дневник погоды: редактирование старой записи с пустой связью | Погода; форма и тесты | Проверить прежние NULL MAP / выезда отдельно; новая запись наследует выбор. [#310](https://github.com/turrope13/DALVETER/pull/310), [GREEN 3/3](https://github.com/turrope13/DALVETER/actions/runs/50131512310) |
| P1 | Оффлайн-карты: отклонение невозможного заголовка до SAF-чтения | Карты; [#307](https://github.com/turrope13/DALVETER/pull/307), 17/17 host PASS; кандидат не интегрирован | Синтетический счётчик чтений; данные карт не скачивать |
| P1 | Энциклопедия: Back при пустой панели поиска | Knowledge/UI; [#313](https://github.com/turrope13/DALVETER/pull/313), [GREEN 2/2](https://github.com/turrope13/DALVETER/actions/runs/50131526399) | Compose: первая кнопка/системный Back закрывают поиск, следующий возвращает из энциклопедии |

## Среда и следующая приёмка

- **Android Studio Rabbit 3 — основная IDE** в существующем Codespace, см. лабораторную ветку `lab/cloud-super-lab`. Изолированный Git worktree кандидата [studio/ide-042-kotlin-20261217](https://github.com/turrope13/DALVETER/tree/studio/ide-042-kotlin-20261217), точный `1912ba7`; IDE открыла дерево; [первая правка Kotlin #318](https://github.com/turrope13/DALVETER/pull/318), 18/18 host. Синхронизация без native-профиля проверяется отдельно. штатные инспекции и Compose source previews только если графическая сессия и Gradle Sync пройдут и не приводят к упаковке. Терминал и Actions — вспомогательные. Не держать GUI онлайн без задачи.
- Перезапуск вернул Codespace. Стопор IDE на этом замере: приватный 6080 без процесса и 871 MiB на повторном замере 22:05 МСК (ранее 808–1186 MiB), временный пик 2328 MiB. Отключены дублирующие Java/Gradle в VS Code только для этого workspace, остановлены подтверждённо простаивавшие Gradle 8.9 daemon. [Диагностика ресурсов](https://github.com/turrope13/DALVETER/pull/308). Не убивать чужие процессы: ограничить конкуренцию только собственной сессии, сверить квоту, заново замерить память, затем восстановить один приватный GUI-сеанс без эмулятора.
- ACP OpenCode и Context Mode: предыдущие отдельные протокольные проверки, не живой доступ в IDE. [Gemini #306](https://github.com/turrope13/DALVETER/pull/306) — профиль выключен; не разрешать сетевую генерацию без подтверждённой бесплатной квоты и региона. Неподтверждённых провайдеров не подключать автоматически.
- Крупные этапы после очереди: проверить транзакцию восстановления с доказуемым rollback (публичное восстановление не открывать), карты/офлайн без пакетов, границы производительности, подготовить точные критерии RuStore и перечень проверок, отложенных до разрешённой стадии реального устройства/подписи.
- Приёмка: сравнить пути и точные Git blobs, проверить тесты и GitHub Actions на том же SHA; независимое ревью для рисков данных и приватности. Без автоматического слияния. В работу берётся одна задача на область файлов.
- Почасовой отчёт/возобновление на :45 МСК; сверка восстановления из GitHub не реже каждого третьего тика, сохранять прогресс по мере завершения и при пороге 10%. Не имитировать время работы между тиками; неизвестные лимиты и замеры помечать явно.

Ограничения: 0 ₽, без платных API, смены регионов, DroidBridge, APK/AAB, публикации, секретов и переписывания истории.

- 22:34 МСК: [#314](https://github.com/turrope13/DALVETER/pull/314) 14/14 host GPX; [#316](https://github.com/turrope13/DALVETER/pull/316) 6/6 host и Kotlin compile, точечные DST-hunks поверх #310; [#318](https://github.com/turrope13/DALVETER/pull/318) 18/18 host, реальное изменение в Android Studio. Все три отдельные черновые ветки.
