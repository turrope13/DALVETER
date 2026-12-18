# #422: путь к каталогу и закреплённый возврат

[Донор #423](https://github.com/turrope13/DALVETER/pull/423), база MASTER `9562152fb8e04969a3d105093d4c57107529724e`, exact source `3628bb6c5d7ccc1f84d6a0d6086d6f48b473499f`. Исходный Screens.kt blob `9c3339f45700a5e853111052aed3f26fb659a2dc`.

[Android proof #417](https://github.com/turrope13/DALVETER/pull/417) встал на входе гостя; [#420](https://github.com/turrope13/DALVETER/pull/420) подтвердил открытие Drawer и переходы Gear/Search с системным Back, но не подтвердил точку входа Catalog из видимого viewport без прокрутки. Это не доказанные дефекты. Отдельно по исходнику видно: «Все разделы» стояли после 11 строк, а единственный экранный Back каталога после всех карточек. Теперь «Все разделы» расположены сразу после брендинга Drawer; остальные разделы сохранили взаимный порядок, навигационные callbacks не тронуты. Реальный каталог использует шапку с семантическим заголовком и закреплённым «Назад», независимо от прокрутки содержимого. Данные и поиск не менялись.

**PASS** [Kotlin compile и Compose/Robolectric 1/1](https://github.com/turrope13/DALVETER/actions/runs/50246255800/job/154970515255), API 34, 360×600 dp, шрифт 200%, 0 ошибок/пропусков. Реальный виджет входа и реальная каталог-шапка: открыть без скролла, прокрутить подставное длинное содержимое к последней строке, нажать по-прежнему видимый «Назад» и вернуться к меню. Полный Home с репозиториями, реальный каталог с карточками, системное Back/голос TalkBack и физический телефон **NOT_RUN**. Граф проверен dry-run, APK/AAB не создавались, 0 ₽.

Переносить только перечисленные файлы:
- `app/src/main/java/ru/dikora/app/ui/screens/Screens.kt`: `c0d18882360bbd7b9abd6414145423e2e0263988`
- `app/src/main/java/ru/dikora/app/ui/screens/FeatureCatalogNavigation.kt`: `5e8fbd305f23f09e9126290251b4100c6ddaa14e`
- `app/src/test/java/ru/dikora/app/ui/screens/FeatureCatalogNavigationUiTest.kt`: `4e95e7e9611e2a194833fa317f7a26d53099e1f8`

Временный workflow не переносить. Main и integration не менялись.
