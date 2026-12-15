# DALVETER — branch checkpoint

SECURITY-MANIFEST-001 / BACKUP-EXPORT-001 / ANALYSIS-REVIEW-001 — 2026-12-15

- Branch: development/place-integrity-20261215
- Starting checkpoint: 71f0f4bb086230a96ddc6534d3d1a6796e27cfd8
- Source candidate: 66adc18d7842f22d4098b842b9a4c67c5b8135aa
- Report: [SECURITY_BACKUP_001](reports/2026-12-15_SECURITY_BACKUP_001.md)
- Previous: [CONNECT_SAFETY_001](reports/2026-12-15_CONNECT_SAFETY_001.md)
- Draft PR: https://github.com/turrope13/DALVETER/pull/4 (not merged)
- Host CI https://github.com/turrope13/DALVETER/actions/runs/49609689709 : in_progress/not yet concluded; 7/8 jobs, 29/38 named host groups PASS in available logs; verified-backup-export PASS.
- Preflight SUCCESS 81 tests, manifest findings 0.
- Detekt FAIL 14050/14037; ThrowingExceptionFromFinally 0.
- MobSFscan FAIL android_task_hijacking2; source SDK fallback and legacy OS residual risk documented.
- Android/device NOT_RUN. No APK/AAB, no production restore. Next: remaining lint/security, recovery and integration.
- Read branch head for final documentation commit SHA.
