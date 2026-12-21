# ТЗ‑14 — exact integrated weather regression 753eafe

Source 753eafe38ca6d7ef4358a88e6b847b59deebd1c2, tree 09e56743998df3d4fbc990204157cec106cdb90f, sole parent c71a3b3de99e96f2ec9c251ac5a991e7ac23b606. Independent exact tree comparison: only two production weather files and four new weather tests; five weather fixtures byte-identical to proved donor. No MAP/icon/compass/native changes.

Fresh local Gradle 8.9/JDK17/SDK35/Robolectric 4.14.1 validated offline input, `:app:testDebugUnitTest` with seven exact methods, packaging guard, --offline --rerun --max-workers=1. Syntax, exact source and no package checked before/after. Actual Gradle completed 5m32s, exit 0. **7 PASS / 0 FAIL / 0 ERROR / 0 SKIP**, seven fresh XML, zero missing/extra. Local-only; host OS egress isolation not separately attested.

- Five exact donor selectors: late GPS result against a newer explicit place, independent re-entry, concurrent first and second explicit changes, ordinary re-entry.
- Additional `WeatherExplicitRecheckUiTest.coldOpenAndUncachedSelectionWaitForExplicitProviderRequest` and `WeatherMapRefreshUiTest.missingMapDisablesRefreshNow`: no unsolicited fixture-provider requests; old explicit/offline behavior preserved in these scenarios.

- `ru.dikora.app.ui.WeatherExplicitRecheckUiTest` XML SHA-256 `3619fe0bd04ac1e5fc95cde1958544c35e414837610f6d64280c39a0c2b1e904`
- `ru.dikora.app.ui.WeatherGpsConcurrentFavoriteUiTest` XML SHA-256 `67dd2c0276851d607b84e0661f6d7b080fbf9c705ce49639b43a746447bc1930`
- `ru.dikora.app.ui.WeatherGpsFavoriteReentryUiTest` XML SHA-256 `75fb8d8340847d3302a16dd8be2ded797485be169f24d4fd17921566df0bedd1`
- `ru.dikora.app.ui.WeatherGpsFavoriteSelectionUiTest` XML SHA-256 `141ba3f1b00589913cf75ec3dc622048ee46951be56945a570c381c00902e93a`
- `ru.dikora.app.ui.WeatherGpsSecondFavoriteDuringReloadUiTest` XML SHA-256 `8ba9f4ed878278c8a39d0d645518c10282ccc68d21b7ea653b083cc54e24be12`
- `ru.dikora.app.ui.WeatherMapRefreshUiTest` XML SHA-256 `1baf9d68d9af23a3a12bf6889fbbee4f0eeba137563feafd73d01f51da9164a1`
- `ru.dikora.app.ui.WeatherPlaceReentryUiTest` XML SHA-256 `d40dc8e55f8d958f93db6705025cda4bc9c785cc4e80b17b970cd83841a60563`

Not full Android permission, GPS/GNSS, all weather cases, full JVM or APK/Android acceptance. Delayed permission exact candidate 76b74b68 and optional same-row case 0a059c9b NOT RUN. No published release; main not modified.
