# DALVETER №059 · кандидат

Проверенная основа — №058 exact `a533d0f48f2bba29c43b21c77786cac932d1add9`: [общий CI](https://github.com/turrope13/DALVETER/actions/runs/50207214620), Android 1644 PASS / 1 SKIP, Lint без ошибок, host/provenance PASS, отсутствие APK/AAB подтверждено. Предыдущие ошибки host и теста рендерера сохранены в истории.

- [#383](https://github.com/turrope13/DALVETER/pull/383), exact `e1375f42844779c74b3038f6ba0c9d851e7e1d75`: после сбоя записи каталога уже перемещённая офлайн-карта остаётся на диске. Проверяются точная запись по UUID и наличие принадлежащего импорту файла; не происходит автоматическая активация. 5/5 локальных Kotlin/JVM, Android compile PASS на точном коде. [Сквозной сбой при записи каталога](https://github.com/turrope13/DALVETER/pull/384) и устройство NOT_RUN.
- [#386](https://github.com/turrope13/DALVETER/pull/386), exact `8d6075d97109b25820bc02dfab8d61ff2dad0eed`: если отключён канал «Контроль возвращения», приложение ведёт в настройки этого канала; при блокировке всех уведомлений открывает настройки приложения. [3/3 guard-confirmed Robolectric](https://github.com/turrope13/DALVETER/actions/runs/50207999843); фактический запуск Android Settings, сигнал и доставка уведомлений NOT_RUN.

Перенесены только семь путей продукта/тестов, отчёт, checkpoint и имя ветки в существующем package-free workflow. Ожидается общий CI №059; APK/AAB не создавать.
