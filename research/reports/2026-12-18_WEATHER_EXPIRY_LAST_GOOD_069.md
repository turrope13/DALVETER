# Weather expiry: preserve readable last-known data

Draft [#431](https://github.com/turrope13/DALVETER/pull/431), pinned base `e5873452e5af1d4a1c92e8f1c8bbde4d8eac320d`, exact product `0bb183ce71cc16173e3fa4b0e4760e67b633df07`.

## Donor decision: adapted rather than copied

Grok WeatherCachePolicy blob `d292551e59d2b657466016b115dd4dbd9dfc49c5` puts expiry plausibility into every cache read. That would remove structurally usable historical data with contradictory expiry even though the app already reports it as stale and #301 deliberately avoids giving stale data a validity claim. Do not copy that read gate.

A distinct write-side gap remained: a newer response with `validUntil <= fetchedAt` could replace an already expired readable snapshot because both were classified stale. The patch rejects the non-identical replacement only when a readable prior forecast exists, including expired history. The explicit error allows existing repository fallback to retain the prior snapshot, timestamp, attribution and values. First/no-readable-history data remains available as stale, legacy visibility unchanged; identical retry remains idempotent and null expiry means unknown, never fresh. Normal newer responses with plausible expiry are unchanged. No state migration, provider activation, network/privacy changes or third-party source imported.

## Verification checkpoints

- Exact baseline unchanged product `cb5571c137f527c5c3d66828b094740f57ae11ce`: [50248657834](https://github.com/turrope13/DALVETER/actions/runs/50248657834).
- Exact fixed product `0bb183ce71cc16173e3fa4b0e4760e67b633df07`: [50248672668](https://github.com/turrope13/DALVETER/actions/runs/50248672668).
- **RED 5 PASS / 1 FAIL**, job `154978391701`: `impossibleNewExpiryDoesNotOverwriteReadableExpiredCache` line 26 expected prior sample (received 1000, expiry 2000, 7°C), but the impossible new expiry displaced it. The first reversed-expiry case exposed the defect; the equal-expiry case is also covered on the fixed source.
- **GREEN 6/6 PASS**, job `154978439308`: all three repository expiry cases and all three existing #301 UI stale-presentation cases. Guarded source-only task graph and APK/AAB absence PASS. No real weather/provider or device tested.

Rollback: revert only the policy commit; do not remove or rewrite persisted historical data.
