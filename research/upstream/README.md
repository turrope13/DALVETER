# Upstream reference files — not compiled or integrated

All 11 files are unmodified upstream Kotlin references; GitHub blob SHA equality was verified after upload. They remain outside app/ and must not be executed as independent applications. Resolve their dependencies and run tests before any adaptation.

## Sol — MIT
Revision b3d288ac5bebeabe4439eb8853b25d00d43e3f3d.
Original paths: src/main/kotlin/com/kylecorry/sol/units/{Bearing,CompassDirection,Distance,DistanceUnits,Pressure,PressureUnits,Temperature,TemperatureUnits}.kt.
Source: https://github.com/kylecorry31/sol/tree/b3d288ac5bebeabe4439eb8853b25d00d43e3f3d/src/main/kotlin/com/kylecorry/sol/units
License: [original MIT text](../license-evidence/kylecorry31__sol.txt).
Use for reviewing unit conversions, compass directions and weather readings; compare to existing DALVETER helpers first.

## Now in Android — Apache-2.0
Revision 2982e63cb691ad49cd009aab43dc206fee6699c2.
Original path prefix: core/data/src/main/kotlin/com/google/samples/apps/nowinandroid/core/data/.
Files: SyncUtilities.kt, repository/OfflineFirstNewsRepository.kt, repository/DefaultSearchContentsRepository.kt.
Source: https://github.com/android/nowinandroid/tree/2982e63cb691ad49cd009aab43dc206fee6699c2/core/data/src/main/kotlin/com/google/samples/apps/nowinandroid/core/data
License: [original Apache text](../license-evidence/android__nowinandroid.txt). Preserve original notices. Review dependency and NOTICE obligations before incorporating into app.
Use for sync, local persistence, cache and search architecture. No claim of compatibility.
