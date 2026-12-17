# DALVETER №052 — восстановление списка «К чтению»

Проверенная основа — exact №051 `5a3ec0517a99119b42f3269575acc9b5bb240c8c), [общий CI](https://github.com/turrope13/DALVETER/actions/runs/50181293961) PASS.

[#360](https://github.com/turrope13/DALVETER/pull/360) exact `ff648e6da4001316a0fe26db2c80f7f0ba610ffa`: возврат из статьи восстанавливает запрос, регион, вкладку и страницу очереди «К чтению». Если открытие статьи не удалось, список остаётся доступным; при пустом результате можно очистить запрос или показать все регионы. [5/5 host](https://github.com/turrope13/DALVETER/actions/runs/50181918533/job/154756771295), [guarded Kotlin Android compile и 1/1 Compose/Robolectric](https://github.com/turrope13/DALVETER/actions/runs/50181918533/job/154756771710). Малый компонент протестирован при шрифте 200%, полный UI, внешние данные и устройство NOT_RUN.

Перенесены шесть точных исходников и тестов, donor workflow не перенесён. Существующий package-free CI получает точный trigger для №052. Новая проверенная база только после собственного полного PASS. APK/AAB, устройство и публикация NOT_RUN.
