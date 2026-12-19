# DOT ULTRA 009 — reduce GPX preview allocations

Baseline: `aa4984425498dd798eb712e95447d9db58c560fa` in draft #437. GPX track preview checks ancestry by validated root and direct stack positions, not by joining strings on every SAX event. The stack and tags remain the same; namespace handling, parser protections, cancellation and all limits are unchanged.

- The GPX preview host harness passed 15/15 including ignored foreign and extension geometry, and rejection of an unexpected native parent.
- Side-by-side Kotlin 2.0.21 / JDK 17 comparison, seed 37: 600 synthetic documents across six ordinary, extension and invalid ancestry/name classes had equal parsed results or equal error class and message.
- The same JVM compiled the old and new implementations together. On a synthetic 10,000-point, one-segment document (identical points at 55,37), after 20 paired warmups, 11 alternating measurements with ThreadMXBean yielded median thread-allocated bytes **20,624,920 → 17,744,200**, about **14% less**. This measures allocations, not live heap, Android RAM or runtime speed. The fixture is synthetic.
- Android CI/device SAF and preview UI performance are separate. No write to track storage, workflow change, APK/AAB or release.
