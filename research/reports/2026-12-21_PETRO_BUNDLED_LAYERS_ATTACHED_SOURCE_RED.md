# DALVETER: «Слои» должны называть действительно подключённый тестовый слой Анадыря

Detached test-only RED; точный родитель приложения 050aa60761b6c4a0dd88ee9d63c34451b50f6c02, дерево 1dc79bbe8f3d5924cb42fc53190683f19c711e07. b41d73edb987388390433d9aa58a1578f813e17e остаётся отдельным черновиком. Android PixelCopy 51d162fb77a5eb00c3825dbebb11f2178d3da0cb остаётся отдельной проверкой пикселей вне этого экрана. No product, build, assets or workflow changes.

## Единственный селектор

    ru.dikora.app.ui.BundledLayersAttachedSourceUiTest.layersReportsAttachedAnadyrInsteadOfParentCatalogPrompt

Robolectric Native API 34, debug acceptancepilot, 480×1050 dp/mdpi, RU-CHU. В чистом контексте с пустым каталогом и без сетевого согласия используются штатные реальные providers, без fake Availability. Два явно вызванных SemanticsActions.OnClick: выбрать уже встроенный «Дороги: Анадырь», открыть «Доступные слои». Не выполняются проверки физического касания, доступа к сети, системных разрешений, скачивания или импорта. По обычному пути приложения штатный debug-ассет копируется в локальный кэш внутри тестового контекста.

До и после открытия диалога обязательны тот же видимый прикреплённый MapView, тот же видимый TileRendererLayer и тот же открытый MapFile, точные размер/границы/камера z16 и две сверки кэшированных байтов: 39 353, SHA-256 b9f78fa3b7d7a6dd7e72f1d4af9675949fbba0288dfd132cd24d219046438ecc. Только текст дочерней атрибуции или созданный MapView не подходит. Подключение слоя не доказывает нарисованные пиксели.

Внутри диалога проверяется ровно одна текущая строка с префиксом «Источник:». Контракт после исправления: «Источник: Офлайн-пилот · Анадырь · © OpenStreetMap contributors · ODbL 1.0». Отдельная строка о настроенной пользовательской подложке может по-прежнему предлагать импорт; она не проверяется как текущий источник. Снимки каталога и map_network должны остаться неизменными.

## Доказательство и ожидаемый статус

- На текущем 050aa607 ожидается одна фактическая JUnit-ошибка только если те же слой и диалог подтверждены. Причина по исходнику: PlacesScreen при подключённом дочернем слое всё ещё применяет mapSourceSummary к недоступному родительскому провайдеру. Ожидается: DV_BUNDLED_LAYERS_ATTACHED_SOURCE_V1 outcome=FAIL_CURRENT_SOURCE mounted_before=1 mounted_after_same=1 current_row=1 exact_current=0 anadyr=0 osm_credit=0 parent_import=1 network_unchanged=1 catalog_unchanged=1. Это прогноз, не результат прогона.
- Успех требует ровно одного реального выбранного теста PASS и конечной строки DV_BUNDLED_LAYERS_ATTACHED_SOURCE_V1 outcome=PASS_CURRENT_SOURCE mounted_before=1 mounted_after_same=1 current_row=1 exact_current=1 anadyr=1 osm_credit=1 parent_import=0 network_unchanged=1 catalog_unchanged=1.
- Ошибка доказательства отмечается как DV_BUNDLED_LAYERS_ATTACHED_SOURCE_V1 outcome=BLOCKED phase=… (CLEAN_FIXTURE / STARTER_OVERVIEW / SELECT_SAMPLE_ACTION / ATTACHED_BEFORE / LAYERS_DIALOG_ACTION / ATTACHED_AFTER / NO_CONSENT_OR_IMPORT_CHANGE). При неизвестной фазе или отсутствии точного XML результат нельзя назвать воспроизведённым RED. Никаких сырых строк источника или снимков в квитанции.

Локально: сверены точный asset size/SHA-256, исходная цепочка показа источника и сценарий; 10/10 проверок зеркального контракта на синтетических строках и стадиях. Kotlin, Gradle, Robolectric, Android, APK и CI **NOT RUN**.
