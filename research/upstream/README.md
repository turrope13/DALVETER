# Upstream reference files — not compiled or integrated

All 32 source files are unmodified upstream Kotlin or Java references; GitHub blob SHA equality was verified after upload. They remain outside app/ and must not be executed as independent applications. Resolve their dependencies and run tests before any adaptation.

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

## Trail Sense — MIT
Revision 149973ab6d8c2c60b26508b92b23e3d424f654ee. Eight reference files covering altitude, distance, coordinates, battery estimation and turn-back service. [License](../license-evidence/kylecorry31__Trail-Sense.txt). Survival guide content not copied.

## BRouter — MIT
Revision 785a0e02ef630f24a1bf36dacde40cfa1fd0b1dd. Four utility files: angle, distance, median filtering and heap. [License](../license-evidence/abrensch__brouter.txt). Not a complete routing engine; route profiles and map data are excluded.

## Astronomy Engine — MIT
Revision 865d3da7d8112bbc7911238052c6af4aaf877181. Original Kotlin/JVM astronomy.kt. [License](../license-evidence/cosinekitty__astronomy.txt). Not yet compiled or tested in DALVETER.

The exact upstream paths, revisions and original blob hashes are in [UPSTREAM_FILES.json](../UPSTREAM_FILES.json). Run `python3 research/audit_upstream.py` for an offline integrity check.

## Additional Sol algorithm references
Eight additional pinned MIT Kotlin sources: Geography, TrilaterationResult, Meteorology, PressureTide, ComplementaryFilter, KalmanFilter, RDPFilter and MedianFilter1D. Intended for comparing navigation calculations, weather estimates, sensor smoothing and track simplification. They are original references only and may require additional dependencies. All eight stored blob hashes match upstream. See [manifest](../UPSTREAM_FILES.json).
