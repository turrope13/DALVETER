# DALVETER · точная интеграция главной, погоды и компаса: 37/37

**37 PASS, 0 FAIL, 0 ERROR, 0 SKIP**, 13 свежих XML, Gradle exit **0**, `BUILD SUCCESSFUL in 5m 27s`. `LOCAL_ONLY_NO_OS_EGRESS_ATTESTATION`.

- App commit `9de4f16bb925a9ef0a43f1774e86a9a7c54efe54`, tree `9e93e7e40ee20462507ee5eb587ed5dbbcf41f25`. По цепочке над 050 добавлены главная (`336c1435`), явное обновление и локальный кэш погоды (`70e15fe3`), доступное состояние компаса (`0915bc6b`), уточнение черновика RuStore (`eaee9895`), CMake/два ELF-проверочных файла (`9de4f16b`). Повторно уже включённые Journal и offline search не переносились. GPS test-only RED-ветка отдельна, новые гипотезы не включены.
- Свежий чистый каталог, JDK 17 / Gradle 8.9 / AGP 8.7.3 / SDK 35 / четыре проверенных Robolectric JAR. Сначала сухой граф, затем реальный `:app:testDebugUnitTest` с 37 точными методами, `--offline --no-build-cache --no-configuration-cache --no-parallel --max-workers=1 -PdalveterNativeAi=false --rerun` и запретом упаковки. 13 исходных тестовых blob и 37 методов сверены. Точное дерево осталось чистым, APK/AAB не создавались.
- Состав: 32 ранее определённых селектора главной, архива, снаряжения, офлайн-справки и погоды, четыре компактных карты (LTR/RTL, available/unavailable) и один доступный угол компаса. Предыдущий 32/32 на своём SHA не суммируется с этим. Живая погода, реальный TalkBack и экран Android не проверены.
- SHA-256 манифеста `5a52c616655ecfd5c6c1d0f2bd282e27f2bd1fe634f1fd9ce16ad3385023adeb`, сценария `52445831a577715f56c089b92c0c5c69d84c3fa5ec1dc22b167acf1560482a06`, приватного лога `1eb3678b3f8d7dacf102759f36a4c6e4e8154512329b6a3217381aa1f48e0c54`. Полный JVM без фильтра и Android Lint НЕ ЗАПУСКАЛИСЬ на этом SHA. ARM64, установка и Qwen проверяются отдельно; этот прогон выполнен без native. Сырые XML и журналы не публиковались.

| Набор | SHA-256 свежего XML |
|---|---|
| `ru.dikora.app.data.ai.FishingMethodsGuideTest` | `f2e84b3b8d3bafeb247e6ab174a7475aca349a960d24dca20983b0541257c05a` |
| `ru.dikora.app.data.backup.BackupGearMergeSafetyTest` | `5118e1858b32fa5de4b8f39522b63a3b613d54ea8f5e787b089b16a1dc01ec79` |
| `ru.dikora.app.data.backup.BackupGearWriteReceiptTest` | `9429bf0abce525704b94595cc6d02c209de6a244599e23cc17318c8155c85001` |
| `ru.dikora.app.data.backup.BackupMapMergeReceiptTest` | `37be108e62c628d3bf11f2aa582b94c00f0ff44bd938c65010fd4282bf166e3e` |
| `ru.dikora.app.ui.AiAssistantDraftUiTest` | `232af382e34eb52c8ddd214429527311266258ac5bf6b54f9003dfa90dfe09a4` |
| `ru.dikora.app.ui.HomeMyPlansAccessibilityTest` | `921ebe509a7c5d991788928433d0853b3724d83737cd36c18c220c127a58064f` |
| `ru.dikora.app.ui.HomeOfflineShortcutAccessibilityTest` | `12d994cc61a29d83a97ee4e195bffd95d4c72ce71ebdbbe8009726dfd6b9ceba` |
| `ru.dikora.app.ui.WeatherExplicitRecheckUiTest` | `c3a9d1e664c7cac01d9f32dae10013dc05f268e3168ea8c709e9c8d646aad60b` |
| `ru.dikora.app.ui.WeatherForecastClockRollbackUiTest` | `47fdf789d7ea4c9f3d9ff740266af1b291ba24e2843df822c0f1334abc7864b4` |
| `ru.dikora.app.ui.WeatherForecastFallbackUiTest` | `949fe9b341debe76cdc111cf6a556b5589b0e9274af82f4b5284ece8e4120865` |
| `ru.dikora.app.ui.WeatherMapRefreshUiTest` | `807efc5b96a2db839722b6272457bb895cf43f633b4a4882ed3cfce4918bc8a9` |
| `ru.dikora.app.ui.screens.CompactMapViewportPanelTest` | `ab96c39d362b9f00fb8746ad83d64324f46cc46ea7cea5ceea5eb752aae66799` |
| `ru.dikora.app.ui.screens.MapCompassOrientationAccessibilityTest` | `f7f03db0a5d2c7043ac7433e9d656a3aca796ec89e8cc2672e83696ac22c626a` |
