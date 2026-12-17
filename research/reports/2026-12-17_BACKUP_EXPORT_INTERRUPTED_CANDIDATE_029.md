# DALVETER · candidate 029 · interrupted backup export

17.12.2026. Draft [#228](https://github.com/turrope13/DALVETER/pull/228), base #219 exact tested code `1e9572f7238fe25d0d3b2df875b6dafc0cb3c48e` and docs head `11bd77655272b58ca652bc9a6f168962f4093251`.

## Behavior and integrity

A positive destination-picker result after screen recreation with a missing prepared backup plan now distinguishes interruption from ordinary cancellation. It explains that the selected destination can still be empty and requires a fresh explicit export. No automatic write/retry/delete, public restore, storage identity, format or schema changes.

[Donor proof](2026-12-17_BACKUP_EXPORT_INTERRUPTED_DESTINATION_001.md) #224: exact code `e917b6cb791022f29138b7b1497965401c09b923` and report commit `f75323d4d5ede220430d4a1023e2f936326d44fd`, [2/2 targeted tests](https://github.com/turrope13/DALVETER/actions/runs/50004337291/job/154137981097). This integration copied donor blobs for BackupCenterSection.kt, BackupExportInterruptedUiTest.kt and the evidence report byte-for-byte, no donor workflow. The existing package-free workflow only adds this branch to its push allowlist; docs-only updates do not retrigger it.

## Candidate verification

**PASS** exact `a73c8f5528430a5aca68968cd8578aaefea0a6cb`: [combined JVM/Lint and host](https://github.com/turrope13/DALVETER/actions/runs/50011461249). 1,459 JVM passed, 1 skipped, 0 failures; Android Lint 0 errors/fatal, 134 warnings, 31 information; package guard and output absence PASS. [Evidence ZIP](https://github.com/turrope13/DALVETER/actions/runs/50011461249/artifacts/17095359048) SHA-256 `2dba5d2b46bf25986c69a36f6de37d21da5b756c43862280d8afcfbbd45e0bc7`. No device, real SAF provider, restore or release test.

- [Android job](https://github.com/turrope13/DALVETER/actions/runs/50011461249/job/154161877166), [targeted source/host job](https://github.com/turrope13/DALVETER/actions/runs/50011461249/job/154161876761) both PASS; host reported 16 groups PASS and 81 NOT_RUN. Counts from raw logs; ZIP digest from GitHub Actions metadata.
- NOT_RUN: real system picker/provider, physical phone, emulator, export destination behavior with a real provider, live data, native model, APK/AAB packaging, signing, publication. Restore stays disabled. Cost 0 ₽.
- Rollback if ever needed: revert the candidate commit on its own branch; it has not been merged. Preserve current data; no migration required.
