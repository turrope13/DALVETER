# DALVETER · fix/phone-local-data

База 9e49c54cab6221153333bf6e62e6b834afd32909 (Actions 50462183788), интеграция b4a1bfc (50288535359). Ветка 5f92ef1 добавляет только лабораторный mock. Из DALVETER-test-builds a06669804846262aab239098ba6d336f29fd92a5 по test-offline-field-guide-device.yml восстановлен 9fac67c. Проверка git rev-parse 9fac67c^{tree} = 6c1fe00f42e3e574ee2bbdb45d825e4460c05868. Прогон 50588156313 относится к этому дереву, не к новым правкам.

0b43987 · Kotlin 2.0.21, bash scripts/local/check-privacy-search.sh — до исправления 4 новых ошибки, после 66/66. Проверены маскирование координат для AI и поиска, предупреждение при обмене.
Нет /dev/kvm и телефона. Приёмка не пройдена.

7422e08 · FieldAdvicePolicyTest, JUnitCore 4.13.2 — 2/3 красных до, 4/4 зелёных после добавления продолжения. Ограничение по русским словам эвристическое. Оба пути AiRepository проверены по коду, нужен тест с моделью.

6bb89825ed0fd2a576a4629323cc974097f16a03 · исходники, дерево 4731f008f9cddb5c04ed262279448c8c6221c614. Кнопка справки, карта/GPS и маркировка модели. JDK 17, Android 35, Gradle 8.9, bash scripts/ci/cache-robolectric-sdks.sh (4 SHA-512 OK). Компиляцию с 2 ГБ остановили из-за переполнения кучи, использовали одну JVM.

```bash
dv_check() {
  bash gradlew --max-workers=2 -I gradle/verify-no-packaging.init.gradle -Dorg.gradle.jvmargs="-Xmx5000m -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8" -Pkotlin.compiler.execution.strategy=in-process -PdalveterNativeAi=false "$@"
}
dv_check :app:testDebugUnitTest --tests '*AiAssistantDraftUiTest.offlineGuide*' --tests '*HomeRegionSettingTest' --tests '*FieldAdvicePolicyTest' --tests '*SensitiveTextPolicyTest' --tests '*FishingMethodsGuideTest'
```

PASS 12/12, в том числе Robolectric API 34 — смена/сброс региона, черновик без создания истории, оба пути отказа с повторным чтением истории. Это не перезапуск процесса. Компилятор предупреждает о nullable peek в NearbySavedPlaces.kt:52,54 (limit проверен).

Проверки на той же ветке
- python3 -B -m unittest discover -s scripts/local -p test_journal_sqlite_audit.py — 12/12.
- python3 scripts/local/check-starter-basemap.py — 7/7, включая обе стороны ±180°. python3 -B scripts/local/test_map_wrap_contract.py — PASS. Это хостовые проверки.
- https://download.mapsforge.org/maps/v5/russia/ — curl -fsS --max-filesize 512 -r 0-511 и -r 512-1023 с If-Range для far-eastern-fed-district-2.map дали 206 и ETag "620cce9b-661b40c201d50", 1645006491 байт. У -1.map.old тот же диапазон долгот 105.321900…180 (struct.unpack_from(">iiqqiiii", header, 20)). Нет подтверждения западных долгот Чукотки, полного хеша и разрешения на массовую загрузку. В приложение загрузку не включали.

## Срез для архива

- 6bb8982, dv_check --continue :app:testDebugUnitTest :app:lintDebug — полный запуск без разделения классов не зелёный. На момент среза минимум 19 неуспешных тестов, Lint не подтверждён. Воспроизведены отдельно AiAssistantDraftUiTest.restoresSeparateDraftsAndClearsOnlyTheSentDraft (строка 148, после отправки остался черновик) и StarterBasemapOverviewUiTest (строка 61, поле поиска не появилось). Есть сбои WeatherExplicitRecheckUiTest, WeatherMapRefreshUiTest, WeatherHeadlessScreenMatrixTest и AppNotIdle в тестах маршрутов.
- e9bfb90 · после двух сбоев KnowledgeSearchPanelBackTest поле поиска закрывается с фильтрами. Отдельная компиляция KnowledgeScreen.kt Kotlin/Compose 2.0.21 с собранными классами и JUnitCore Robolectric API 34 — 2/2. Для повтора dv_check :app:testDebugUnitTest --tests '*KnowledgeSearchPanelBackTest'.
- Следующий шаг — проверить доступность кнопки отправки после восстановления двух черновиков, затем поиск на карте и состояние источника погоды в acceptancepilot. Повторять регресс с разбиением из .github/workflows/*super-lab*. Проверка на одном Android-кандидате, модель, реальный запрос, перезапуск, крупный шрифт и TalkBack остаются открыты. Архив исходников не является релизом.

## Срез интеграции Петра · 20.12.2026

- **Замороженные исходники:** [`a28df30e785680366023fd6aee92583c6b74b0ef`](https://github.com/turrope13/DALVETER/commit/a28df30e785680366023fd6aee92583c6b74b0ef), Git tree `d5932021c4fed65af283c73105e7093ac9f06fdc`. [`66a74b1`](https://github.com/turrope13/DALVETER/commit/66a74b167c5630a6383a6ba54fdfbd503060a663) добавил только отчёт №004. Этот контрольный коммит также меняет только документацию. Дизайн отдельно: исходник Home [`fc85c50`](https://github.com/turrope13/DALVETER/commit/fc85c50ded8395c78ca9d787330bcff3c1ee2495), [статус снимков и проверок на `6ea9afd`](https://github.com/turrope13/DALVETER/blob/6ea9afdb655837411a1845ff80f6e6a70e3eb58c/research/SCREENSHOT_TEST_STATUS.md). Дизайн не входит в эту проверку.
- **Точный `a28df30`:** после восстановления бесплатного инструментария на облачной машине компиляция приложения и тестов **PASS**. В локальной дымовой проверке девяти классов **36/37**: ИИ 16/16, карта 2/2, профиль и резервная копия 3/3, погода 15/16. Ноль пропусков и ноль JUnit `errors`; одна неуспешная проверка.
- **Неуспешная проверка:** `WeatherHeadlessScreenMatrixTest.missingDark200` (строка 79), `ComposeTimeoutException` через 10 секунд ожидания текста о недоступности прогноза. Причина не установлена; стабильность не подтверждена. Исходный XML сохранён, в очереди один отдельный повтор этого теста без изменений.
- **Ранее и отдельно:** на `f4381b82` Debug Lint PASS (0 ошибок, 123 предупреждения, 30 информационных замечаний); шесть из 16 целевых проверок не прошли. Изолированные результаты следующих срезов: ИИ 16/16, погода 16/16, карта 2/2, резервная копия 3/3 в JUnit при завершении оболочки с кодом 130. Это не результаты единого прогона и не основание объявлять интеграцию зелёной.
- **Открыто:** полный регресс и Lint для замороженного кандидата **NOT RUN**. Отдельный погодный тестовый патч ещё в работе и не закоммичен; подтверждения центральным прогоном нет. Новых APK/AAB нет. Телефон, TalkBack, фактические пиксели официальной офлайн-карты Калининграда и рабочий сценарий Qwen на устройстве не приняты. Предыдущий запуск карты подтверждает только импорт и сохранение активной карты. Полное восстановление данных осознанно выключено.
- **Среда работы:** GPT‑6.2 Astra Ultra прошла контрольный запуск изолированного субагента; это не результат тестов DALVETER. GPT‑6.3 Astra проверяется отдельно периодически, [issue #68860](https://github.com/openai/codex/issues/68860) не закрывает вопрос доступности запуска.

Циклы: [№001 База и CI](reports/2026-12-20_PETRO_BASELINE_001.md) · [№002 Android-база](reports/2026-12-20_PETRO_BASELINE_ANDROID_002.md) · [№003 ИИ и погода](reports/2026-12-20_PETRO_AI_WEATHER_003.md) · [№004 Карта и резервная копия](reports/2026-12-20_PETRO_MAP_BACKUP_004.md).

## Повтор совмещённой проверки · 20.12.2026

Без изменений на точном [`a28df30`](https://github.com/turrope13/DALVETER/commit/a28df30e785680366023fd6aee92583c6b74b0ef): отдельно `WeatherHeadlessScreenMatrixTest.missingDark200` **1/1**, весь погодный класс **8/8**, повтор всех девяти целевых классов **37/37**. Gradle завершился с кодом 0: нет пропусков, ошибок и неуспешных проверок. APK/AAB не созданы.

Исходный результат **36/37** сохранён выше. В повторах тайм-аут не воспроизвёлся; причина и долгосрочная стабильность не установлены. Полный JVM-регресс запущен с ограничением времени; затем отдельно планируется Debug Lint. Проверки на телефоне нет.

## Полный локальный JVM-прогон и Debug Lint · 20.12.2026

Обе проверки выполнены на точном [`a28df30e785680366023fd6aee92583c6b74b0ef`](https://github.com/turrope13/DALVETER/commit/a28df30e785680366023fd6aee92583c6b74b0ef), дерево `d5932021c4fed65af283c73105e7093ac9f06fdc`. После прогонов отслеживаемые исходники не изменились; APK/AAB не найдены.

- **Полный JVM: FAIL.** За 1 мин 38 с получено 346 XML-отчётов JUnit: **1 801 PASS, 1 FAIL, 1 SKIP, всего 1 803**. Единственный FAIL: `StarterBasemapOverviewUiTest` в отдельном представлении карты 480×1050, строка 61; поле поиска не появилось за 5 секунд после нажатия. Оба теста карты через рабочую оболочку приложения прошли, но не закрывают этот отдельный сбой. Погодный `missingDark200` в полном прогоне прошёл. `RealQwenInferenceTest` пропущен из-за отсутствия нужного GGUF: результат ничего не говорит о работе модели на устройстве.
- **Debug Lint 8.7.3: PASS.** Отдельный `:app:lintDebug` завершился с кодом 0 за 7 мин 15 с: **0 ошибок, 116 предупреждений и 30 информационных замечаний**. SHA-256 XML: `ffa0678992a671c3997ec24f910cfd672834c1849132961bfee2575474f082cf`.
- Диагностика поиска на неизменённых исходниках в обоих вариантах запуска ещё идёт; подтверждённого результата или причины нет. Физический realme и пиксели официальной офлайн-карты не проверялись.

## P0: новое восстановление среды · 20.12.2026

[Отдельный протокол P0](reports/2026-12-20_PETRO_P0_COMPLETE_RECOVERY.md). Исторический полный результат выше сохранён; новый диагностический SHA `d955c7f` проверяется отдельно. Новые проверки до Android: 321 Python-тест, 7 географических примеров и одна проверка переноса карты прошли. Это не новый полный JVM-прогон.

P0 evidence after the first checkpoint: new hosted fallback [attempt 1](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50627439557) no tests (official download stage blocked); distinct [attempt 2](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50628119280) also blocked before JUnit: guarded AGP graph exit 1 during network resolution; Robolectric API 34/35 both official origins HTTP 302, no JARs accepted. Independently [forest asset archive](https://github.com/turrope13/DALVETER/commit/78657208a0da890d8c560cc53af81080189fa45a) exact candidate 43/43 knowledge and 463 selected Python tests, no app adoption. Cloud scratch lost after recovery; toolchain logs preserved while session contents not guaranteed. Full Android/Ndk/AVD/APK gates remain pending. See [P0 technical checkout evidence](reports/2026-12-20_PETRO_P0_COMPLETE_RECOVERY.md).

## Real mirror-backed Android compile and two offline map tests · 20.12.2026

[Hosted evidence](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50632089701/job/156232970473), exact diagnostic source `d955c7f34f3ab13eed70a466cac9f8dd064603ad` / tree `3d172ef49f6916f478317987987176a4996eac6e`. Gradle mirror flag=1 and Google Maven verified, AGP resolved, Android Kotlin/KSP/resources/test compile succeeded, one nonempty `R.jar`. Offline `StarterBasemapOverviewUiTest` **1 PASS native / 1 FAIL default / 0 SKIP**, 480×1050 dp; fresh XML SHA-256 `ce4fb1b52be6ab9ac9a53222411f331834b57cd3633567b5620e0184389270db`. Exact failing phase not yet proven. This does not replace the historical full regression baseline, produce a reusable cache, or prove emulator/physical/APK. [Detailed current receipt](reports/2026-12-20_PETRO_P0_GRADLE_MIRROR_RUN.md).

## Exact map, journal and AI integration · 21.12.2026

[App 05c0330](https://github.com/turrope13/DALVETER/commit/05c0330391ef45344b68a03723e17f6c64519d4b), tree `d68270d317d5017e9fe4df666e783313a97fa1cd`: [fresh offline standard-runner receipt](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50692540854/job/156422869005) **14 PASS, 0 FAIL, 0 ERROR, 0 SKIP** on this exact tree. Compact map 4, journal storage 5, journal dialog 1, assistant history/draft 3, prompt privacy 1. No APK, no real Android or Qwen, no full regression or release. [Exact detailed receipt](reports/2026-12-20_PETRO_RESTART_002.md). Next distinct gap: bounded synthetic weather regression and current Android 35 provenance prerequisite; never reuse an old pass as deployment proof.

## Exact Gear & Weather candidate results · 21.12.2026
- Gear archived candidate [984832e1](https://github.com/turrope13/DALVETER/tree/archive/petro-gear-quantity-unverified-20261221), tree `b369c07591a1852102daa111f211eb4243185e89`: [fresh offline API34 Robolectric](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50725304457/job/156526643869), **4 PASS, 0 FAIL, 0 ERROR, 0 SKIP**, including fractional-quantity rejection without overwriting existing Gear. Archive branch name predates this targeted verification; no entire-archive, device, public restore or release status changed.
- Weather archived candidate [f2935ae4](https://github.com/turrope13/DALVETER/tree/archive/petro-weather-selection-partial-20261221), tree `da18d3ef50421c70e45e5f32480e743bda9c1444`: [fresh offline API34 Robolectric](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50719829916/job/156509258918), **5 PASS / 1 FAIL**. Exact former favorite/cache RED passes; original foreground STOP/retry case fails unclassified. Not merged. Bounded follow-up [50726213980](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50726213980) runs only that case with identical original actions and case-specific stage labels, no product delta.
- Test candidates and runs are not combined regression. Android35 instrumented/device, Qwen device latency/quality, APK, exact current full JVM and Lint still unverified; [complete receipts and recovery information](reports/2026-12-20_PETRO_RESTART_002.md).

## Полная офлайн-регрессия JVM · 21.12.2026

Точная версия [`05c0330…`](https://github.com/turrope13/DALVETER/commit/05c0330391ef45344b68a03723e17f6c64519d4b), дерево `d68270d317d5017e9fe4df666e783313a97fa1cd`: [полный свежий CI](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50735918097/job/156560031436) — **1 816 PASS, 2 FAIL, 0 ERROR, 1 SKIP, всего 1 819**. 349 классов, все 4 Robolectric JAR подтверждены по длине и SHA-512, реальный Gradle exit 1. Не прошли `StarterBasemapOverviewUiTest.firstOpenShowsBundledGeographyWithoutPersistingNetworkOptIn` и `StarterMapRootPointerProbeTest.defaultRootProbe`, пропущен реальный тест Qwen. Код и дерево точны до и после, APK/AAB не создавались. Отдельная стадия инвентаризации, не выполнение [50732586714](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50732586714), ранее обнаружила те же 1 819. Точная фаза двух сбоев, Android 35/realme и релиз не подтверждены.

На точном `05c0330391ef45344b68a03723e17f6c64519d4b` / tree `d68270d317d5017e9fe4df666e783313a97fa1cd`: [реальный офлайн Android Lint](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50753577582/job/156615841643), контроллер `3a157416ad316a25071a15d14e209c0396b4b5f4`, attempt 1, `READY/SEAL_OK`, **PASS: 0 ошибок, 0 fatal, 116 предупреждений, 30 информационных**, SHA-256 отчёта `e79d11bce912997545f84031b6bcfca3e8e36c328470e3fbc528bc0e48fed1ab`. Два JVM-сбоя карты остаются; офлайн Lint не подтверждает их исправление, Android 35, APK или готовность к релизу. [Подробная квитанция](reports/2026-12-20_PETRO_RESTART_002.md).

## Узкие подтверждённые прогоны · 21.12.2026
- [Архивный кандидат 902f75e2](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50759594880/job/156635389110): exact offline **15/15 PASS, Gradle 0** (1 MAP merge, 4 Gear, 9 справка JVM, 1 справка Robolectric API 34). Три проверки исходников и дерева, без APK/AAB. Не полный restore, Qwen, устройство или релиз.
- [Вход на карту a855d6dd](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50757840583/job/156629645235): свежие **1 Native PASS / 1 Default FAIL / 0 SKIP / 0 ERROR**, Gradle 1. В Default после одного тапа всё ещё выбрана «Главная»; сценарий не проверял нажатие поиска карты и не устанавливает причину или поведение телефона.
- [Четыре диагностики вкладки карты 90bb9956](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50761731467/job/156642521950): **3 PASS / 1 FAIL**, Gradle 1; в Default падает только инъецированное касание, прямое действие вкладки проходит. Native проходит в обоих режимах. Точная причина касания и поведение Android не установлены.
- [Серийный CI карточки «Мои планы»](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50763165625) поставлен в очередь: точные база и компактный кандидат, 320dp / системный шрифт 200%. Результата ещё нет.

## 21.12 · 12:38 МСК
Точный объединённый кандидат `b53d39afaebc1f11561e22d97e899a85f6a8bab2`, дерево `438534f9413de85ae34ed26feef25e162ab4e5ae`: [офлайн 17/17](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50770822928/job/156672794369), Gradle 0: слияние мест 1, запись Gear 4, JVM-справка 9, Robolectric-справка 1, Home 2. Три проверки исходника/дерева, APK/AAB 0. Не зачёт полного restore, нового Gear MERGE, устройства или полной регрессии. [Исходные тесты карты](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50766383502/job/156658025397) на 05c0330 — 2 Native PASS, 2 Default FAIL на ожидании панели после касания; корневое касание и вызов обработчика различать.

## 21.12 · 13:30 МСК
- Исправление слияния снаряжения под блокировкой хранилища: [донор c4e50f01](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50772712332/job/156679119681), 6/6 PASS, Gradle 0: 4 записи и 2 MERGE. Это не включает побочные настройки, полный restore или проверку телефона.
- Точный объединённый кандидат [050aa607](https://github.com/turrope13/DALVETER/commit/050aa60761b6c4a0dd88ee9d63c34451b50f6c02), tree `1dc79bbe8f3d5924cb42fc53190683f19c711e07`: поверх b53d39a перенесены только два файла Gear. Публичный restore выключен. Проверка 19 уникальных сценариев [50780917554](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50780917554) началась, итог ещё не подтверждён. Контроллер `5856fac37cd677a4544bb08c248b60b318ca284f`, attempt 1; исправленный отключённый предшественник `94d8273`.
- Погода/GPS: [парная диагностика 50776028394](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50776028394/job/156690255093) на `1336e0b3861dcc2f5f897d197ea88cc4f29aa302` / tree `d0143d630a326faafc3327bb98f74f200a9b03a8` дала 1 PASS, 1 FAIL, 0 SKIP/ERROR, Gradle 1. Без явного прогона очереди основного потока ожидание записи падает; один прогон даёт ожидаемую запись. Это различие в Robolectric API 34, не диагноз устройства. Отдельный [кандидат кэш-погоды](https://github.com/turrope13/DALVETER/commit/1e7e9e679f00f26177e311464e749340e4b8a3e0) читает кэш при открытии и смене места, оставляет запрос по явной кнопке. RED/GREEN NOT RUN.
- Следом: подготовленные, выключенные сценарии [панели карты](https://github.com/turrope13/DALVETER-test-builds/commit/088231b5ef4220654263a91d2dd92430566c000f) и [ярлыка «Офлайн-карты»](https://github.com/turrope13/DALVETER-test-builds/commit/8d432937b30e28a5abd649b8c486b3b5ac3347d8). Не запускать вторую тяжёлую проверку параллельно с 19. Нового APK/Android 35 нет; 0/28 полностью принятых пунктов.
