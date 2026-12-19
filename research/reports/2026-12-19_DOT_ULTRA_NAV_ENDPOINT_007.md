# DALVETER: exclude the nonminimal endpoint on a monotone route leg

Parent `a14847840f1a37075ca0d22910b6ec1e535412b8` passed [50413676471](https://github.com/turrope13/DALVETER/actions/runs/50413676471): 1,762 passed, one skipped, zero Lint errors; verified package absence.

For a 44.48 m equatorial leg, a fix just beyond one end and about 111 m perpendicular to it gave endpoint distances of approximately 111.20 and 120.18 m. With 10 m position uncertainty, the old projection treated both endpoints as possible positions along the same leg, dropping geometric progress even though distance is monotone. The added host test reproduces this at both ends.

On a spherical minor arc, an interior closest point still wins as before. If neither the closest nor the farthest great-circle direction lies on the arc, keep just the nearer endpoint. If there is a distance maximum on the arc, endpoints can be distinct local minima; keep both. An equidistant position (e.g. pole above an equatorial leg), a route crossing, and overlapping return legs still remain ambiguous. This is a geometric reference on a planned route, not a measure of travel, safety or GPS accuracy.

RED: 58 pass, one expected regression fails on the exact parent. GREEN: 59/59 package-free navigation and 48/48 maps/field checks; targeted JUnit tests added for Android CI. No physical GPS, renderer or APK/AAB claim.
