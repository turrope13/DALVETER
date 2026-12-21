# DALVETER ТЗ‑10 · неверная подпись уже прикреплённого слоя воспроизведена

На `f0c388db12ae4c9511c31fa4914db1065c37af36` (tree `787c4f6e0b9b59abec7d3dbf8b0864928d5c1ddd`) над `9de4f16b` добавлен только точный диагностический V2 test blob `487b585e471cd9fb968d648bd51b0514c5d8319f`. Код приложения не менялся.

- Реальный локальный `:app:testDebugUnitTest` с одним точным методом `ru.dikora.app.ui.BundledLayersAttachedSourceUiTest.layersReportsAttachedAnadyrInsteadOfParentCatalogPrompt`, Native Robolectric API 34, JDK 17 / Gradle 8.9 / SDK 35 / четыре проверенных Robolectric JAR, `--offline -PdalveterNativeAi=false --max-workers=1`. Область `LOCAL_ONLY_NO_OS_EGRESS_ATTESTATION`. Сухой граф перед запуском отдельно.
- **1 EXPECTED_RED, 0 PASS / 0 ERROR / 0 SKIP**, Gradle exit **1**, **5m15s**, один свежий XML. Точный верхний `java.lang.AssertionError` L147 без cause/suppressed. SHA-256 закрытого XML `4b8ab421cf52f64b14407bf3536fc4eaf413c6c4bf21850af7a780009c0e1d9f`.
- Не тайм-аут: реальный тот же `MapView`, видимый `TileRendererLayer` и `MapFile` до/после открытия «Доступных слоёв»; одна видимая строка источника принадлежит **старому предложению импортировать карту** (`exact_parent_import=1)), несмотря на уже прикреплённый пилот Анадыря. Каталог и сетевое согласие остались без изменений. Так подтверждён именно дефект информации об активном источнике.
- Следом изолировать представление фактически прикреплённого слоя от настроенной подложки, сохранить прежние непилотные подписи и безопасно игнорировать поздние события старого слоя. Повторить тот же V2 тест; не заменять эти проверки проверкой текста при пустом MapView.
- Это **не дорожные пиксели**, не физическое касание и не Android на устройстве. Отдельно [побайтно проверенный тайл содержит дороги](2026-12-21_PETRO_ANADYR_TILE_DATA.md). Сырые XML/логи и APK не публиковались.

## GREEN · исправленная подпись подключённого слоя

`c71a3b3de99e96f2ec9c251ac5a991e7ac23b606` / tree `7967917ebdbdbd4e990e1729a296f6c952ddaed4`, direct parent `f0c388db`. Только четыре production-файла, исходный V2-тест и файл Анадыря побайтно прежние. В Layers фактически прикреплённый пилот показывается как текущий источник; настроенная подложка отдельно. Непилотные подписи, согласие и каталог не изменены. Устаревший сеанс не должен менять текущее состояние; независимый аудит допускает узкую проверку, не всю жизненную модель.

Реальные **6 PASS, 0 FAIL, 0 ERROR, 0 SKIP**, 3 свежих XML, Gradle exit **0**, `BUILD SUCCESSFUL in 5m 21s`. `LOCAL_ONLY_NO_OS_EGRESS_ATTESTATION`, точный V2 и пять прежних сценариев компактной карты/компаса. Совпадение одиночного current source проверено после подтверждения реального `MapView`, его того же слоя и файла карты. APK/AAB не создавались. Дорожные пиксели, hardware Android 35, тесты устаревших callback владельца и карты вне испытанного объёма не засчитываются. Отдельный JVM-контроль `9c26bc66` остаётся NOT RUN; объединённый RC `9de4f16` не менялся.

| Набор | SHA‑256 свежего XML |
|---|---|
| `ru.dikora.app.ui.BundledLayersAttachedSourceUiTest` | `454a65cbacaa4c93338c810c3ef0e72a76d6db61abcd5a85b9aca581f543cce4` |
| `ru.dikora.app.ui.screens.CompactMapViewportPanelTest` | `9ec92aaee2cec770bf698356ffdeefc7118e38310363909264db6dda2725c426` |
| `ru.dikora.app.ui.screens.MapCompassOrientationAccessibilityTest` | `d58faef463b25e95eb197160ee969cc425248a0cae5c6aedd26c4eb44e547d92` |
