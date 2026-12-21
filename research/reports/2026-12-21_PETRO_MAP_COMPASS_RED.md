# DALVETER · фактический RED для доступного состояния компаса

Точный test-only кандидат `35b4bc23e107d26c156f1d5b98d933ce08bd8883`, дерево `f82743612feb3154f0d2b17746223feb7fa1ee50`, родитель `336c1435ebecb49ac98e2deebbcd89581deea3c2`. Локальный изолированный checkout, Gradle 8.9, Android SDK 35, Robolectric Native API 34. Режим `LOCAL_ONLY_NO_OS_EGRESS_ATTESTATION`; это не проверка физического Android/TalkBack.

- `:app:testDebugUnitTest --rerun --tests ru.dikora.app.ui.screens.MapCompassOrientationAccessibilityTest.compassExposesCurrentMapRotationOnTheExistingResetButton`. Первый `--dry-run` только проверял граф, второй вызов действительно выполнил тест. Оба без APK/AAB с `--offline -PdalveterNativeAi=false --max-workers=1` и запретом упаковки.
- Gradle exit **1**, 4m52s, один свежий JUnit, 1 ожидаемый FAIL. `java.lang.AssertionError` относится к точной проверке состояния существующей доступной кнопки: вместо 0° → 90° → 0° получено `[null, null, null]`. Кнопка в тесте найдена, доступна и её существующее действие сброса вызвано один раз; упало именно отсутствие семантики состояния.
- SHA-256 закрытого XML `e05c231a9f6fe00732b4056588a10f6626cee114d24775a97facad794957f66c`. Исходник и дерево после идентичны; сырые XML/логи и APK не публиковались.
- Изолированный код-кандидат GREEN `4d5279a25f122b9db78e072d65e41efddf1a3434` не меняет роль, действие, знак поворота и размер кнопки; добавляет описание текущего угла карты. Его фактический локальный прогон 1+4 целевых метода запущен; на момент этой записи результат не принят. Не выдавать смысл угла за азимут.
