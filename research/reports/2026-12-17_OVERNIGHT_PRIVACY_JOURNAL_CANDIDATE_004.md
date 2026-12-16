# DALVETER — сводный кандидат: доступность разрешений и журнал

- 17 декабря 2026 (МСК), ветка `validation/overnight-privacy-journal-20261217`, база [PR #79](https://github.com/turrope13/DALVETER/pull/79) `c04f6cabd56b477b7cdc1faaf577550a42af49e7`. Проверенный продуктовый SHA базы `20cdf0452b8b9a0cfff75f487650f8db66c84a04`: [Android JVM/Lint + host](https://github.com/turrope13/DALVETER/actions/runs/49917982049) (1300 PASS, 1 SKIP; Lint 0 ошибок, 134 предупреждения, 32 info) и [одноразовая ARM64](https://github.com/turrope13/DALVETER/actions/runs/49917981889) PASS. Позже менялись только два research-файла.
- [PR #82](https://github.com/turrope13/DALVETER/pull/82) `5b9711f50edb013a186e4e31c38a6b27e1efd66c`: снимок разрешений обновляется по возвращении в приложение, статус расположен в единой вежливой области обновления, название становится заголовком для экранного чтения. [RED 2 ожидаемых сбоя](https://github.com/turrope13/DALVETER/actions/runs/49918705855), [GREEN 4/4 на `8ec58d2`](https://github.com/turrope13/DALVETER/actions/runs/49919575481). Нет изменений системного Intent, процессов выдачи доступов и данных.
- [PR #83](https://github.com/turrope13/DALVETER/pull/83) `e2144ab6e5357208e3a9a05b6f83002d8ede98a8`: конечный положительный вес подтверждает результативность рыбалки даже без количества, число рыб не додумывается. [RED 2 ожидаемых сбоя](https://github.com/turrope13/DALVETER/actions/runs/49919476567), [GREEN 107/107 на `58670fd`](https://github.com/turrope13/DALVETER/actions/runs/49920240192). Даты, схема, история, сохранённые записи и количественные выводы не менялись.
- У трёх изменяемых исходных файлов проверены Git blobs в базах доноров и #79: исходники совпали. Новый тест и два отчёта отсутствовали на #79. Донорский CI и эксперименты восстановления, SAF, JNI не переносились.

## Перенос и верификация
- `app/src/main/java/ru/dikora/app/ui/screens/SystemPermissionsPanel.kt` — `4816473783f96f79db75bf97b4a0ee7b63c5b571`.
- `app/src/test/java/ru/dikora/app/ui/screens/SystemPermissionsPanelTest.kt` — `7fb8c4f1ff43dcd228054bef0ffd476379d428f2`.
- `research/reports/2026-12-17_PERMISSIONS_A11Y_RESUME_001.md` — `7552889b11cce57bb5b6ea601a30ad4497c1d321`.
- `app/src/main/java/ru/dikora/app/data/journal/FishingAnalytics.kt` — `0b06cba57f99caed5ce4fb24886ff97a142d96f8`.
- `app/src/test/java/ru/dikora/app/data/journal/FishingAnalyticsTest.kt` — `037d30fa01dcdaf0f7691f004ff9a789d193e382`.
- `research/reports/2026-12-17_JOURNAL_CATCH_WEIGHT_ANALYTICS_001.md` — `6d9c68f6d59a1891e6201137e3b66ea9d180ed0f`.
- Запускаются первоначальные проверки Android JVM/Lint/host и ARM64. В двух унаследованных workflow добавлена только точная ветка в существующие push-фильтры. JVM не собирает APK/AAB, ARM64 использует одноразовый debug APK без выгрузки.
- Результаты точного сводного SHA: **PENDING**. Не являются подтверждением настоящего TalkBack, полного сценария на физическом устройстве, подписи, релиза или публикации: **NOT_RUN**.
- Откат без миграций: не переносить атомарный коммит либо сделать его revert после объединения. Предыдущие контрольные точки сохранены.
