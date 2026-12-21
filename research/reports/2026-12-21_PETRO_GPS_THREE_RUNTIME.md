# DALVETER ТЗ‑12/14 · три GPS-проверки выполнены, заявленные RED не достигнуты

Точный test-only кандидат `0c432b1da4b3b9370063747ebd670123a99e0f87`, дерево `5ab619928ab4ded6c2e6dfdaae10243610a59a14`, родитель `70e15fe3798420fa55b0e440d757f6a689b2a3b8`. Продуктовый код не менялся. Реальный `:app:testDebugUnitTest` с тремя точными `--tests` на свежем checkout, JDK 17 / Gradle 8.9 / SDK 35 / четыре проверенных Robolectric JAR / `--offline --no-build-cache --max-workers=1 -PdalveterNativeAi=false --rerun`. Подготовительный сухой граф не засчитали. Область `LOCAL_ONLY_NO_OS_EGRESS_ATTESTATION`.

**Реальные результаты: 0 PASS / 3 FAIL / 0 SKIP, Gradle exit 1, 6m08s, 3 свежих XML.** Все три отказа произошли **до целевых утверждений**. Это P0 диагностика фикстур и доставки события, не доказательство продуктовых регрессий, не исправление и не проверка физического Android.

| Проверка | Реальный первый отказ | SHA-256 закрытого XML |
|---|---|---|
| `WeatherGpsFavoriteSelectionUiTest.lateValidFixDoesNotReplaceNewerExplicitFavoriteAndItsCachedForecast` | `ComposeTimeoutException` на L110: тест не увидел сохранение синтетической точки C. Строка L118 не достигнута. | `ff9dad822df5f7dc5e98998cd50c51bf50450f79b08ba4aa9321cbadeeeac889` |
| `WeatherGpsFavoriteReentryUiTest.lateSavedGpsFixDoesNotReplaceNewerExplicitFavoriteOnIndependentEntry` | `ComposeTimeoutException` на L116: нет доказательства записи C. Повторный вход и L133 не достигнуты. | `2c833a112253d4c65abb86591ba5e20c6370c113f174a1c563320f4ecf7ca4f1` |
| `MapPlaceManualCoordinatesDuringGpsUiTest.delayedMapGpsFixDoesNotReplaceNewerManualCoordinatesOnDisk` | `AppNotIdleException` на L66 в `compose.setContent` до действия с редактором. Строка L131 не достигнута. | `f0bc8b71e8bc7a49a2d3377d353cf44a38f5a577ccc068f1ab48955a56286646` |

Дальше: независимо разделить регистрацию/доставку GPS, проверки разрешения/времени и факт записи C; отдельно изолировать неготовность Compose MAP. Не увеличивать тайм-ауты и не менять продукт ради фикстуры. Сырые логи, XML и координаты владельца не публиковались; APK/AAB не создавались.
