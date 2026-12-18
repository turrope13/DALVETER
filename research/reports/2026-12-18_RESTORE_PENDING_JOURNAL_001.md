# Restore: pending journal write never authorizes startup or execution

Stacked draft [#433](https://github.com/turrope13/DALVETER/pull/433) on exact #430 `c98ec84ec12be5da9aa0dc593d420376424357a5`; corrected source/test head `65f86e427354a4390191a8466420dae8bc79188b`.

The existing diagnostic journal read intentionally preserves but ignores an uncommitted .new when a committed base or legacy backup exists. Startup authorization and the experimental coordinator now use a strict read instead: any pending .new prevents admission, without parsing/publishing its bytes, discarding it or promoting it. Strict compare-and-transition prevents explicit preparation abort and coordinator writes from overwriting pending evidence at the process-local journal gate. The ordinary diagnostic read and legacy/general preparation APIs are unchanged. Pending evidence requires manual policy/reconciliation; this intentionally prefers blocking over automatically guessing an authoritative state.

Synthetic tests: terminal plus pending next PREPARING rejects normal startup; a pending APPLYING introduced after preparation scan prevents abort and preserves both file contents; experimental execute refuses a pending APPLYING before mutations and preserves PREPARED and its sibling. Prior startup and operation-lease/rollback tests remain. [RED exact ef18e340](https://github.com/turrope13/DALVETER/actions/runs/50249260253), [GREEN exact 65f86e42](https://github.com/turrope13/DALVETER/actions/runs/50249285430), 24 expected focused source-only Robolectric tests; final outcomes below. Trigger only exact branch and workflow path. No APK/AAB or uploads.

Port only incremental paths relative to c98ec84: `app/src/main/java/ru/dikora/app/data/backup/{RestoreOperationJournal,RestoreStartupPolicy,RestoreTransactionCoordinator}.kt` and `app/src/test/java/ru/dikora/app/data/backup/RestoreStartupDiagnosticsTest.kt`. Do not port workflow or duplicate #430. Revert only this incremental set for rollback. No UI changes; public restore remains BLOCKED.

Out of scope: arbitrary external filesystem races, true process death/device/storage durability, general preparation API admission, full writers and sidecars, and any automatic repair of pending evidence. Fixtures emulate on-disk interruption states without claiming real crash reproduction or production restore.


## Exact CI results

- [RED job 154980358786](https://github.com/turrope13/DALVETER/actions/runs/50249260253/job/154980358786), exact `ef18e34033057e6d8abce36b47790b9c365897f8`: **21 PASS, 3 intentional FAIL, 0 SKIP**. Startup returned NO_PENDING_OPERATION instead of JOURNAL_UNREADABLE for terminal base + pending write; explicit abort after inspection did not throw the expected RestoreJournalReadException; experimental execution did not return Blocked with pending APPLYING evidence. These are the intended assertions, not simulator/build infrastructure failures.
- [GREEN job 154980443837](https://github.com/turrope13/DALVETER/actions/runs/50249285430/job/154980443837), exact `65f86e427354a4390191a8466420dae8bc79188b`: **24 PASS** (17 coordinator, 7 startup), 0 FAIL, 0 SKIP. Package absence guard passed. No new runs initiated.
- GitHub compare **c98ec84..65f86e42** confirms exactly four portable app/test paths above plus the temporary workflow only. Do not transplant the workflow; this docs-only evidence may be linked separately. Public restore stays BLOCKED.
