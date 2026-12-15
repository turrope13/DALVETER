# CONNECT 014 — cycles 066–070

- 066: explicit per-dog Traccar profile configuration (HTTPS origin, positive device ID, poll cadence).
- 067: 10/15/20 s cadence after each completed request, shared by foreground and background polling. Failures still use capped backoff plus jitter, respect Retry-After, stop on auth/TLS/format failures. Fix freshness remains 30 s; slower polling may delay alerts or yield stale positions. No measured battery savings.
- 068: versioned bounded local binary configuration, atomic replacement, corruption rejection and explicit clearing. Profile deletion removes its configuration. Profile edit and GPX import retain it. Stored in the app-private no-backup directory; portable backups intentionally omit it. No token, consent, coordinates, recording flags or auto-start state is stored.
- 069: group polling remains one request; load only saved IDs for the explicitly selected canonical HTTPS origin; duplicate IDs are excluded entirely; initial group cadence is the fastest loaded preset, and the user may override it. No independent per-device network schedules. No automatic connection on load. Changing endpoint clears token (and group IDs).
- 070: single/group UI controls for cadence, explicit per-dog save/load/clear, group configuration load. Network credential must be entered again and consent confirmed after load. UI disk operations use Dispatchers.IO. Corrupt configuration produces an error; clear it in the individual panel. Settings are unencrypted but app-private; do not put secrets in hostnames.

## Verification

Run `bash scripts/local/check-connect.sh` from project root (JDK 17, Kotlin CLI). 138 checks passed, 12 new. Tests include persistence, canonical server matching, duplicate exclusion, invalid origin/ID rejection, strict schema, corruption, profile edit/import and delete, backup exclusion, cadence and retry behavior, unchanged freshness.

Android SDK and Connect IQ compiler unavailable; Compose controls, service behavior, actual Traccar and Garmin equipment remain untested. Test on Android: create two profiles, save differing origins and cadence; close/reopen, load, verify token empty and consent false, reject corrupt config; load group for matching origin, verify unique IDs and fastest cadence; start and stop service in each cadence, measure intervals and notification latency, inspect app data/backup for secrets, test airplane mode and invalid token. Confirm no automatic connection and no network request until explicit consent and start. Do not mark Garmin direct sync ready.

Integration: apply cumulative patch against UNIFIED_013 or incremental against CONNECT_013, not both. Review conflicts with current Codex changes before merging. No APK, no PRG, no paid dependencies, no changes to GitHub.
