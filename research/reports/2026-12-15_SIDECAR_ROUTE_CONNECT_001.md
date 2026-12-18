# DALVETER — SIDECAR-INTEGRITY-001 / ROUTE-INTEGRITY-002 / CONNECT-FILES-001

Date: 2026-12-15 UTC. Branch development/place-integrity-20261215. Base dfd4a8ac56fbc9b52765332628559f24c5f3dfed. Source 84311d141206d9ef45faa5736e4bba56e3e7e5ef.

## Changes
- 10ed522da04fb1cf5c53223d8f0f3cb38765dfe0: maintenance history and planner preparation sidecars enforce strict bounded JSON before reading/writing; unknown fields block mutation, preserving original data. PlaceVisitStore pending Room version must be Long rather than a lossy Number conversion.
- cd00ca0c24c49ea971b3eb2aa9ace23da829ee43: route library checks strict JSON before parsing, validates known fields before rewriting/import, checks stop counts before mapping, verifies encoded round trip. Unknown fields can be read but not silently discarded. Reverted extra synchronous no-op PlaceVisitStore rewrites; original no-op behavior retained, exact Long requirement retained. 
- 9da9c689b151a0238feb4b3f0ad329f1093937bc: added three host JSON guard scenarios and corrected JUnit float comparison. Six Android test methods across sidecar, route and visit stores NOT_RUN.
- 84311d141206d9ef45faa5736e4bba56e3e7e5ef: CONNECT directory inventory differentiates nonexistent from invalid/inaccessible directories, rejects recognized symbolic-link profile/history entries, reads GPX without following leaf symlinks, validates bounded stream return counts, rechecks restore destination immediately before move. Three host tests. Existing private directory assumption remains; this is not race-proof against arbitrary external filesystem edits or symlinked ancestors. Incomplete profile directories and malformed recognized entries may now block inventory rather than disappear; recovery UI remains a future task. No format or database migration.
- 12 distinct source/test/workflow files; 4 source commits; six new JVM scenarios and six Android methods overall. No new dependency.

## Actual checks
- Previous history/favorites source 8ef6334b0edc94fc6bd3fa77a7ca6300360deb4f host run 49613964249 SUCCESS.
- Intermediate sidecar/route/test source 9da9c689b151a0238feb4b3f0ad329f1093937bc host run https://github.com/turrope13/DALVETER/actions/runs/49616177696 SUCCESS, all 8 jobs. Earlier intermediate host run cancelled by subsequent push; not a pass.
- Current host https://github.com/turrope13/DALVETER/actions/runs/49617364861 : SUCCESS; 8/8 successful jobs, 38/38 named host groups PASS in available logs. CONNECT job 152802906300 confirmed PASS, backup job includes backup-safety. Android adapters and Robolectric are not compiled/executed by host checks.
- Current Detekt https://github.com/turrope13/DALVETER/actions/runs/49617364814 FAIL 14003 vs fixed baseline 14037. Exceeded rules LongMethod 142/141, ReturnCount 218/214, ThrowsCount 69/66, TooGenericExceptionCaught 224/223, TooManyFunctions 55/54. 47 net fewer findings than initial 14050, not 47 verified bugs. No suppression or threshold change.
- Current MobSFscan https://github.com/turrope13/DALVETER/actions/runs/49617364931 FAIL. 2026-12-15T18:39:03.7055548Z android_task_hijacking2 files= 1 severity= ERROR; 2026-12-15T18:39:03.7091468Z MobSFscan exit code: 1
- PR #4 mergeable=true at check; no merge. PR #2/#3 draft and previously mergeable, not approved for integration merely by this status. No Android build/device QA, no APK/AAB, no paid resources, no DroidBridge, no production restore. Context Mode real runtime NOT_RUN.

## Next
Confirm final CI, review remaining data writers and security risks, validate Android-specific tests and integration in authorized release stages. Existing release gates remain open.
