# DALVETER ARMORY — first iteration, 2026-12-14

Scope: Russia; personal document date register, privacy and official information. No changes to weapon performance, ammunition selection or construction, or operational shooting calculations. Educational general physics and safety/legal reference are potential later content; do not imply legal authorization.

## Research and architecture decisions
- https://39.rosguard.gov.ru/page/index/gis-fpko — official description, recommends checking official records and dates.
- https://21.rosguard.gov.ru/page/index/gis-fpko — official description of permit/license information in GIS and Gosuslugi.
- https://fpko.rosguard.gov.ru/ — official portal address described by Rosgvardia.
- https://www.gosuslugi.ru/ and https://pravo.gov.ru/ — official entry points.
- https://developer.android.com/privacy-and-security/cryptography — Android cryptographic guidance.
- https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec.Builder — randomized encryption, GCM.
- Existing DALVETER Connect protection and RestoreWriteBarrier patterns reviewed. No external runtime dependency added; SQLCipher/Tink not integrated. No third-party code copied in this cycle. No access to official account or API; official links for manual review only.

## Implementation
ArmoryDocuments: stable UUID, fixed type codes, optional manually supplied expiration and review dates, 1900–2100 bound, 64 records max. No names, serial numbers, weapon/ammunition technical details, locations, photographs, scans or free text. Strict versioned binary format; AES-256-GCM using platform JCA, generated 12-byte IV and domain-specific AAD, bounded ciphertext, strict decoding. Ciphertext revision detects stale cooperative writers, no claim of rollback protection. On-device key from dedicated Android Keystore alias; never regenerate key when existing ciphertext cannot be opened. No plaintext fallback. App-private noBackupFilesDir, no automatic export. Process and file locks, same-directory temp file + fd.sync + atomic replace, confirmation read. Atomic move required, no fallback; directory fsync and power loss not verified. Failure to confirm write requires reloading before further mutation. No background service and no notifications. Separate biometric authentication and device-specific hardware backing not established. Plain data in memory while screen open; screen capture not blocked by this iteration. Uninstall/key loss may make data unavailable; no portable recovery yet.
Compose ARMORY panel integrated in HuntingFieldPanel: explicit open, add/edit/delete with confirmation, pagination 8, sort by dates, user-defined expiry, personal review, 30-day visual threshold not a statutory deadline. Device date only, refreshed on load/save, no automatic legal decision or automatic push. Delete removes local record only, not official record and not secure erasure. Writes participate in current LocalRestoreWriteBarrier via Android adapter. No official authentication, data transfer or account integration.
## Tests
Exact source and test SHA256 verified after transfer to host. Kotlin/JVM -jvm-target 17, JDK 21. 11 scenarios passed: strict dates, 30-day boundary, review label, 64 records, duplicate/size/date bounds, random IV and wrong key, each ciphertext byte modified and every truncation, reopen/edit/delete, stale revision, damaged file preservation, lost key no regeneration. Host uses software JCA AES key; Android Keystore, storage and Compose runtime not compiled/tested. Full check-all not run.
## Next priorities
Independent Android compile and Keystore failure/lifecycle tests, separate optional screen authentication, private export/recovery design, document/source review history and notifications with explicit opt-in, current official safety/reference articles. No technical optimization of weapon use. Preserve existing source and data. Budget zero; no GitHub write, no APK/AAB.
