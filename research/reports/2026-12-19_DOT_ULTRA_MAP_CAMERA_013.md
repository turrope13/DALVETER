# DOT ULTRA 013: Exact bounds on stored map camera coordinates

Base: `1c79f51d5dbd7c67ca0eee22eced805e7174ffb4`; owner draft #437. Budget 0 ₽.

The private map camera reader previously accepted persisted latitude `90.00000000000000001` because its conversion rounded to `90.0` before validation. Likewise, a damaged record could accept a rounded longitude or a nonzero coordinate that becomes zero. This affects reads of malformed numeric records, not normal map editing or application-generated coordinates. Reject invalid decimal text before constructing the camera; no preference migration, rewrite, map changes or package creation. The existing camera recovery behavior for invalid records is unchanged.

Host RED: added out-of-range check failed on the exact base. GREEN: 10/10 on Kotlin 2.0.21, JVM target 17; 7,691 deterministic representable coordinate pairs retained exact IEEE bits, including explicit subnormal/signed-zero cases. Two Android JVM test cases added. No physical renderer, cold restart, Android preferences provider or offline map download tested by these checks.

Verified parent: run 50442917137 attempt 2, 1,767 passed / 1 skipped, Lint 0 errors; attempt 1 hit a separate non-reproduced GPS test thread error.
