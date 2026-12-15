# DALVETER CONNECT 020 — integration candidate (096–100)

Status: development roadmap processed; NOT RELEASE READY. The 019 package is the incremental base; UNIFIED_013 is the cumulative base. The current parallel main application is not modified or validated.

## Final corrections
- Separate LIVE and DEMO sample histories, watermarks and latest positions. Default selection prefers the last real observation even after disconnection. Diagnostic callers can explicitly request DEMO. No change to one active source per dog or 50 unique dog limit. Up to 1000 samples per feed/dog by default, rather than a shared 1000; this avoids diagnostic traffic evicting real data.
- Zone observation gaps compare full durations rather than rounded seconds. A gap exceeding the configured limit resets the transition baseline.
- Garmin ANT/Connect IQ remains diagnostic: no verified collar fix time, no live recording/zone claims.

## Integrate without overwriting parallel work
1. Verify the SHA-256 file and unpack candidate outside the target working tree. Commit or back up target changes. Do not copy entire source tree over the newer project.
2. For the exact UNIFIED_013 base run `git apply --check --whitespace=error DALVETER_CONNECT_020.patch` then `git apply --whitespace=error DALVETER_CONNECT_020.patch`. For exact CONNECT_019 use `CONNECT_020_INCREMENTAL.patch` instead. Do not apply both. Paths in the patches are relative to project root. For a newer base, resolve conflicts via reviewed three-way/manual merge, especially AndroidManifest.xml, PlacesScreen and map providers. Do not use blanket ours/theirs.
3. Run `bash scripts/local/check-connect.sh` with JDK 17 and Kotlin CLI. Then run `bash gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` with Android SDK 35. Check manifest merging, minSdk 26 and runtime permissions. Use a fresh test profile and test without network.
4. Garmin optional project: build Monkey C with official SDK and developer signing key. Build separate Android adapter with official Mobile SDK. No proprietary SDK is bundled. Follow integrations/garmin/README.md and docs/connect/CONNECT_011.md.

## Mandatory release gates (not passed merely by JVM results)
| Gate | Evidence to collect | Current status |
| --- | --- | --- |
| Build and lint | Successful Android debug/release build; reviewed lint and unit results | Not run |
| Device lifecycle | API 26/31/33/35: permissions, lock screen, stop, process death, background timeout, revocation | Not run |
| Real Traccar | Valid authorized server, 1 and multiple trackers, TLS errors, 401/429, disconnect/recovery, timestamps | Not run |
| Location and search | Recorded field track, stale/future GPS, poor compass, offline map, map merge | Not run |
| Recording | GPX reopen/export, disk full, process kill, profile delete, backup/restore | JVM only |
| Privacy | Android Keystore migration and wrong-password tests; backup/log inspection; no secrets in screenshots | JVM/inspection only |
| Garmin | Watch compiler and SDK build; real model/firmware and collar combinations; validate timestamps, loss flags and source identity | Not run; diagnostic only |
| Performance | Device memory/CPU/battery and real-time 2h group session, notification latency | Synthetic JVM only |
| Release | Signing, distribution checks, privacy text, confirmation of no misleading compatibility claims | Not run |

Do not use the product as the only means of locating a dog. Keep the physical navigator available. No guaranteed live Garmin tracking until the transport, timestamp and source identity are verified. No paid services added by this package; hardware and network costs are outside the development budget. GPX files in private app storage are not independently encrypted; encrypted backup is supported. Never publish real coordinates, account tokens or device identifiers in reports. This checklist supersedes older release-status notes in CONNECT_001–019, which are historical snapshots.
