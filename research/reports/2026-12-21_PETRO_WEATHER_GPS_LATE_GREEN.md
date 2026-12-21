# DALVETER ТЗ‑14 · обе гонки после ручного выбора исправлены на отдельном кандидате

Точный `07998ebaedfd0b78f889392452a26253c7e9b548`, tree `97b256790ade4cb8de5d1052f09587f76e394c9f`, parent `310559668ef98182e932505c2a0225e6f0ad39c6`. Изменены только `WeatherRepository.kt` и `WeatherScreen.kt`, прежние тесты и условие RED не менялись.

- До: [два измеренных RED](2026-12-21_PETRO_WEATHER_GPS_LATE_RED.md) при получении GPS после нового выбора. После: **3 PASS, 0 FAIL, 0 ERROR, 0 SKIP**, 3 свежих XML, Gradle exit **0**, `BUILD SUCCESSFUL in 5m 44s`. Область `LOCAL_ONLY_NO_OS_EGRESS_ATTESTATION`. Реальные `:app:testDebugUnitTest` с тремя точными методами, не сухой граф, отдельный чистый каталог, четыре проверенных Robolectric JAR, Gradle offline, один worker, APK/AAB не создавались.
- Проверены: выбор Б остаётся на экране при записи поздней C; при независимом повторном входе выбран Б, несмотря на сохранённую GPS-точку C; обычное сохранение именованного/GPS места не уступает несвязанной записи с будущей меткой. Ни один результат не подтверждает реальный Android-процесс или GPS-разрешение.
- **HOLD для объединения с `9de4f16`.** Проверки не покрывают отдельную конкуренцию с действием, которое меняет данные, но не выбор: GPS уже сохранил C и пользователь ставит звёздочку другому месту до публикации ответа. Для неё отдельный test-only `3b477e39`; исходное дерево кандидата остаётся отдельным.

| Набор | SHA-256 закрытого XML |
|---|---|
| `ru.dikora.app.ui.WeatherGpsFavoriteReentryUiTest` | `0adcd7d0eaf33eb6d02b86d84c52f2400eabf2b9f21b0e8709aee6e66161b2e2` |
| `ru.dikora.app.ui.WeatherGpsFavoriteSelectionUiTest` | `a43f66647df5e881063d6d65a3459b82d0f90629f477bd8c0aa814049096de39` |
| `ru.dikora.app.ui.WeatherPlaceReentryUiTest` | `2753c3da3fd484489da5ffce8fac184ddc5ad209dd9bca994974d20e244c2a60` |

## Следующая гонка подтверждена отдельно

На `3b477e39de43944f866d0df698bac393b1eb63ed` / tree `fc48b7abe64c813c30548d677cdc654bf9abebba` один свежий Native Robolectric test `WeatherGpsConcurrentFavoriteUiTest.committedGpsBecomesVisibleWhenUnrelatedFavoriteChangesBeforePublication` завершился ожидаемым продуктовым RED: прямой `$PromotedGpsMissingFromLiveSelection` на L182, `DALVETER_WEATHER_GPS_PROMOTED_LIVE_STALE_V1`, без вложенной причины. Gradle exit **1**, **5m55s**, 0 PASS / 1 FAIL / 0 ERROR/SKIP. SHA-256 закрытого XML `c0a6fe51f73c6dd4071e1bad8f57da887eab5f09bb721c9fff8a7d6906f16667`.

Сценарий дождался записи C, удержал только доставку подтверждённого результата экрану, отметил другое место избранным реальным действием и сравнил выбор до/после независимого повторного входа. На текущем экране остался А, при повторном входе выбралась C, звезда Б сохранилась. Это не опровергает три зелёных теста другой ветки; показывает самостоятельную гонку и обосновывает дополнительную узкую правку. Синтетические данные, локальный Robolectric, не реальный холодный Android-процесс. Сырые данные и APK не публиковались.

## Четыре подтверждённых случая на точном потомке

`98fac103c4dadebbeb06f63fc2366d756ccada15` / tree `1b4e8c68e103b974d3913ca8d0682c6ffcc5bd48`, direct parent `3b477e39`. Шесть строк в WeatherScreen: после существующего успешного перечитывания принять подтверждённое GPS-выбирание, только если живой token не менялся, снимок не заменён новым действием и подтверждённый ID однозначно первый по тому же правилу повторного входа. Ни новых чтений и записей, ни сетевого запроса. Все четыре теста побайтно прежние.

Реальный чистый `:app:testDebugUnitTest` четырьмя точными фильтрами, Gradle exit **0**, `BUILD SUCCESSFUL in 5m 32s`, **4 PASS, 0 FAIL, 0 ERROR, 0 SKIP**, четыре свежих XML. `LOCAL_ONLY_NO_OS_EGRESS_ATTESTATION`; один Gradle worker, локальные проверенные SDK/JAR, APK/AAB не создавались. Подтверждены открытый экран, независимый повторный вход, прежнее обычное ранжирование и один сценарий с отмеченным избранным до завершения GPS.

Две последовательные несвязанные мутации при перечитывании, отдельный случай выбора Б=C, устаревший permission callback и реальное завершение процесса Android всё ещё не покрыты. Не переносить результаты на `9de4f16` и не закрывать ТЗ‑14 целиком. Сырые XML/логи не опубликованы.

| Набор | SHA-256 свежего XML |
|---|---|
| `ru.dikora.app.ui.WeatherGpsConcurrentFavoriteUiTest` | `a185830f4d2d3af60c558ae3408e2e9a445f24a60ebcdb91c47a014d3e72ffbf` |
| `ru.dikora.app.ui.WeatherGpsFavoriteReentryUiTest` | `765f245cf5275186a84a8fd81a28a171fbd1f9a7786617c83c0bce9f7ca9dfb1` |
| `ru.dikora.app.ui.WeatherGpsFavoriteSelectionUiTest` | `f87abf61ffcaf97324a89552288b0d8c0f6d5c533e1cf76fbef48a72e857c2ed` |
| `ru.dikora.app.ui.WeatherPlaceReentryUiTest` | `e75ca7d47e880e879fa57b74cb6af69479f6a925e7afd5fc55d429021f0b3c3e` |

## Вторая несвязанная отметка: измеренный отдельный RED

`ad7f57fbfd238db3b467ef88e19055bb7d9f8849` / tree `632858ab650bff0455f9abca14370e4d8bbffde9`, sole parent `98fac103`, добавлен один тест, production и предыдущие четыре проверки неизменны. `WeatherGpsSecondFavoriteDuringReloadUiTest.committedGpsBecomesVisibleWhenSecondUnrelatedFavoriteChangesDuringReload` действительно выполнился: **1 EXPECTED_RED, 0 PASS / 0 ERROR / 0 SKIP**, Gradle exit **1**, **5m13s**. Верхний тип `$PromotedGpsMissingAfterSupersededRead`, прямой L223, точный `DALVETER_WEATHER_GPS_PROMOTED_LIVE_STALE_DURING_READ_V1`, нет cause/suppressed. SHA-256 закрытого XML `4b690e214e69bd1fc15155caf2fa39cdf0d42cbd20e308be6882c21a411e9894`.

До L223 обе звезды подтверждены в настоящем синтетическом хранилище и на UI, C сохранена и видна после независимого повторного входа. На открытом экране остался A после позднего ответа перечитывания. Это подтверждает отдельное окно между двумя изменениями, не отменяет предыдущие 4/4. Локальный Robolectric, `LOCAL_ONLY_NO_OS_EGRESS_ATTESTATION`; Android-телефон/новый процесс не проверялись. Сырые XML/логи и данные пользователей не публикуются.
