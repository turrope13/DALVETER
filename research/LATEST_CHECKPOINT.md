# DALVETER — branch checkpoint

DIARY-HOST-INTEGRATION-002 / SAFETY-CANCEL-005 — 2026-12-15
- Branch: development/safety-checklists-20261215
- Parent: a8ff1885c747c0f097f1e9e0ddc594307ffa2e17
- Reports: [DIARY_HOST_INTEGRATION_002](reports/2026-12-15_DIARY_HOST_INTEGRATION_002.md), [SAFETY_CANCEL_005](reports/2026-12-15_SAFETY_CANCEL_005.md)
- Previous source ef677b8a: host 8/8 jobs SUCCESS, preflight and Semgrep SUCCESS; Detekt FAIL 14073/14037, MobSFscan FAIL.
- New tests pending; Android storage/Room/UI NOT_RUN. No packaging or auto merge.

## Final previous CI evidence
Source ef677b8a43b627b70e1e02f53bc1f5b61647b2e9: host 49632550004 SUCCESS (8/8 jobs and 44/44 named groups confirmed from individual logs); preflight 49632550481 SUCCESS; Semgrep 49632550068 SUCCESS, 0 findings under configured rules (82 Python files, 420 Kotlin files); Detekt 49632550125 FAIL 14073/14037, 11 increased rule counts; MobSFscan 49632550158 FAIL android_task_hijacking2, one ERROR rule and nine informational rules. These results do not prove Android storage, device behavior or current source acceptance.

## Current CI evidence
Source b15bfdb24bd098f10ddf782892336244f8b73c53.
- DALVETER Kotlin static analysis: in_progress/pending — https://github.com/turrope13/DALVETER/actions/runs/49633156585
- DALVETER mobile source security scan: in_progress/pending — https://github.com/turrope13/DALVETER/actions/runs/49633156734
- DALVETER Semgrep local analysis: in_progress/pending — https://github.com/turrope13/DALVETER/actions/runs/49633156554
- DALVETER expanded host regression: in_progress/pending — https://github.com/turrope13/DALVETER/actions/runs/49633156812
Unfinished checks not counted as passed. Android/Robolectric NOT_RUN. No packaging or auto merge.
