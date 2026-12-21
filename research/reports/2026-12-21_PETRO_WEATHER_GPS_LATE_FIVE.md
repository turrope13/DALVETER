# ТЗ‑14 — delayed GPS versus explicit weather location, five exact tests

Candidate 64ac01ad7565277f402401c3970fe4b6f32f7667 / 39427429020ff75addae3f3728014b60ef0a7a49, clean local exact source. Changed only the behavior of a late result while reading weather places: a more recent explicit place remains selected when a later list refresh returns. GPS place data are still retained. The test-only predecessor ad7f57fb failed at L223 with the wrong cached place selected.

Fresh local Gradle 8.9, JDK 17, SDK 35, Robolectric validated offline inputs. `:app:testDebugUnitTest`, exact five selectors, `--offline --rerun --max-workers=1 -PdalveterNativeAi=false` with packaging guard, source and no APK/AAB checks. 5m38s, Gradle exit 0, 5/5 PASS, 0 FAIL/ERROR/SKIP. Offline Gradle only; no OS egress attestation. Not Android/device, not genuine permission-dialog test.

- `ru.dikora.app.ui.WeatherGpsConcurrentFavoriteUiTest`: `b4ec9516be3a97f34c7565e9af2818d4051a7b673689162c4c41bd4ce04d3f45`
- `ru.dikora.app.ui.WeatherGpsFavoriteReentryUiTest`: `96b69a63e9244b088fa8060b9dc2ffcea19201ca6615fe95fc4de71b650b6c98`
- `ru.dikora.app.ui.WeatherGpsFavoriteSelectionUiTest`: `39db768dec0cada2287cddde8fb3931e579bbbae58133bbb02f681f5756514d2`
- `ru.dikora.app.ui.WeatherGpsSecondFavoriteDuringReloadUiTest`: `b12ee255b939a301b3cfad8f6f9583bcc4a59823834ae4c86808ea44ed995801`
- `ru.dikora.app.ui.WeatherPlaceReentryUiTest`: `53e487b533e61a9036c320aa2f4ddd330d257f51bbe01457759f1f2514dcb658`

Exactly six weather paths (two production and four tests) copied into experimental candidate 753eafe38ca6d7ef4358a88e6b847b59deebd1c2, tree 09e56743998df3d4fbc990204157cec106cdb90f, over c71a3b3. The fifth existing UI test is byte-identical. MAP GPS fixtures and optional suite not copied. The combined exact SHA is NOT RUN, no release impact.
