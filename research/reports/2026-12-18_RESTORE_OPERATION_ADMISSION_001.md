# Restore: admission tied to one experimental execution

Draft [#430](https://github.com/turrope13/DALVETER/pull/430), baseline `bc61eed5f5e453c1194c4927613b3fe4fcd401fc`. Source `c98ec84ec12be5da9aa0dc593d420376424357a5`: only RestoreTransactionCoordinator.kt and its regression suite are product/test donor paths.

The synchronous coordinator owns a genuine exclusive lease from the existing LocalRestoreWriteBarrier and freezes the requested UUID at admission. It holds the lease through journal transition, candidate mutation, live readback and any baseline rollback. The current journal is still checked before mutation and durable transition; mutable adapter identity and loss of adapter-provided isolation are refused. A claimed adapter isolation boolean alone never overrides an existing ordinary pilot writer. The static reentrancy guard and existing after-APPLYING recovery (never replay candidate) remain intact.

Three new controls use the actual experimental entrypoint: active ordinary pilot writer blocks before APPLYING and allows retry after release; in-memory test caller and synthetic local file prove writer rejection during apply/readback and exact baseline bytes after a candidate-readback failure; changed UUID during verification leaves PREPARED untouched. Existing suite covers lost adapter isolation, failed rollback, cancellation and competing coordinator. [RED baseline 597b202](https://github.com/turrope13/DALVETER/actions/runs/50247374372) and [GREEN c98ec84](https://github.com/turrope13/DALVETER/actions/runs/50247378301), guarded package-free `:app:testDebugUnitTest --tests ru.dikora.app.data.backup.RestoreTransactionCoordinatorTest`; exact outcomes below.

This is pilot, process-local admission, not a global writer barrier. Only mutations already using LocalRestoreWriteBarrier are covered by this lease. No claim that all Room writes, media and place-link sidecars, every SharedPreferences store or async/background writer participate; direct writes outside the pilot wrapper remain out of scope. The lease is released on return/throw, even on RECOVERY_REQUIRED; it cannot retain authority after process death. No production adapter, live database restore, readback via all real readers, process-death windows between candidate/rollback bytes and journal persistence, or cross-store durability tested. The adapter must keep stores closed after an uncertain outcome; the coordinator cannot enforce that across the process/app. Public restore remains blocked and #425 UI untouched. Do not integrate workflow; reversible via reverting two app paths only.


## Final exact CI

- [RED job 154974137399](https://github.com/turrope13/DALVETER/actions/runs/50247374372/job/154974137399), exact `597b20209522d3882a11a7a0d7b80d70e228b030`: 14 PASS, 3 FAIL, zero skips. All three intentional assertions reached: an already active writer failed to block the old coordinator (line 62); coordinator incorrectly advanced PREPARED → APPLYING after adapter UUID changed (line 108); callback obtained an ordinary writer lease instead of null (line 114). No infrastructure failure substituted for the intended RED.
- [GREEN job 154974150291](https://github.com/turrope13/DALVETER/actions/runs/50247378301/job/154974150291), exact `c98ec84ec12be5da9aa0dc593d420376424357a5`: 17 PASS, zero failures and skips; task graph/package absence guard passed. Byte-exact rollback means the synthetic fixture bytes, not all production stores. Both jobs source-only, no APK/AAB artifacts. No repeat run initiated.

Allowed donor paths:
- `app/src/main/java/ru/dikora/app/data/backup/RestoreTransactionCoordinator.kt`
- `app/src/test/java/ru/dikora/app/data/backup/RestoreTransactionCoordinatorTest.kt`

Do not transplant the temporary workflow; public restore stays BLOCKED.
