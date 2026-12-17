# DALVETER 3.0-028 · проверенная база №049 и открытый №050

[№049 / #352](https://github.com/turrope13/DALVETER/pull/352), `d9fb5d7c2e6685fdb78de1c34bdcdf3224fb6d9f`: [общий CI 50176982321](https://github.com/turrope13/DALVETER/actions/runs/50176982321) PASS, **1621 PASS / 1 SKIP / 0 FAIL**, Lint 0 errors/fatal, 134 warnings / 31 info, host/provenance PASS. Android source-only job 154739574452. Предупреждение уничтожено исправлением использования иконки, не правилом suppression. Реальный кадр карты и устройство не верифицированы. Exact №049 — новая проверенная основа.

[№050 / #356](https://github.com/turrope13/DALVETER/pull/356), `bdc5431886f2f3f1dd1adf6abc26362aa3282684`, новый отдельный черновик, [CI 50179367541](https://github.com/turrope13/DALVETER/actions/runs/50179367541) `in_progress`:
- Диагностика локальной карты выбирает точку и масштаб в диапазоне карты. #353, 6/6 Kotlin/JVM + Kotlin Android compile.
- Сравнение комплектов показывает конкретные позиции и открывает нужный комплект. #355, 25 хостовых и 4 Compose теста, font scale 200%, полный UI на устройстве ещё не подтверждён.
- Импорт маршрута разрешает одну начальную UTF‑8-сигнатуру BOM, сохраняя защиту от неверной структуры, повторных ключей и нескольких signatures. #354, [26/26](https://github.com/turrope13/DALVETER/actions/runs/50178296532/job/154744187052).

Перенесены точные двенадцать исходных и тестовых файлов, donor workflows исключены. [Подробности](https://github.com/turrope13/DALVETER/blob/bdc5431886f2f3f1dd1adf6abc26362aa3282684/research/reports/2026-12-18_PARALLEL_PRODUCT_CANDIDATE_050.md). Общий CI №050 ещё не подтверждён. APK/AAB, платные возможности, новые ресурсы, подписание и публикация NOT_RUN.
