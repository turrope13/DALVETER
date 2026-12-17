# DALVETER — «Назад» закрывает пустую панель поиска энциклопедии

17.12.2026, 21:58 МСК. Ветка `validation/dot-knowledge-search-back-20261217`, база №041 docs `1912ba771f4221d1a564b95fcff6157c5e1bc5a5` (продукт `ad27a3a5cf02040b3d4ce877ef4a6895928538cd`).

В корне каталога с открытым пустым поиском экранная стрелка сразу вызывала выход из энциклопедии, а Android Back не обрабатывался диалогом экрана. Теперь оба действия сначала закрывают открытую пустую панель; следующее нажатие возвращает на прежний экран. Приоритет возврата из статьи и подборки, очистка активного запроса/фильтров, показ галереи и работа определителя не менялись. Локальные данные, контент, лицензии, разрешения и зависимости не затронуты.

- Код `app/src/main/java/ru/dikora/app/ui/screens/KnowledgeScreen.kt`, тест `app/src/test/java/ru/dikora/app/ui/screens/KnowledgeSearchPanelBackTest.kt`, один синтетический локальный материал.
- RED `6b032d269ca87ff873b668d5aea7c8c570901812` [50130398191](https://github.com/turrope13/DALVETER/actions/runs/50130398191): оба Compose теста ожидаемо FAIL (тулбар передал выход, системный Back не оставил экран каталога).
- GREEN `ce7b6d0ac230dcaefa5ef45599a9072bb1d5e9ae` [50131526399](https://github.com/turrope13/DALVETER/actions/runs/50131526399): 2/2 Compose/Robolectric API 34 PASS, 0 FAIL/SKIP. Kotlin compile, граф и отсутствие APK/AAB PASS. Физическое устройство, gesture runtime/TalkBack и общий CI нового кандидата NOT_RUN.
- При интеграции переносить только код и тест, не узкий workflow, и прогнать общий exact CI; откат — revert продуктового хунка, миграций нет.
