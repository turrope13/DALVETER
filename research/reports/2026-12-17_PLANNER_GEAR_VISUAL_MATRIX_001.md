# DALVETER UI LAB: Планировщик и снаряжение

17 декабря 2026, 19:54 МСК. База №036 `126622c14b85c8c3a4b187641e5a8cfd27f134d5`, ветка `validation/dot-planner-gear-visual-matrix-20261217`, проверенный тестовый SHA `a3206a00cd2e4231e2d6e41da5376b9f3ed63731`, [GitHub Actions 50105966066](https://github.com/turrope13/DALVETER/actions/runs/50105966066).

- **4/4 методов Compose:** отдельные Planner/Gear × light/dark; **16 PNG**, 16 уникальных SHA-256, 0 пустых, 0 переполнений в 160 видимых раскладках текста. 360×760 portrait, 760×360 landscape и шрифт 100%/200%. Native graphics, Robolectric API34, mdpi, CI UTC. Gear — синтетические позиций «фонарь/карта» с проверкой наименованных чекбоксов, независимого переключения, остатков и состояния. Planner — реальная панель ресурсов с синтетическим планом, раскрытие, редактирование числа участников, доступная через прокрутку кнопка сохранения и ноль непрошеных сохранений.
- CI проверил размер через PNG IHDR, уникальность хэшей, разнообразие цветов и 90% непрозрачных точек выборки. Перед запуском проверен граф JVM, после — отсутствие APK/AAB. Ни исходники приложения, ни существующая матрица Home/Field не менялись. Заменяемых зависимостей, внешних данных, устройств, сети в тесте или платных сервисов нет.
- PNG существовали только в runner temp. Workflow не публикует и не загружает PNG; доступен текстовый список. Для локальной приватной галереи запустить тот же класс `ru.dikora.app.ui.PlannerGearVisualMatrixTest` через `:app:testDebugUnitTest`, передав абсолютный `dalveter.screenshotDir` в **forked Test JVM** через временный init, как описано в [workflow](../../.github/workflows/dalveter-planner-gear-visual-matrix.yml). Сначала проверять сухой граф с `gradle/verify-no-packaging.init.gradle` и `-PdalveterNativeAi=false`. Выход будет в подкаталоге `planner-gear`. Не сравнивать хэши между разными ОС/версиями шрифтов как обязательные goldens без определения эталонной среды.
- Ограничения: захват первый видимый экран лабораторной оболочки с реальными компонентами, а не все прокручиваемые позиции или весь экран приложения. Нет подтверждения TalkBack на телефоне, GPU, экрана в реальной ориентации, относительного контраста, физических устройств или релиза. Android-релиз и APK/AAB NOT_RUN; код продукта не требует отката. Отдельный тест и его донорский workflow можно удалить отдельным ревёртом.

| Файл | Байты | Видимые тексты | Переполнение | SHA-256 |
|---|---:|---:|---:|---|
| planner-light-portrait-100.png | 50422 | 24 | 0 | `fecf5f24f12292d7a43355eafd93a70c3d4a904d55855f8d352b83dbf835213a` |
| planner-light-landscape-100.png | 26069 | 12 | 0 | `708d0fe7eb51c174a13622237a30b510bff2da185217b114cf8a4f2420ab5351` |
| planner-light-portrait-200.png | 62833 | 12 | 0 | `db4071ae1faf14a5e1b1b1f82d672a22bae4117c5807826aee182802e4a87010` |
| planner-light-landscape-200.png | 41857 | 8 | 0 | `4fce368c83be37c8dba67923935a26ab7447d66e54aa7bcb95454220c37dcea9` |
| planner-dark-portrait-100.png | 50373 | 24 | 0 | `30daa4f633d9d64f5269b735067a219fb2f3675c1787db763356edc67988b1db` |
| planner-dark-landscape-100.png | 26002 | 12 | 0 | `f57bccb66e2f22c5b6d1691811feca2cbff088960022f1bc13a0218e4b4694f4` |
| planner-dark-portrait-200.png | 62651 | 12 | 0 | `915669f2d4db970fedd84fba10d23078a9ba38944c02d2376d8ad35a42f85195` |
| planner-dark-landscape-200.png | 41705 | 8 | 0 | `f51cbf4ab1f76183786a6a17df4825bf81a232faf8cbc1fa94d6fc006a0fd285` |
| gear-light-portrait-100.png | 16325 | 6 | 0 | `5f2c6c5ca1d15292b8ae1dc4e9891a026f3a7a77db73cb0fcc1f5a958c13d7ce` |
| gear-light-landscape-100.png | 15411 | 6 | 0 | `0acce6d93a59752bf8cb118f1d5acec5eaa1f634798c602082d59287030ef10b` |
| gear-light-portrait-200.png | 36646 | 6 | 0 | `f0f24ccc67d975cb6507844d5a2d712c1cf6151d471a0bf59de2e07b73641789` |
| gear-light-landscape-200.png | 29647 | 6 | 0 | `339c730f1e108b601bd7996a759cc693fdae47748b60d247eb0fe90670a3ce91` |
| gear-dark-portrait-100.png | 16587 | 6 | 0 | `527216aba5729108cc39287f99f7cc8ed6ebfe6f06bdf176c13ff49079094cde` |
| gear-dark-landscape-100.png | 15648 | 6 | 0 | `a724456305fcdb0ad437040aa25d04bd80319fdfcc4ed74f0505e1b322a336bb` |
| gear-dark-portrait-200.png | 36730 | 6 | 0 | `4d822b7a615491d04b7a9ada45c5c1c10f1dadc874bd4ab9feaf832cf7009194` |
| gear-dark-landscape-200.png | 30069 | 6 | 0 | `3fbc39a2e4bdc73c0d1a12b39dba58023e710bcef44d22b47c36c3a60df4a989` |
