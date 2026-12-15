# DALVETER LOCAL — cycle 003

Baseline: DALVETER_LOCAL_002.zip. No GitHub, network services, accounts, purchases or changes to storage schemas.

## User-facing changes in source

- Field mode: new offline destination calculator using initial true bearing and distance on a spherical Earth; signed decimal coordinates can be copied. Zero distance returns the original point, positive distances from an exact pole are rejected; inputs are bounded and non-finite numbers rejected. No route finding or magnetic declination model.
- Saved routes (route studio and linked planner routes): optional time/fuel estimate based on complete geometric distance, user-entered distance multiplier, speed, stops, consumption and reserve. Incomplete geometry yields no estimate. It is not a real road distance or ETA.
- Planner: water, food and cost targets can now be compared with manually entered stock, with deficits and surpluses. Unknown values stay unknown, explicit zero is accepted. These comparisons do not assess survival or safety needs.
- Calculation fields use Compose and rememberSaveable; no persistent stock schema or automatic modification to the trip, inventory, route or user records. Actual Android UI rendering is not verified.

## LOCAL LAB

- Eight additional host JVM scenarios, including 270 combinations of coordinates, bearings and distances in one scenario. Five JUnit regression tests were added for future Android Gradle runs; these JUnit tests have not been run.
- New comparison tool detects a previously passing check becoming non-passing or absent, and unexpected removed paths in the source/test/resource/script inventory. It records additions and modified SHA-256 digests. Three synthetic tests validate comparator behavior. Does not detect every possible functional regression.
- Run all offline checks: `python scripts/lab/run.py --out docs/local-lab-003`
- Compare: `python scripts/lab/compare.py docs/local-lab-002/report.json docs/local-lab-003/report.json --out docs/local-lab-003/regression.json`
- Detailed results and logs: `docs/local-lab-003/`.

## Unverified or blocked

Full Android build (SDK/NDK/Gradle/dependency cache), Android/Compose execution, emulator, actual GPS and other device features, full JNI/llama.cpp and 16 KiB verification, editorial fact checking. No APK built. No claim of release readiness. The scope was selected to connect existing route, field, and trip functions without schema migration.
