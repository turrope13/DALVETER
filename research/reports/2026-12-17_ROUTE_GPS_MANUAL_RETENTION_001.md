# DALVETER — ручные координаты после отказа GPS

17.12.2026, 19:47 МСК. [#273](https://github.com/turrope13/DALVETER/pull/273), ветка `validation/route-gps-manual-retention-20261217`, база проверенного [#267](https://github.com/turrope13/DALVETER/pull/267) `683687530ecbd528da03660c3af4f3fbed4417e5`, точный проверенный исходник исправления `4a5b50164b28531ca42b1fdffaa2166ecbb0ccf8`.

При запросе GPS панель отклонения от маршрута стирала ручную пару раньше, чем получала результат. Если провайдер был выключен, отчёт стал пустым и пользователю приходилось вводить координаты заново. Исправление оставляет ручной ввод и рассчитанное по нему отклонение до успешного GPS-фикса. Отдельно сделанный старый GPS-фикс всё равно очищается перед повторным запросом; запрет устаревшего GPS не ослаблен. Сохранение маршрутов, источники координат, разрешения, геометрия и файлы не менялись.

[RED 50102848238](https://github.com/turrope13/DALVETER/actions/runs/50102848238) на `b9769b34b29f2c2f7f1a5f76c163ec2492acb59b`: 1 ожидаемый FAIL (ручное значение исчезло после ошибки), 1 PASS (пустая форма не выдумывает расчёт). [GREEN 50104102527](https://github.com/turrope13/DALVETER/actions/runs/50104102527) на `4a5b50164b28531ca42b1fdffaa2166ecbb0ccf8`: обе проверки PASS, 0 FAIL/SKIP, packaging guard PASS. Реальная Compose-панель и синтетическое состояние выключенного GPS в Robolectric API 34. Физический GPS, Android-устройство, навигация в поле и release NOT_RUN. Никаких новых разрешений, зависимостей, лицензий или расходов.

Перенос: `app/src/main/java/ru/dikora/app/ui/screens/RouteNavigationPanel.kt`, `app/src/test/java/ru/dikora/app/ui/screens/RouteGpsManualRetentionUiTest.kt` и отчёт. Донорский workflow не переносить. Откатить UI и тест совместно; миграций и изменений данных нет.
