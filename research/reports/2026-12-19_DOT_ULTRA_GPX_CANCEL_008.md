# DOT ULTRA 008 — GPX cancellation around provider handoff

Base: `f2d851948f683a46001db945364fc2337a677085`, draft #437. No product, workflow or packaging changes.

- Cancellation just after opening the destination still closes it once, writes no GPX bytes, propagates the same cancellation object, and leaves the private DVT bytes and revision unchanged.
- Cancellation raised at the first checkpoint after close propagates even after bytes have been handed off. The source remains byte-identical. This does not claim that a real provider will remove, preserve, or durably save the destination.
- Sensitivity checks in disposable source copies: removing only the post-open check failed the first new case; removing only the final post-close check failed the second. Deployed guards are unchanged.
- Kotlin 2.0.21 / JDK 17: GPX host 17/17 (15 before the test additions); exact-base navigation 59/59, GPX preview 14/14, map import commit 5/5, camera persistence 7/7. No Android document provider, process kill or physical device was exercised. No APK/AAB.
