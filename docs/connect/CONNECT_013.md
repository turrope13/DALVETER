# CONNECT 013 — восстановление связи (061–065)

Base: DALVETER_UNIFIED_013 + CONNECT 012. Changes remain separate from Codex. No paid dependency, credentials, APK, or PRG.

## Implementation

- One `ConnectRetry` policy classifies failures in foreground/manual/automatic and background/group Traccar polling. One owner per session; HTTP health is distinct from GPS freshness. A successful response with no valid GPS fix does not make an old marker fresh.
- Successful request: 10 s polling. Transient network errors / HTTP 408, 425, 500, 502, 503, 504 / 429: exponential 20, 40, 60 s base with 0–5 s jitter. Recognized Retry-After (seconds or RFC1123 date) on 429/503 extends the delay up to 300 s. Longer requested waits stop automatic polling instead of retrying early. Invalid headers fall back to local policy.
- 401/403, TLS failures, incompatible HTTP statuses (including redirects), malformed response and oversize response: terminal for this session. Foreground clears token and consent; service halts. Explicit reconfiguration / new session required. No restart after process death or reboot.
- Manual buttons and foreground automatic/background start share the same in-panel cooldown using elapsedRealtime; successive manual requests use the same policy until reset. Explicit edits or session restart reset the in-memory cooldown. This is not a persistent server-side throttle and cannot stop a user from starting another session.
- Safe diagnostic labels distinguish network, server, auth, TLS, HTTP and format failures; no remote exception messages, server URL, tokens, IDs, GPS or arbitrary response headers in this status. Existing `ConnectMonitor` continues to manage per-dog GPS freshness and zone transitions; existing compatibility delay API is retained but the Android pollers use the new policy.

## Validation and release blockers

Run `bash scripts/local/check-connect.sh`. Includes synthetic classification, retry-after parsing, bounded jitter, terminal state, secret-free labels and GPS recovery tests. Android UI/foreground-service compilation, real HTTPS server responses, radio/USB/Bluetooth transport and Garmin are not tested here. Retry-After dates depend on phone wall clock. Actual power/data savings must be measured. Android 15 lease and user-consent restrictions remain unchanged. No durable connection credentials or automatic reconnect after process death are introduced.

Before merging into a newer Codex tree, review conflicts, build and run Android instrumentation: use a controlled HTTPS test server returning 401/403, 429 (short/long Retry-After), 503, invalid JSON, empty list, then valid fix. Verify request timing, cancellation, notification text, no duplicate GPS alerts, and no credentials in logs or intents. Check stop while waiting and while request in progress. Test TLS trust failure without disabling certificate validation.
