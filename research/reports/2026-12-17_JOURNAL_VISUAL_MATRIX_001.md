# DALVETER UI LAB — журнал: пустой и активный выезд

17 декабря 2026, 20:15 МСК. Основа №037 `d16fd567283fd04a2b749ef1b8219d124b3ea649`, точный тестовый SHA `767144a2407ea6658ac3ccbc019e695f0d2410d0`, [Actions 50110242181](https://github.com/turrope13/DALVETER/actions/runs/50110242181). Только новый тест/изолированный workflow/отчёт. Без изменений продукта, галереи, личных данных, устройства, APK/AAB или новых зависимостей.

**Итог: 2 PASS / 2 FAIL (реальная регрессия в одном элементе).** Оба пустых сценария прошли. В обоих активных сценариях на портрете 360×760 при 200% обрезается надпись кнопки «Пауза»: доступная область текста **66×38**. Это **одна причина**, отражённая в двух темах и в двух совпавших позициях захвата в каждой (4 наблюдения из 404 раскладок). Альбом 760×360 и портрет 100% это переполнение не показали. Сохраняем ворота FAIL; в продукте ничего не меняли, этот результат не green.

На действительном JournalScreen в каждом кадре достигнуты реальные интерфейсные условия: в пустом сценарии видна пустая история и доступна «Начать выезд», в активном синтетический выезд, «Пауза» и «Подробнее» достижимы, в шапке две независимые вкладки с выбранной «История». Статусы кнопок проверялись без изменения записи. Неизменность исходной единственной активной записи и отсутствие событий/фото подтверждены точным сравнением в Room in-memory. Затем сработало отдельное визуальное ограничение. Это не испытание старта/паузы/сохранения на телефоне.

32 PNG в runner temp прошли проверку IHDR, хэшей и палитры: 26 уникальных PNG всего, все 16 сфокусированных уникальны. Повтор отдельных кадров header/state допустим, если они поместились в одном viewport без смещения. PNG **не публиковались** и не загружались в Actions. Строки первый видимый viewport + точное подведение к тестируемой карточке, не весь экран во всех сценариях и не физический TalkBack. Для локального приватного вывода использовать `dalveter.screenshotDir` в forked Test JVM и `:app:testDebugUnitTest --tests ru.dikora.app.ui.JournalVisualMatrixTest` после сухого графа с `gradle/verify-no-packaging.init.gradle`/ `-PdalveterNativeAi=false`; подкаталог `journal`.

[Первый прогон 50109183612](https://github.com/turrope13/DALVETER/actions/runs/50109183612) также дал 2 FAIL активных сценариев, но вторичная проверка не нашла отчёт из-за неверного подкаталога. Вторая попытка меняет **только** чтение/вывод CI; сохранила обе исходные ошибки и сделала их наблюдаемыми. Граф JVM и отсутствие пакетов проверены, общий CI и выпуск NOT_RUN. Следующее продуктовое исправление — разнести или адаптировать две горизонтальные кнопки при недостатке ширины, проверить не только «Пауза», но и более длинное «Продолжить», сохранить минимальные зоны нажатия и повторить ту же матрицу.

| Кадр | Байт | Текстовых раскладок | Переполнение | SHA-256 |
|---|---:|---:|---:|---|
| empty-light-portrait-100-state.png | 47868 | 18 | 0 | `e2ccf2c250401efaa3507341d3f1ac468de15c38a356166c637e901fb2f01f7b` |
| empty-light-portrait-100-header.png | 47868 | 18 | 0 | `e2ccf2c250401efaa3507341d3f1ac468de15c38a356166c637e901fb2f01f7b` |
| empty-light-landscape-100-state.png | 28985 | 8 | 0 | `afd270b9c77c26a8404b85cbbe8fec237c7f07c198a823bffe2e064d0695f1dc` |
| empty-light-landscape-100-header.png | 131500 | 12 | 0 | `52848e3e446dbed9d556d1e9dd5dbca2e5be970aee06095427468db59bf7378f` |
| empty-light-portrait-200-state.png | 54576 | 8 | 0 | `fdd308f7cdcefc14c807dc189d4c6b7e7f88c25fa24869173f994823d5e16aba` |
| empty-light-portrait-200-header.png | 57269 | 15 | 0 | `fa14cf66788ca12a87518c9e46cac351793d2f8e86836ae6ef29d6fe0f180bfb` |
| empty-light-landscape-200-state.png | 36176 | 5 | 0 | `e18c51b172dd4157795b1ba0c115592113e13e7303851ca6923b9f860dcdf2b7` |
| empty-light-landscape-200-header.png | 35039 | 12 | 0 | `9bab79bb40551798bddb9d4ff7847665ddc42cf81d3d35d55218d77b59630a13` |
| empty-dark-portrait-100-state.png | 47776 | 18 | 0 | `d59eb11048180ee660ca226bc1f11c2921b1cf186ec98c8028a65ea67991dedd` |
| empty-dark-portrait-100-header.png | 47776 | 18 | 0 | `d59eb11048180ee660ca226bc1f11c2921b1cf186ec98c8028a65ea67991dedd` |
| empty-dark-landscape-100-state.png | 28886 | 8 | 0 | `e546ebb25e40b70984eb8a07a0f8830085240ed801399ebf4922c2da660d1a76` |
| empty-dark-landscape-100-header.png | 128844 | 12 | 0 | `cfe9146f9331e99ac3c3d91181c58cc3ca1ac2d2582d4f655d4cd331e2c25418` |
| empty-dark-portrait-200-state.png | 54666 | 8 | 0 | `dca27c1f0c0b7e836799fa097d4788165170eb819986e828dd0dc86c4bbbe80e` |
| empty-dark-portrait-200-header.png | 57160 | 15 | 0 | `8ac90736479b56a30040cd596be32130cd1a07626f58becbb9b6200c7ad035a5` |
| empty-dark-landscape-200-state.png | 36392 | 5 | 0 | `8cd8e697a385d521f055524dde0b57cb3ac8af1e48e732a2a94b092adcecd23c` |
| empty-dark-landscape-200-header.png | 35273 | 12 | 0 | `93e23dd5b3af35f9c59686dbc8fef0e985438b2e9e0f17c80a15caecd53ac6d1` |
| active-light-portrait-100-state.png | 49517 | 22 | 0 | `4f1ad4f43eada6c236196c0e2e5498482602e0be74d26d53d0bba37532eeaf6c` |
| active-light-portrait-100-header.png | 49517 | 22 | 0 | `4f1ad4f43eada6c236196c0e2e5498482602e0be74d26d53d0bba37532eeaf6c` |
| active-light-landscape-100-state.png | 79383 | 10 | 0 | `d6dcdb02fe1ce448b59df389353f691e60ffefde1d18db97f3311b4cb3c8cfa0` |
| active-light-landscape-100-header.png | 132076 | 9 | 0 | `f2e40c23a0fb4659eac5044879fcb1ec9e84ad0d4ad8b4c9c2ae134ce6e24522` |
| active-light-portrait-200-state.png | 53556 | 13 | 1 | `ab29e48f083974e4e95771288a16b17a695d8bbf713140cb072f5ffa72375b7b` |
| active-light-portrait-200-header.png | 53556 | 13 | 1 | `ab29e48f083974e4e95771288a16b17a695d8bbf713140cb072f5ffa72375b7b` |
| active-light-landscape-200-state.png | 34341 | 8 | 0 | `60356b3cdc6162cc19a640f694ef4cce39af589ddfb044b7962b0627a5290fae` |
| active-light-landscape-200-header.png | 35287 | 9 | 0 | `bf7155d574a68a668de51ab49fac63ec46c8034f6621d2f66212b25c4faa7163` |
| active-dark-portrait-100-state.png | 49599 | 22 | 0 | `8fabc2ba515e99b983338df3d5bed07a34e26a978e1deb2b617cb550c74d0c6f` |
| active-dark-portrait-100-header.png | 49599 | 22 | 0 | `8fabc2ba515e99b983338df3d5bed07a34e26a978e1deb2b617cb550c74d0c6f` |
| active-dark-landscape-100-state.png | 78449 | 10 | 0 | `8d9d7747126b1ccfbc8f3cd38cd09f562c7c76c6374231e25ff7904f7be6552c` |
| active-dark-landscape-100-header.png | 129559 | 9 | 0 | `556f1b6cf353a257b6346b60dc067ce0521a5b04afc990bd6be61a618087f248` |
| active-dark-portrait-200-state.png | 53663 | 13 | 1 | `f0486dbb025ee992c3786c7c56b37909613a572f9c225975fc5ba2977962c8ae` |
| active-dark-portrait-200-header.png | 53663 | 13 | 1 | `f0486dbb025ee992c3786c7c56b37909613a572f9c225975fc5ba2977962c8ae` |
| active-dark-landscape-200-state.png | 34324 | 8 | 0 | `5ca73450875afef89a5ac3c2268f0ea3f845a5f4d3ca1aa30ae7f404715a38f6` |
| active-dark-landscape-200-header.png | 35479 | 9 | 0 | `327c87a57cd3b088822dc1ad8e83272c32dec12b1c33325c15da60e8c0020fb1` |
