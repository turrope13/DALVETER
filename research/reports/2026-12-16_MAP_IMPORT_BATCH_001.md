# MAP-IMPORT-BATCH-001

Base 8a1d1c4d6306d34e4870873a87c30660a013bdc3 (PR #27). Independent map track, coordination #26. Reject insufficient prefix budget before source I/O, check cancellation after prefix and body reads and target writes. Three host regressions. Existing caller owns staging cleanup; no claim of interruptible blocking I/O or full Mapsforge header validation. No new dependencies. Host/Detekt pending. No main merge.
