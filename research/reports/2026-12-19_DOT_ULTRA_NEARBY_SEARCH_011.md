# DOT ULTRA 011 — reduce local nearby-place search allocations

Baseline: `6f6ab3372fb3442762eff781d525f083586e1660`, draft #437. Empty searches no longer build field sequences; multi-term searches reuse an invocation-local match buffer which is cleared for each place. The result row is constructed only when it enters the bounded heap. Normalization, tie ordering by distance and ID, total/excluded counts, conflict policy and the cancellation points are unchanged.

- Host differential: 600 seeded searches across mixed queries, radius, limits, duplicates and filters matched the previous result objects. Tests include a multi-term match spanning fields without mixing between records; Android JVM test added.
- Kotlin 2.0.21 / JDK 17, 10,000 synthetic matching places, limit 50. With ThreadMXBean, 10 paired warmup iterations and median of 9 alternating readings: empty query 3,012,400 → 1,335,736 bytes allocated (~56% less); two-term query 11,812,752 → 10,376,128 (~12% less). This is thread allocation on a host fixture, not peak memory or Android performance.
- No APK/AAB or workflow changes. Device and UI operation are not claimed.
