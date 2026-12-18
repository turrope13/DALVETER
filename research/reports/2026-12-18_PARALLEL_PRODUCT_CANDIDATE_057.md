# DALVETER №057 — ввод замеров и защита истории обслуживания

Подготовленная основа №056 `27d1edfe105369f40bd344856f09c36faa675df3`. Публиковать только после полного exact-SHA PASS основы.

- [#375](https://github.com/turrope13/DALVETER/pull/375), exact `e1cdc89c1751b65b5a4ab32cf76e4d7b302a4979`: дневник погоды отклоняет некорректный и слишком длинный числовой ввод вместо скрытого преобразования; корректный десятичный ввод сохраняется. [1/1 Compose/Robolectric](https://github.com/turrope13/DALVETER/actions/runs/50195826656/job/154804472447), без live источников.
- [#378](https://github.com/turrope13/DALVETER/pull/378), exact `80d7162d02ede719cbff1c393de305088cf87124`: доступное подтверждение замера батареи только после согласованного ввода, без изменения формулы. [14/14 policy, compile и 1/1 Compose 200%](https://github.com/turrope13/DALVETER/actions/runs/50196690152), физический телефон NOT_RUN.
- [#377](https://github.com/turrope13/DALVETER/pull/377), exact `63e328ae9b61ff3b5e0ab8649f48d74c20d46dad`: одинаковый повтор неоднозначного сохранения не создаёт дубликат истории; изменённый не перезаписывает видимую запись. [3/3](https://github.com/turrope13/DALVETER/actions/runs/50197360820/job/154809732192); synthetic preferences, UI recreation/phone NOT_RUN.

Семь точных source/test paths. До изменения blobs совпадают с точными основами доноров. Donor workflows не перенесены, добавляется только точный trigger общего source-only CI. Общий CI №057, APK/AAB, физическое устройство и публикация NOT_RUN.
