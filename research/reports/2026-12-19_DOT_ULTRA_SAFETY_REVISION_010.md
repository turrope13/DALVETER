# DOT ULTRA 010 — keep Safety plan revision on unchanged confirmation

Base `ab538655f41d3af262e5c1ab6b665a9b7c5aa209`, draft #437. Confirming a plan with the same normalized fields, or explicitly setting its current status, used to change its version and reject another open editor. It now preserves the version; a real edit (including a changed return deadline) advances it, and stale writes are still rejected. The storage update, commit and readback remain in place. Reminder scheduling and delivery behavior are unchanged.

- RED: host Cycle032 rejects unchanged-version assertion on the original repository.
- GREEN: 71 Cycle032 host scenarios and 10 reminder reconciliation host scenarios. Four new host assertions cover no-op save/status, actual modification, and stale rejection.
- Added a file-backed SharedPreferences Robolectric regression through reopening repositories; not yet run here. Actual phone notifications, alarms and process death are NOT_RUN. No APK/AAB or workflow changes.
