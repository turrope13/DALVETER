# DALVETER №042 — интеграция исходников

Основа №041: `1912ba771f4221d1a564b95fcff6157c5e1bc5a5`; исходники `ad27a3a5cf02040b3d4ce877ef4a6895928538cd` ранее прошли [общий CI](https://github.com/turrope13/DALVETER/actions/runs/50124138943). №042 — кандидат, не релиз.

| Изменение | Донор | Независимая целевая проверка (не общий CI №042) |
| --- | --- | --- |
| Отказ импорта офлайн-карты до лишнего чтения, если лимита недостаточно | [#307](https://github.com/turrope13/DALVETER/pull/307) | 17/17 Kotlin/JVM |
| Экспорт отклоняет подменённое фото даже одинакового размера | [#309](https://github.com/turrope13/DALVETER/pull/309) | [3/3](https://github.com/turrope13/DALVETER/actions/runs/50131294567/job/154579015517) |
| Правка погодной записи сохраняет незаполненные привязки | [#310](https://github.com/turrope13/DALVETER/pull/310) | [3/3](https://github.com/turrope13/DALVETER/actions/runs/50131512310/job/154579796688) |
| Устаревший диалог не возвращает отозванное согласие на обработку данных ИИ | [#311](https://github.com/turrope13/DALVETER/pull/311) | [1582/1 skip, 0 ошибок Lint](https://github.com/turrope13/DALVETER/actions/runs/50131761150/job/154580689479) |
| Планировщик не перезаписывает неизвестные поля старых или новых данных | [#312](https://github.com/turrope13/DALVETER/pull/312) | [9/9](https://github.com/turrope13/DALVETER/actions/runs/50130708448) |
| «Назад» сначала закрывает пустую панель поиска в энциклопедии | [#313](https://github.com/turrope13/DALVETER/pull/313) | [2/2](https://github.com/turrope13/DALVETER/actions/runs/50131526399) |
| Допустимый текст в GPX не ошибочно принимается за DTD | [#314](https://github.com/turrope13/DALVETER/pull/314) | 14/14 Kotlin/JVM |
| Сохранение минуты не меняет точный момент погодного наблюдения; неоднозначные новые минуты не подставляются | [#316](https://github.com/turrope13/DALVETER/pull/316) | [6/6 и Kotlin-компиляция](https://github.com/turrope13/DALVETER/actions/runs/50136241922) |
| Полевые расчёты принимают .5 и ,5: исходная правка выполнена в Android Studio | [#318](https://github.com/turrope13/DALVETER/pull/318) | 18/18 Kotlin/JVM |

Сверены точные Git blobs изменения и тестов. Исходная и документальная ревизии №041 имеют одинаковые blobs двух файлов Backup. Пересечение #310/#316 сведено по неперекрывающимся областям; объединённый WeatherScreen blob `601c60803ee90f1c91f2fe475f3c9d74f84d9838`. Чужие workflow не переносились. В существующий source-only workflow добавлено только имя ветки: сохранены проверка Gradle task graph, Android JVM, Lint, проверка отсутствия APK/AAB и host/provenance.

На момент фиксации общий CI №042 не подтверждён; физический Android, восстановление из архивов, фактическое исполнение локальной модели и публикация NOT_RUN. Откат: продолжить от ветки №041; ни main, ни ветки доноров не изменены.
