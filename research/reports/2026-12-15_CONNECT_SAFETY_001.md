# DALVETER — CONNECT-ADMISSION-001 / CONNECT-LIFECYCLE-002 / SAFETY-REMINDERS-001

Date: 2026-12-15 UTC. R02, R06, R10 advanced, not closed.
Branch: development/place-integrity-20261215
Starting checkpoint: ace8487e4e5db30a91d8810aa485ff406c482919
Source candidate: 9f2ac9d55681e0941c487f29721b6a4ea9df61c4
Integration: draft PR #4 https://github.com/turrope13/DALVETER/pull/4, based on data-safety, not merged.

## Actual implementation
CONNECT-ADMISSION-001 (5cca53ae8d95e2fb28b9ba071a81f4f96367c9d9): production ConnectBackgroundLease acquires shared restore writer admission on reservation and retains it through STOPPING, pending network and storage operations. Service releases after parent SupervisorJob completion, not just scope.cancel or onDestroy entry. Failed service initialization handled. Unclaimed starts expire after launch window; expiration of a claimed session does not release admission.
CONNECT-LIFECYCLE-002 (ebffa77c07054ccbf7cf63ffa08460194902c95e): rejected/stale/duplicate launch can discard only unclaimed matching reservation; pending config checked before claim; stopService(false) and stop exception do not release claimed admission. Monotonic time checks avoid negative deltas. Four new CONNECT host scenarios; previous lease tests use isolated barriers to avoid leaking global admission.
SAFETY-REMINDERS-001 (9f2ac9d55681e0941c487f29721b6a4ea9df61c4): shared SafetyReminderReconciler serializes alarm scheduling and cancellation across instances under writer admission. Reloads and validates current plan set before obsolete cancellation and registration; malformed or duplicate IDs fail closed without altering alarms. Receiver rescheduling checks current identity/deadline/status; stale requests cannot knowingly replace new deadlines. Boot receiver and SafetyScreen use fresh reconciliation; partial failures remain visible. Cancellation propagates in pure coordinator and releases admission. Existing actual notification delivery remains ungated, inexact alarm strategy and permissions unchanged. Seven new host scenarios; integrated into check-all, expanded data shard and path filters.

## Evidence
Prior MAP/GPS run https://github.com/turrope13/DALVETER/actions/runs/49607297571 historical success, 36 named groups.
CONNECT candidate https://github.com/turrope13/DALVETER/actions/runs/49608368551 completed SUCCESS; 8/8 jobs; CONNECT job 152770730927 log explicitly PASS connect.
Final source run https://github.com/turrope13/DALVETER/actions/runs/49608786408: completed / success; 8/8 successful jobs, 37 named host groups PASS in available logs at checkpoint. regression (backup): 2; regression (connect): 1; regression (weather-storage): 4; regression (tracks): 4; regression (data): 5; regression (maps): 6; regression (field): 6; regression (repository): 9. Final CONNECT job 152772042270 and data job 152772042462 explicitly passed connect and safety-reminder-reconciler. Expected complete group count 37. Eleven new scenario cases, not eleven separately reported CI jobs. No local execution claimed for this cycle.
GitHub connector used for bounded source reads, atomic tree commits and expected-head nonforced branch updates. Previous source was current at start. Context Mode real runtime not used; no claimed token savings. No new dependency or paid service configured. Standard public host-only runner; no APK/AAB. No automatic merge.

## Official documentation used
https://developer.android.com/develop/background-work/services
https://developer.android.com/reference/android/app/Service
https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-job/
https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-job/children.html
Parent coroutine completion waits for child completion; cancelling a job alone is insufficient. No third-party code copied.

## Limits and review before release
Android/Compose compilation, Robolectric, device tests and service cancellation/notification lifecycle NOT_RUN. Pure tests validate lease and coordinator contracts, not actual Android callback timing. Pending timeout uses Handler uptime delay and elapsedRealtime validation; deep sleep can delay timeout. A claimed service whose completion is never reported remains blocked (fail closed), not force-released. Process death and independent process isolation not proven. Ordinary restore leases are not mutual exclusion among all data writes; SAFETY storage can still change after fresh read, and alarm delivery retains its existing last-minute revalidation. Future production restore must reconcile alarms after completion, including a reschedule rejected during exclusive admission. UI may still need retry of obsolete-notification cleanup after failure. scheduleAll now reconciles current stored plans rather than blindly registering supplied snapshots. No activation of public restore; existing safety delivery not suppressed. Prior Detekt, MobSFscan, ktlint findings remain open. No new release gate closed or readiness percentage.

## Files
11 source/test/config files: ConnectBackgroundLease.kt, ConnectBackgroundService.kt, ConnectChecks.kt, SafetyReminderReconciler.kt, SafetyReminderScheduler.kt, SafetyScreen.kt, SafetyReminderReconcilerChecks.kt, check-safety-reminder-reconciler.sh, check-all.sh, run_expanded_host.py, dalveter-expanded-host.yml. Plus this report, restore coverage doc and checkpoint.

## Next
Review remaining preference and DAO writers and service ownership; persistent alarm reconciliation and recovery before public restore; security findings with exact changed-path evidence; integration of #4/#3/#2. Keep packaging deferred.
