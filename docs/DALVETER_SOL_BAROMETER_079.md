# DALVETER — Sol barometric field tools and Plus Code verification
2026-12-14. Public GitHub source read only. No app repository upload.
## Upstream
https://github.com/kylecorry31/sol/tree/b3d288ac5bebeabe4439eb8853b25d00d43e3f3d
Sol, Copyright (c) 2020 Kyle Corry, MIT. Core logic behind Trail Sense.
Original Meteorology.kt preserved outside the app source in RESEARCH/HUNTING/SOL_BAROMETER_079.
Git blob 92513080220dc0d5d256f3fb65a1609d759981a6; SHA256 ca5d20301e1fbcf2746b712742dfb3dd1bfa57ec43d98cc15b8cd8b1166b0156.
Original LICENSE: Git blob 110dfbae45e8e7b239e3bdbb8fefea97c88814b9; SHA256 a7e964475cb19a341abfdf11161568a203f39ae64a8df8f97a708449f8e04fa5. Bundled unmodified in app assets/licenses/sol-mit.txt.
Adapted only Meteorology.getAltitude arithmetic, not the full library. Changes: Double inputs, bounded validation, explicit reference pressure, difference of two pressure altitudes. No new Gradle dependencies or network. No prediction of actual terrain elevation or safe path. Standard reference is explicitly distinguished from local measured pressure.
## Android sample
https://developer.android.com/reference/android/hardware/SensorEvent
https://developer.android.com/reference/android/hardware/SensorManager
https://developer.android.com/develop/sensors-and-location/sensors/sensors_overview
FieldPressureProvider uses monotonic timestamps, 3-second timeout, filters pressure outside 300–1100 hPa and accuracy outside Android reported levels 1–3. Low quality is labelled. Unregister requested on success, cancellation and errors, including registration race. One user-initiated sample, no continuous background listener; a short request can finish during app backgrounding. Missing or unknown quality leaves manual input available. Actual sensor and lifecycle behavior and Android compile are not tested.
FieldBarometerPanel is integrated in HuntingFieldPanel. User enters or explicitly copies a sample; no auto GPS or pressure upload. Approximate formula; weather can dominate altitude change.
## Tests
Exact matching Kotlin core and checks compiled on host Kotlin 1.9.0/JVM target 17; 7 scenarios pass, including 10000 seeded pressure pairs.
Open Location Code exact existing Java sources retested with 25 encoding and 25 decoding CSV rows extracted from the verified full device files. Sample SHA256s 043a478dcf435b85a451bfef7b706618b60aabc5080216b5cc8083f7cda25ee9 (encoding), 6692e2f16368e48f574e44c5f3c68bd07e9e2beb855390c379e43c1608e39daa (decoding). New default script executes these rows plus adapter tests; 30175 assertions pass. Full upstream files retained on phone (722 rows); complete host transfer unavailable, full run NOT claimed. Optional --upstream remains. Both local scripts actually run on host using matching source; no Android APK/AAB or full check-all run.
No paid service. No new third-party dependencies. No GitHub writes. No source uploaded to remote repository.
