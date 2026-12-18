# DALVETER — SECURITY-MANIFEST-001 / BACKUP-EXPORT-001 / ANALYSIS-REVIEW-001

Date: 2026-12-15 UTC. R02, R03, R10 advanced; none closed.
Branch: development/place-integrity-20261215
Starting checkpoint: 71f0f4bb086230a96ddc6534d3d1a6796e27cfd8
Source candidate: 66adc18d7842f22d4098b842b9a4c67c5b8135aa
Integration: draft PR #4 https://github.com/turrope13/DALVETER/pull/4, based on data-safety, no automatic merge.

## Actual changes
SECURITY-MANIFEST-001: set application and launcher taskAffinity explicitly empty and launcher allowTaskReparenting explicitly false. Keep normal launch behavior, existing exported policy and minSdk 26/targetSdk 35; no SDK bump or compatibility removal. Four additional manifest policy test methods (missing/nonempty task affinity, secondary activity affinity, launcher launchMode review). Existing backup exclusions and source overlay checks remain.
BACKUP-EXPORT-001: LimitedBackupOutput checks cancellation before/after guarded writes and between 64 KiB chunks, retains sticky failure after a caught write failure, preserves byte counts and hashing. Cleanup uses Closeable.use to retain the original exception with suppressed cleanup failure; successful transfer with failed cleanup is not represented as full success. Eight new pure JVM export scenarios cover exact limit, oversize, mid-write cancellation, caught cancellation, validation failure, mismatched readback and cleanup failures on primary error and success. No archive format change. Added to local check-all, host backup shard and triggers.
ANALYSIS-REVIEW-001: inspected historical actual Detekt and MobSFscan logs. Extended existing read-only source workflows (Detekt, MobSFscan, preflight) to this branch; added launcher policy triggers. No threshold increase, suppression addition, broad formatting, APK/AAB or paid services. Atomic tree commit and expected-head nonforced update used.

## Confirmed test results
Historical source CI 49608786408 SUCCESS 37/37, not evidence for new source.
New candidate 66adc18d7842f22d4098b842b9a4c67c5b8135aa:
- Host https://github.com/turrope13/DALVETER/actions/runs/49609689709 : completed/success; 8/8 jobs, 38/38 named host groups PASS in all job logs. regression (field): 6; regression (connect): 1; regression (weather-storage): 4; regression (data): 5; regression (backup): 3; regression (tracks): 4; regression (maps): 6; regression (repository): 9. Backup job 152775256556 passed cycle-092, backup-safety and verified-backup-export. Eight new export scenarios executed inside that group.
- Preflight https://github.com/turrope13/DALVETER/actions/runs/49609689523 SUCCESS, 2/2 jobs. 81 Python tests PASS (includes four new manifest policy methods), source security policy 0 findings, release inventory 0 findings. Workflow policy, actionlint, zizmor passed existing policy; zizmor reports 33 existing suppressed findings, not an unsuppressed full clean audit.
- Detekt https://github.com/turrope13/DALVETER/actions/runs/49609689658 FAIL. Raw exit 2; 14050 findings vs budget 14037. ThrowingExceptionFromFinally now 0 vs budget 1 (historical actual finding was VerifiedBackupExport.kt:122). MaxLineLength 7126 vs budget 7132. Remaining increased rules: ComplexCondition 172/165, CyclomaticComplexMethod 275/272, LongMethod 142/141, MagicNumber 4676/4673, ReturnCount 216/214, ThrowsCount 68/66, TooManyFunctions 55/54, WildcardImport 327/326. Historical previous run 49599686506 had 14055 findings on a different tree; not an isolated before/after comparison. No budget changes.
- MobSFscan https://github.com/turrope13/DALVETER/actions/runs/49609689484 FAIL. 10 rules (9 INFO/no files, 1 ERROR/file android_task_hijacking2), exit 1. No finding hidden. Official Android guidance: Android 11/API30+ includes necessary OS fixes; individual manifest configuration only partially mitigates earlier variant. Source scanner 1.2.0 reads target from source uses-sdk; Gradle-managed source manifest has no uses-sdk, so scanner falls back to Android 8 level; inspected exact tagged code. It flags exported activity unless singleInstance plus empty affinity under that fallback. Do not change launch mode or falsify target solely to silence scanner. minSdk 26 remains real residual platform risk; merged manifest and device task behavior NOT_RUN. Security release gate remains open.
- No local execution claimed. Android/Compose compilation, Robolectric/instrumentation, actual OS task isolation and lifecycle NOT_RUN. Context Mode real runtime NOT_RUN; targeted connector reads and concise results used. No new dependency or paid service configured.

## References
https://developer.android.com/privacy-and-security/risks/strandhogg (official OS mitigation and legacy risk)
https://developer.android.com/guide/components/activities/tasks-and-back-stack
https://github.com/MobSF/mobsfscan/blob/1.2.0/mobsfscan/manifest.py (exact scanner fallback and rule)
No third-party source copied.

## Limitations and next
Empty affinity may change task navigation/notification entry and requires Android testing; no promise of full StrandHogg remediation. Decision to retain Android 8–10 compatibility pending release security review. Do not change minSdk without assessing affected devices. Export cancellation is cooperative between writes; blocking provider calls and arbitrary validation callback reads are not necessarily promptly cancellable. A failing destination may remain partial; readback confirms bytes, not provider durable storage. Keep public restore blocked. Next: targeted Detekt per-file diagnostics and corrections, review security compatibility policy, remaining raw writers and backup recovery, stacked PR review and Android validation when allowed. No release gate closed.

## Files
12 source/test/workflow files; report and checkpoint added separately. Manifest, manifest policy and tests; VerifiedBackupExport.kt, VerifiedBackupExportChecks.kt, check-verified-backup-export.sh; check-all.sh, run_expanded_host.py; expanded-host, lab-preflight, detekt and mobsfscan workflows.
