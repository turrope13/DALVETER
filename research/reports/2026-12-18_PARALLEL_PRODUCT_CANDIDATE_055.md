# DALVETER №055 — офлайн-карта, безопасное удаление и точный Plus Code

Подготовленная основа №054 `b1423c4b5f949392d3a842997fab3704b40e681a`. Публиковать только после полного exact-SHA PASS основы.

- [#367](https://github.com/turrope13/DALVETER/pull/367) exact `82adc3ffdc071fec4ed313987f855cd8d8384df0`: повтор чтения выбранной локальной карты со стабильным ID, без записей в каталог и без онлайн-подмены. [RED/GREEN тест](https://github.com/turrope13/DALVETER/actions/runs/50188977874), не физический рендер.
- [#370](https://github.com/turrope13/DALVETER/pull/370) exact `368cbb37afbefc4ccda897dfcd9aa5fee88ab9aa`: длинный неподходящий текст не обрезается в допустимый Plus Code; ошибки широты, долготы и кода раздельны. [10/10 host + Kotlin compile и 1/1 Compose](https://github.com/turrope13/DALVETER/actions/runs/50188919726), 200% шрифт, системный clipboard NOT_RUN.
- [#369](https://github.com/turrope13/DALVETER/pull/369) exact `b6d6acaa21e4411c5633e493b755487f2009be6e`: старое подтверждение удаления события не удаляет более свежую строку или список изменившихся вложений; при актуальной информации сохранён обычный повтор. [28/28](https://github.com/turrope13/DALVETER/actions/runs/50189492392/job/154782840855), синтетическая Room-транзакция, без физического взаимодействия.

Девять source/test blobs, проверены точные неизменённые предшественники в базе. Donor workflows исключены. Общий CI №055, APK/AAB, устройство и публикация NOT_RUN.
