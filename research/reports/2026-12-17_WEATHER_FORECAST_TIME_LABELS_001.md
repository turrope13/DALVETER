# DALVETER — Repeated local hours in saved forecasts (2026-12-17 UTC)

Draft [#207](https://github.com/turrope13/DALVETER/pull/207) · baseline #200 application `c19d4c42a5fdfb05d25bcdb9bf0a9c492c21782c` · exact proven product/test `0c419dc735e9be544d7375914a5248251b196249`. No changes to main or #200.

## Scope and cause

The old Weather screen date/time formatter (`WeatherScreen.kt:1037`) intentionally used the reader's system zone but omitted the offset. During a backward clock transition it could give two different saved hourly forecasts the same displayed time. The underlying epochs, weather-place identity and cache state were not wrong. Inspected existing stale-location guards (screen L252–259 and L685–693, repository L193–229, existing location-transition UI fixture): this is not a duplicate cache bug and does not reconfigure or contact the default NotConfigured provider.

Change only forecast fetch time, validity, point card (hourly/daily/now), and its sunrise/sunset labels. Only an overlap requested at that local minute shows the numeric offset, including UTC+00:00 where applicable; the timezone is still the device timezone, not inferred from location. Journal/observations/outings, Home summary, provider, expiry policy, source attribution, persisted timestamps, and cache schema are untouched. No historical data migrated or deleted. Rollback: revert the exact product commit from any future donor integration; no data rollback required.

## Reproduction and verification

- RED: direct synthetic OpenJDK 17 pre-patch run of the same baseline DateTimeFormatter pattern on Europe/Berlin, with no device-clock adjustment. `2025-10-26T00:30:00Z` and `2025-10-26T01:30:00Z` both produced `26.10.2025 · 02:30`; distinct-label assertion failed as expected. This was a JVM formatter reproduction, not a Compose or device run.
- GREEN: [49979903953/job154058262224](https://github.com/turrope13/DALVETER/actions/runs/49979903953/job/154058262224) checks out `0c419dc735e9be544d7375914a5248251b196249` exactly. Actual Kotlin compile, 3/3 forecast label tests passed (Berlin repeated hour, London zero-offset repeat, ordinary Moscow), 0 failed/errored/skipped. Separate disposable exact-workflow SHA `28de7e5e140651ae2cf0d7e87c7b96eaa59b4937` not part of donor diff. No packaging in Gradle graph, no APK/AAB output directories.
- NOT_RUN: full suite, actual Compose rendering/visual fit, Android device or emulator, network/provider, native, release/signing/publication. No paid resources or real locations/user data.
