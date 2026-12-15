# DALVETER — GitHub open-source integration 075–078
2026-12-14. Public third-party repositories only; no DALVETER upload, no build, no change to remote repository.
Integrated: google/open-location-code, Apache-2.0, exact revision 448c1cb287d259c30c453474383a31467b632ac6.
https://github.com/google/open-location-code/tree/448c1cb287d259c30c453474383a31467b632ac6
Original Java implementation copied without modification; source header retained. Apache license copied in full to app assets. No root NOTICE found at this revision.
Git blob and SHA-256 verified on device:
- OpenLocationCode.java: blob 37b3663609fd008b76f435654fa0d743f3db8c4e, SHA256 b60c4f819238c7dc92d4fc7440744863e4fa97b22c8a1941cda5a0ea5b1b1d40.
- LICENSE: blob d645695673349e3947e8e5ae42332d0ac3164cd7, SHA256 cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30.
- encoding.csv: blob 534299cf7eb38317959b1297e422f892680b7dc7, SHA256 a91e870bdf5311499666ef72424fa81d701aabe447b5e3afb12ca1ed7dcd818b (302 data rows).
- decoding.csv: blob ca61b525f7fc93383cb4127732966169f7a792da, SHA256 af16026687a36e4b8c6c66f46eb4643d044dfb913cbc9fc77632be4904e5a78b (420 data rows).
No new Gradle dependencies or network service, no API key or Play Services. Standard Java source folder; host Java compiled with --release 17. Adapter validates finite coordinate ranges, rejects short, padded and oversized input, uses full 10-character code for encoding, decodes full unpadded codes of 10–15 digits. UI shows the bounding box and center, explicitly not an exact GPS fix. Coordinates are manual, held in ephemeral Compose state, copied only on action. Integrated in two existing field tool panels. Android build and UI test not performed.
Actual host tests: original Java source hash matched phone; adapter and checks hash matched phone; 30,025 assertions passed, 10,000 seeded points, three known upstream encoding examples, invalid input, antimeridian and pole cases. The entire 722-row upstream CSV corpus is retained for follow-up; optional --upstream branch of local test script was not executed yet. Default check-plus-code.sh runs the tested adapter/random assertions.
Potential further reusable solutions (public documentation checked, not integrated in this change):
- https://github.com/kylecorry31/Trail-Sense — MIT source, offline sensor/field tools. Check individual components and separate text/media licenses.
- https://github.com/abrensch/brouter — offline OSM routing with elevation; evaluate service API, routing graph provenance/size and license at pinned revision.
- https://github.com/jenetics/jpx — Apache-2.0 GPX library; compare against current bounded parser and schema; Android API/Java compatibility requires verification.
- https://github.com/geographiclib/geographiclib-java — MIT/X11 geodesics; library 2.1 previously saved in RESEARCH; spherical model remains coherent, do not replace piecemeal.
- https://github.com/mapsforge/mapsforge — already used in build.gradle.kts, LGPL v3 with documented exceptions; verify exact version and legal notices before release.
- https://github.com/organicmaps/organicmaps — Apache-2.0 code; binary map data separate license; do not copy ready maps without permission.
- https://github.com/maplibre/spatial-k — MIT geospatial library; evaluate supported Android versions, size and overlap.
- https://github.com/ticofab/android-gpx-parser — Apache-2.0 Android GPX parser; compare XML security and supported GPX structures.
- https://github.com/oxqux/BaroSense — MIT code; review pressure sensor lifecycle and measurement limits before reuse.
Only the pinned Open Location Code was actually integrated in this cycle; other projects are research candidates. Avoid unnecessary app rewrites or extra dependencies.
