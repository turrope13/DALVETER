# DALVETER CONNECT 019 — load and resilience (091–095)

- 091: JVM stress test with 720 polls, 50 dogs and 36,000 distinct synthetic fixes over two virtual hours.
- 092: 50 isolated histories, 50,000 ingested fixes, 10,000 fixes through eight worker threads, shuffled duplicate packets and partial outages.
- 093: 50 independent GPX recordings, 1,000 committed samples, cancellation and new session after restart.
- 094: 10,000 retry failures and deterministic monotonic response-deadline tests, including a late EOF and clock wrap.
- 095: carry freshness-loss events from the background ticker into the recorder; a late response read (including EOF) is rejected after the 16-second body-reading budget. Blocking I/O itself is still subject to the socket read timeout; the check does not forcibly interrupt a blocked read.

Run `bash scripts/local/check-connect.sh` from the project root. See `verification/JVM_TESTS.txt` in the distribution for observed results. Synthetic virtual time does not establish real-time endurance, radio, server capacity, Android service scheduling, storage throughput or battery life. The background service integration is not compiled or tested on Android; Garmin Connect IQ remains an experimental prototype.
