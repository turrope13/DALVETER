# DALVETER · главная и явный прогноз, точный интеграционный тест

**32 PASS, 0 FAIL, 0 ERROR, 0 SKIP**, 11 свежих XML, Gradle exit **0**, `BUILD SUCCESSFUL in 5m 20s`. Область: `LOCAL_ONLY_NO_OS_EGRESS_ATTESTATION`.

- App commit `70e15fe3798420fa55b0e440d757f6a689b2a3b8`, дерево `5abe3feef34067b894f5c22c5fa11e056ba023f0`, первый и единственный родитель `336c1435ebecb49ac98e2deebbcd89581deea3c2`. Включены только пять проверенных файлов кандидата `968e0a26` (два source, три test). Унаследованы Home, данные архива и прежние тесты.
- Свежий чистый каталог, JDK 17 / Gradle 8.9 / AGP 8.7.3 / SDK 35 / четыре проверенных Robolectric JAR. Сначала граф без APK, затем действительный `:app:testDebugUnitTest` с 32 точными `--tests`, `--offline --no-build-cache --no-configuration-cache --no-parallel --max-workers=1 -PdalveterNativeAi=false --rerun` и проектным запрещающим упаковку init-скриптом.
- До прогона сверены все 11 Git blob и имена каждого метода; SHA-256 манифеста `dd31e3d9db8f23a224d83395ec3c09247baf0b87ed39b685327bd108f9441597`. После прогона подтверждён тот же чистый SHA/дерево, нет APK/AAB. XML по времени новее старта и точны по имени, suite, 32 уникальным методам, статусам и числу результатов. SHA-256 локального журнала `b75c4301be7a8cd77539fb602f8708a7912b644a32ad145902f95ca5ce1d3bb0`, сценария `ed51f5d2e7cb3fc67a59dda74957a37f9b1e268858956594b845628cbe2bb46e`.
- Охват: прежние 20 (доступность главной, резервные операции карты/снаряжения, офлайн-справка), плюс 12 погодных сценариев (явное обновление, холодное открытие, смена места, проверка часов, старый кэш и доступность карты).
- Это не полная JVM-регрессия, не живая погода MET, не Android/TalkBack, не одновременная проверка новой семантики компаса на дочернем SHA. Исходные XML/журнал не публиковались. Пункты ТЗ полностью не закрыты.

| Набор | SHA-256 свежего XML |
|---|---|
| `ru.dikora.app.data.ai.FishingMethodsGuideTest` | `97f500df4ac3275bcafca8d2ac8eafdb3bfc7742532a7559e97756b2478d02b7` |
| `ru.dikora.app.data.backup.BackupGearMergeSafetyTest` | `c4312dbdb2a78c0c72bda819bfc45e283b5babae8ea1c14c13ee64fbab1a9a4f` |
| `ru.dikora.app.data.backup.BackupGearWriteReceiptTest` | `cd3acb7697957631369bbc38aeedfaf4670ae39c11e6d4b09cde45682fbbef15` |
| `ru.dikora.app.data.backup.BackupMapMergeReceiptTest` | `abdb7f63b5e7ee7e1e0d9aa864535a13aa1774653aa78ac66957a3e182ba8ba3` |
| `ru.dikora.app.ui.AiAssistantDraftUiTest` | `2856e93e767b90e48b18d206bd729088bc23cf0ffb06cc34a8feceedf9b3fa42` |
| `ru.dikora.app.ui.HomeMyPlansAccessibilityTest` | `661093e52c7fd6683f7c01e5a07076d88951bd5aa17c50a66936e47fbc410b67` |
| `ru.dikora.app.ui.HomeOfflineShortcutAccessibilityTest` | `5179874c72c3ac2b8a7a03aa185e50e0ee49bb2c03fceab8cbaed7b28aee172f` |
| `ru.dikora.app.ui.WeatherExplicitRecheckUiTest` | `8db3bc2f997c7a3836b4562539cd37b7460c92739954453a8264cb22563edb86` |
| `ru.dikora.app.ui.WeatherForecastClockRollbackUiTest` | `f922807ae162589d4d5d75ef8b8420e49c905821d7b09b5adecdce3a67c66109` |
| `ru.dikora.app.ui.WeatherForecastFallbackUiTest` | `eccf482e12852e3eea7f7ea7e53f85833f71ba43ca92491ba5e92089bfa0f153` |
| `ru.dikora.app.ui.WeatherMapRefreshUiTest` | `b55be47ab60b77686f0272e71fc4cabb95a81a6417f9eb6d904ff7f743313f06` |
