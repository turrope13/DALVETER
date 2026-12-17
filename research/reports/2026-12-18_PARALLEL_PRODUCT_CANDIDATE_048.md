# DALVETER №048 — восстановление отметок комплектования и честное состояние напоминаний

Основа №047 `f4181f16daf832d8e7a823c9005f207677eabf6f`, [точный общий CI](https://github.com/turrope13/DALVETER/actions/runs/50165275788) PASS.

- [#345](https://github.com/turrope13/DALVETER/pull/345) exact `5dc6d058fb2fe3552d126517780dcef9a0b51583`: временный черновик сборов привязан к ключу комплекта/состава; проверяет актуальные остатки, не меняет инвентарь. [Kotlin-host 12/12, Android source compile + 9 соседних тестов](https://github.com/turrope13/DALVETER/actions/runs/50164261877). Ротация реального окна и тяжёлый тест диалога NOT_RUN/BLOCKED, не заявлять end-to-end подтверждение.
- [#347](https://github.com/turrope13/DALVETER/pull/347) exact `0b8f9775cae0e4e9589ef3955b78c27069e2b135`: активный срок сохранён, но при запрете уведомлений экран предупреждает, что напоминания не запланированы. [1/1 Compose/Robolectric](https://github.com/turrope13/DALVETER/actions/runs/50166516311/job/154703054747), реальная доставка напоминаний не проверялась.

Перенесены пять точных файлов. Git blobs до изменения совпадали с родителями доноров. Donor workflow исключены. Общий CI №048 ещё не подтверждён. APK/AAB, устройство и публикация NOT_RUN.
