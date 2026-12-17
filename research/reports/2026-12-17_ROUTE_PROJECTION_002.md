# DALVETER Route Projection 002 — 17 December 2026

Base: candidate №040, PR #296, source `74a21cd2f9b69116037624ca40bd641025a281d0`. Isolated draft; no merge.

## Reproduction and scope

From a point about 638 m east of a single northbound planned leg, roughly 30 m before its end, GPS-accuracy tolerance of 5 m treated that leg's end and its interior nearest point as two different passes. The route panel could show deviation but not geometric progress, remaining length, or the next stop. The same defect appears on one eastbound leg across the antimeridian.

A finite short arc with an in-arc nearest projection now contributes that projection only. Where no interior minimum is available, endpoint alternatives remain eligible (exact-pole control); repeated/overlapping segments, crossings, closed start/finish and parallel legs retain conservative ambiguity. Planned geographic progress remains geometric only, not traveled distance, a path recommendation or an ETA. No GPS request, sensor, file, persisted data, map catalog, database schema, identifiers or localization changes.

## Source-only verification

Exact parent Kotlin sources fetched by Git SHA for the eight files in `scripts/local/check-navigation.sh`, then compiled together with the modified host fixture under cached Kotlin compiler 2.0.21 and JDK 17. No new downloads, dependencies or external source were used.

- RED (parent production with new fixture): 52 PASS / 2 FAIL, both remaining values absent for a unique single-leg projection.
- GREEN (same fixture with production fix): 54 PASS / 0 FAIL, including ordinary and date-line single legs, exact polar ambiguity, crossing, return overlap, candidate matching, cancellation and 500-stop bound.
- Full Android JVM suite/Lint, live GPS/maps/routes or emulator, APK/AAB, signing, RuStore: NOT_RUN for this donor.

Rollback: revert this donor commit / omit the two code-test paths from integration; nothing requires migration or data repair.
