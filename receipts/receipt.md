# CI receipt 59f5195d4288
- date_utc: 2026-12-24T21:52:28Z
- testDebugUnitTest: tests=2220 failures=0 errors=0 skipped=1 pass=2219
- SKIPPED TESTS (1):
  - ru.dikora.app.data.ai.RealQwenInferenceTest#testRealQwenInferenceExecutionOrBlocked — no reason given
- lintDebug: lint-results-debug.html errors≈? warnings≈33
- lintDebug XML: errors=0 warnings=33 (lint-results-debug.xml)
- LINT WARNINGS (33):
  - OldTargetApi /home/runner/work/DALVETER/DALVETER/app/build.gradle.kts:36 :: Not targeting the latest versions of Android; compatibility modes apply. Consider testing and updating this version. Consult the `android.os.Build.VERSION_CODES` javadoc for details.
  - VectorRaster /home/runner/work/DALVETER/DALVETER/app/src/main/res/drawable/dv_starter_basemap.xml:4 :: Limit vector icons sizes to 200×200 to keep icon drawing fast; see https://developer.android.com/studio/write/vector-asset-studio#when for more
  - AndroidGradlePluginVersion /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:2 :: A newer version of com.android.application than 8.7.3 is available: 9.5.3
  - AndroidGradlePluginVersion /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:2 :: A newer version of com.android.application than 8.7.3 is available: 9.5.3
  - AndroidGradlePluginVersion /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:2 :: A newer version of com.android.application than 8.7.3 is available: 9.5.3
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:5 :: A newer version of androidx.compose:compose-bom than 2024.12.01 is available: 2026.12.00
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:5 :: A newer version of androidx.compose:compose-bom than 2024.12.01 is available: 2026.12.00
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:5 :: A newer version of androidx.compose:compose-bom than 2024.12.01 is available: 2026.12.00
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:6 :: A newer version of androidx.activity:activity-compose than 1.9.3 is available: 1.13.1
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:6 :: A newer version of androidx.activity:activity-compose than 1.9.3 is available: 1.13.1
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:6 :: A newer version of androidx.activity:activity-compose than 1.9.3 is available: 1.13.1
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:9 :: A newer version of androidx.room:room-compiler than 2.6.1 is available: 2.8.5
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:9 :: A newer version of androidx.room:room-compiler than 2.6.1 is available: 2.8.5
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:9 :: A newer version of androidx.room:room-compiler than 2.6.1 is available: 2.8.5
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:9 :: A newer version of androidx.room:room-ktx than 2.6.1 is available: 2.8.5
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:9 :: A newer version of androidx.room:room-ktx than 2.6.1 is available: 2.8.5
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:9 :: A newer version of androidx.room:room-ktx than 2.6.1 is available: 2.8.5
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:9 :: A newer version of androidx.room:room-runtime than 2.6.1 is available: 2.8.5
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:9 :: A newer version of androidx.room:room-runtime than 2.6.1 is available: 2.8.5
  - GradleDependency /home/runner/work/DALVETER/DALVETER/gradle/libs.versions.toml:9 :: A newer version of androidx.room:room-runtime than 2.6.1 is available: 2.8.5
  - ChromeOsAbiSupport /home/runner/work/DALVETER/DALVETER/app/build.gradle.kts:41 :: Missing x86_64 ABI support for ChromeOS
  - VectorPath /home/runner/work/DALVETER/DALVETER/app/src/main/res/drawable/dv_starter_basemap.xml:16 :: Very long vector path (5495 characters), which is bad for performance. Considering reducing precision, removing minor details or rasterizing vector.
  - UsableSpace /home/runner/work/DALVETER/DALVETER/app/src/main/java/ru/dikora/app/data/ai/AiProviderArchitecture.kt:330 :: Consider also using `StorageManager#getAllocatableBytes` and `allocateBytes` which will consider clearable cached data
  - UsableSpace /home/runner/work/DALVETER/DALVETER/app/src/main/java/ru/dikora/app/data/journal/JournalRepository.kt:480 :: Consider also using `StorageManager#getAllocatableBytes` and `allocateBytes` which will consider clearable cached data
  - UsableSpace /home/runner/work/DALVETER/DALVETER/app/src/main/java/ru/dikora/app/data/journal/JournalRepository.kt:500 :: Consider also using `StorageManager#getAllocatableBytes` and `allocateBytes` which will consider clearable cached data
  - UsableSpace /home/runner/work/DALVETER/DALVETER/app/src/main/java/ru/dikora/app/data/journal/JournalRepository.kt:584 :: Consider also using `StorageManager#getAllocatableBytes` and `allocateBytes` which will consider clearable cached data
  - UsableSpace /home/runner/work/DALVETER/DALVETER/app/src/main/java/ru/dikora/app/data/journal/JournalRepository.kt:584 :: Consider also using `StorageManager#getAllocatableBytes` and `allocateBytes` which will consider clearable cached data
  - UsableSpace /home/runner/work/DALVETER/DALVETER/app/src/main/java/ru/dikora/app/data/journal/JournalRepository.kt:601 :: Consider also using `StorageManager#getAllocatableBytes` and `allocateBytes` which will consider clearable cached data
  - UsableSpace /home/runner/work/DALVETER/DALVETER/app/src/main/java/ru/dikora/app/data/journal/JournalRepository.kt:601 :: Consider also using `StorageManager#getAllocatableBytes` and `allocateBytes` which will consider clearable cached data
  - UsableSpace /home/runner/work/DALVETER/DALVETER/app/src/main/java/ru/dikora/app/ui/map/MbTilesViewer.kt:95 :: Consider also using `StorageManager#getAllocatableBytes` and `allocateBytes` which will consider clearable cached data
  - UsableSpace /home/runner/work/DALVETER/DALVETER/app/src/main/java/ru/dikora/app/ui/map/MbTilesViewer.kt:107 :: Consider also using `StorageManager#getAllocatableBytes` and `allocateBytes` which will consider clearable cached data
  - UsableSpace /home/runner/work/DALVETER/DALVETER/app/src/main/java/ru/dikora/app/data/map/OfflineMapCatalog.kt:306 :: Consider also using `StorageManager#getAllocatableBytes` and `allocateBytes` which will consider clearable cached data
  - UsableSpace /home/runner/work/DALVETER/DALVETER/app/src/main/java/ru/dikora/app/ui/screens/OfflineStorageUsagePanel.kt:35 :: Consider also using `StorageManager#getAllocatableBytes` and `allocateBytes` which will consider clearable cached data
- gradle.log markers (64 lines):
      BLOCKED: Real GGUF model file 'qwen2.5-0.5b-instruct-q4_k_m.gguf' (491400032 bytes) is not present in this test environment. In accordance with user constraints, the 491MB model is not bundled in git repository or base APK. Model must be downloaded via AiModelDownloadManager or provided via DIKORA_GGUF_PATH.
      MAP-FIXTURE native viewport=480x1050dp
      MAP-FIXTURE native before-touch toolbar=[748 Rect.fromLTRB(364.0, 17.0, 404.0, 57.0) / Rect.fromLTRB(364.0, 17.0, 404.0, 57.0) Cfg{...}] keyToIndex=[-1] tags=0/0 editable=0
      MAP-FIXTURE native after-touch-success toolbar=[748 Rect.fromLTRB(364.0, 17.0, 404.0, 57.0) / Rect.fromLTRB(364.0, 17.0, 404.0, 57.0) Cfg{...}] keyToIndex=[1] tags=1/1 editable=1
  
  StarterBasemapOverviewUiTest > firstOpenShowsBundledGeographyWithoutPersistingNetworkOptIn STANDARD_ERROR
      Invalid ID 0x00000000.
  
  StarterBasemapOverviewUiTest > firstOpenShowsBundledGeographyWithoutPersistingNetworkOptIn STANDARD_OUT
      MAP-FIXTURE default viewport=480x1050dp
      MAP-FIXTURE default before-touch toolbar=[13 Rect.fromLTRB(364.0, 25.0, 404.0, 65.0) / Rect.fromLTRB(364.0, 25.0, 404.0, 65.0) Cfg{...}] keyToIndex=[-1] tags=0/0 editable=0
      MAP-FIXTURE default after-touch-success toolbar=[13 Rect.fromLTRB(364.0, 25.0, 404.0, 65.0) / Rect.fromLTRB(364.0, 25.0, 404.0, 65.0) Cfg{...}] keyToIndex=[1] tags=1/1 editable=1
  
  StarterMapRootPointerProbeTest > nativeRootProbe STANDARD_ERROR
      Invalid ID 0x00000000.
  
  StarterMapRootPointerProbeTest > nativeRootProbe STANDARD_OUT
      MAP-POINTER mode=native iDown=1 iUp=1 iInsideDown=1 iInsideUp=1 iUntranslated=0 fDown=1 fUp=1 fInsideDown=1 fInsideUp=1 fUntranslated=0 lists=1 searchKey=true query=true catalog=false layers=false
  
  StarterMapRootPointerProbeTest > defaultRootProbe STANDARD_ERROR
      Invalid ID 0x00000000.
  
  StarterMapRootPointerProbeTest > defaultRootProbe STANDARD_OUT
      MAP-POINTER mode=default iDown=1 iUp=1 iInsideDown=1 iInsideUp=1 iUntranslated=0 fDown=1 fUp=1 fInsideDown=1 fInsideUp=1 fUntranslated=0 lists=1 searchKey=true query=true catalog=false layers=false
  
  StarterMapTargetPointerProbeTest > defaultTargetProbe STANDARD_ERROR
      Invalid ID 0x00000000.
  
  StarterMapTargetPointerProbeTest > defaultTargetProbe STANDARD_OUT
      MAP-TARGET mode=default phase=touch-opened iDown=1 iUp=1 iInsideDown=1 iInsideUp=1 iUntranslated=0 fDown=1 fUp=1 fInsideDown=1 fInsideUp=1 fUntranslated=0 rmDown=1 rmUp=1 rmConsumedDown=1 rmConsumedUp=1 rmConsumedMove=0 rfDown=1 rfUp=1 rfConsumedDown=1 rfConsumedUp=1 rfConsumedMove=0 tiDown=1 ti
  
  StarterMapTargetPointerProbeTest > nativeTargetProbe STANDARD_ERROR
      Invalid ID 0x00000000.
  
  StarterMapTargetPointerProbeTest > nativeTargetProbe STANDARD_OUT
      MAP-TARGET mode=native phase=touch-opened iDown=1 iUp=1 iInsideDown=1 iInsideUp=1 iUntranslated=0 fDown=1 fUp=1 fInsideDown=1 fInsideUp=1 fUntranslated=0 rmDown=1 rmUp=1 rmConsumedDown=1 rmConsumedUp=1 rmConsumedMove=0 rfDown=1 rfUp=1 rfConsumedDown=1 rfConsumedUp=1 rfConsumedMove=0 tiDown=1 tiU
  
  StarterOfflineMapCatalogNavigationTest > starterMapOpensLocalCatalogWithoutEnablingOnlineMaps STANDARD_ERROR
      Invalid ID 0x00000000.
  
  WeatherAstronomyMapFreshnessTest > solarTimesAreAbsentWhenMapOwnerCannotBeRead STANDARD_ERROR
      Invalid ID 0x00000000.
  
  WeatherAstronomyMapFreshnessTest > solarTimesDisappearWhenMapCoordinatesMove STANDARD_ERROR
      Invalid ID 0x00000000.
  
  WeatherCityPilotReadingsUiTest > expiredPilotReadingsPrecedeSourceAndStayReadableWhenDetailsOpenAt200Percent STANDARD_ERROR
      Invalid ID 0x00000000.
  
  WeatherCityPilotReadingsUiTest > unlistedPilotLabelsCompactDeviceTimeWithoutBorrowingNeighborOffset STANDARD_ERROR
      Invalid ID 0x00000000.
  
  WeatherCityPilotReadingsUiTest > canonicalPilotShowsCompactCityTimesAcrossMidnightAt200Percent STANDARD_ERROR
      Invalid ID 0x00000000.
  
  WeatherDiaryLinkPreservationUiTest > editingDoesNotAttachUnlinkedObservationToSelectedMap STANDARD_ERROR
      Invalid ID 0x00000000.
  
  WeatherDiaryLinkPreservationUiTest > editingDoesNotAttachUnlinkedObservationToSelectedOuting STANDARD_ERROR
      Invalid ID 0x00000000.
  
  WeatherDiaryLinkPreservationUiTest > newObservationsStillInheritSelectedDefaults STANDARD_ERROR
      Invalid ID 0x00000000.
  

<details><summary>gradle.log tail</summary>

```
eCommitsTheSameAction STANDARD_ERROR
    Invalid ID 0x00000000.

DikoraSwipeCommitUiTest > labelAndAccessibleAlternativeAreVisible STANDARD_ERROR
    Invalid ID 0x00000000.

DikoraSwipeCommitUiTest > fullSwipeCommits STANDARD_ERROR
    Invalid ID 0x00000000.

DikoraSwipeCommitUiTest > shortDragIsRejectedAndResets STANDARD_ERROR
    Invalid ID 0x00000000.

MapsforgeSyntheticRasterTest STANDARD_ERROR
    [Robolectric] WARN: Android SDK 36 requires Java 21 (have Java 17). Tests won't be run on SDK 36 unless explicitly requested.

> Task :app:preDebugAndroidTestBuild SKIPPED
> Task :app:generateDebugAndroidTestResValues
> Task :app:generateDebugAndroidTestLintModel
> Task :app:extractProguardFiles
> Task :app:generateDebugLintReportModel
> Task :app:generateDebugUnitTestLintModel
> Task :app:lintAnalyzeDebug
> Task :app:lintAnalyzeDebugAndroidTest
> Task :app:lintAnalyzeDebugUnitTest

> Task :app:lintReportDebug
Wrote HTML report to file:///home/runner/work/DALVETER/DALVETER/app/build/reports/lint-results-debug.html

> Task :app:lintDebug

Deprecated Gradle features were used in this build, making it incompatible with Gradle 9.0.

You can use '--warning-mode all' to show the individual deprecation warnings and determine if they come from your own scripts or plugins.

For more on this, please refer to https://docs.gradle.org/8.9/userguide/command_line_interface.html#sec:command_line_warnings in the Gradle documentation.

BUILD SUCCESSFUL in 11m 1s
41 actionable tasks: 41 executed

```
</details>
