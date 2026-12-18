# Restore transaction coordinator — implementation audit

Дата: 2026-12-18 (МСК).

## What already exists

На candidate №068 уже присутствуют:

- `RestoreTransactionCoordinator.kt` — экспериментальный synchronous coordinator;
- `RestoreOperationJournal.kt` — AtomicFile journal with conflict/uncommitted/invalid-record guards;
- `RestorePreparationCoordinator.kt` — baseline/candidate snapshots and readback;
- `RestoreAdmission.kt` — writer/exclusive lease primitive;
- `RestoreTransactionCoordinatorTest.kt` — tests for commit, rollback, failed rollback, interrupted APPLYING, cancellation, isolation loss, invalid checkpoints, concurrent/reentrant execution, operation mismatch and recovery.

## Source-only evidence

Actions [50233907168](https://github.com/turrope13/DALVETER/actions/runs/50233907168) completed successfully:

- targeted/provenance job: PASS;
- Android source-only JVM/Lint job: PASS;
- package absence check: PASS.

The exact test source lists the following coordinator cases: confirmed application commits; partial application rollback; failed rollback requires recovery; existing APPLYING never replays candidate; cancellation preserves APPLYING; invalid checkpoint never writes; lost isolation blocks; failed live verification rolls back; baseline invalidation requires recovery; restart during preparation aborts; concurrent/reentrant execution blocked; cancellation releases admission; missing isolation/mismatched operation never writes.

## Critical integration gap

The coordinator is not wired into the public `BackupArchiveManager.restore(input, mode)` path. That path still intentionally returns a fail-closed error after validation/gate checks because:

- `stagingCoordinator` is null;
- `rollbackCoordinator` is null;
- `exclusiveOperationCoordinator` is null;
- the method explicitly states that cross-store transactionality is unproven.

Therefore the implementation and tests prove a guarded experimental protocol, not production restore.

## Next implementation boundary

Before enabling public restore, an adapter must bind all 11 modules/sidecars to the coordinator, provide real exclusive admission across every writer, persist operation-specific checkpoints, verify live readback and implement recovery after process death. This requires a separate product change and full source/JVM regression; APK runtime testing can follow only after that gate is green.
