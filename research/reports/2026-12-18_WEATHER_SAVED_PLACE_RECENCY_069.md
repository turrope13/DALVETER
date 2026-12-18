# Weather place recency after clock correction

Draft [#428](https://github.com/turrope13/DALVETER/pull/428) starts at master handoff `9562152fb8e04969a3d105093d4c57107529724e`. Product source `087e42880b2199859b29f9f94eaea37b08f31012`.

## User-visible defect and scope

Opening Weather from a cold screen chooses the saved location by recency. Explicit “Выбрать” already advanced against all saved places. Choosing a MAP chip, saving a name, or recording a rounded GPS location advanced against only that row. After a wall-clock rollback, a different saved location could remain first even after the user chose the intended location. All four paths now share the snapshot-wide recency calculation inside the same storage transaction. Existing identity, cache invalidation rules, links, rounding, schema, permissions and provider rules stay unchanged. This does not rewrite a prior timestamp or change the system clock. No real provider or GPS called.

## Evidence checkpoints

- Test-only baseline exact `ea10c5ffeca2fc63c6ca72e9c46ceba2dd56c165`: [50246449063](https://github.com/turrope13/DALVETER/actions/runs/50246449063).
- Product light CI exact `087e42880b2199859b29f9f94eaea37b08f31012`: [50246479401](https://github.com/turrope13/DALVETER/actions/runs/50246479401).
- Three expected focused cases: original explicit selection, actual Compose Weather MAP chip and reentry, repository named/GPS controls. The workflow checks the source-only task graph and APK/AAB absence. RED: **1 passed, 2 failed**. The named/GPS test stops at line 107 on the named assertion (`Новый город` expected, `Прежний город` actual), so RED alone does not exercise the GPS half. The real MAP-chip test successfully selected the chip in-session and then timed out at line 93 waiting for it to be selected after cold recreation (10 seconds). The retained explicit-selection case passed. GREEN: **3/3 passed**, zero failures/errors/skips; both named and rounded-GPS controls passed, and APK/AAB absence was verified. No physical-device, real Android process, GPS or provider claim.

## Donor review and rollback

Grok repository blob `864030b3f0ef166a8de0aa52527911d22f7c5983` and pre-cleanup archive blob `e35b8676a5787fa43ec29e718a9c95519bacfb1f` still use per-row recency; neither solves this issue. Grok has a separate forecast expiry admission policy (`d292551e59d2b657466016b115dd4dbd9dfc49c5`), not imported because blanket rejection would need review against existing stale fallback behavior. In the all-development archive's capped compare listing, only Safety/Weather art removals were identifiable in this scope; the cap prevents a full negative claim. No external code imported. Rollback: revert product commit and retain the failing regression for triage, or close the isolated draft.

## Boundary review (read-only)

- SharedPreferences storage accepts a positive `lastUsedAt` including `Long.MAX_VALUE` in the loaded JSON (`WeatherStorage.kt:56–62,182–192`). This is a possible loaded/restored input, not evidence that public restore is enabled or emitted it. Duplicate IDs, invalid coordinates, nonpositive timestamps and malformed snapshots still fail admission; order alone is not required.
- On a valid but unsorted snapshot, the change takes a true maximum (`WeatherRepository.kt:154–156`), then sorts descending as before. It does not trust the first item or mutate unrelated rows. A duplicate timestamp is allowed by the validator; selecting/saving ordinarily wins with max+1, independent of ties/order.
- With an unrelated `Long.MAX_VALUE` row, explicit selection already failed; the three changed save paths now fail similarly across the set. The guard throws before increment/serialization (`WeatherRepository.kt:158–160`); storage catches it before preferences commit (`WeatherStorage.kt:29–41`). No overflow, truncation, reset or deletion. `MAX_VALUE-1` can advance once to MAX and then block subsequent recency writes. This widens the write denial for a saturated snapshot; reads and writes not requesting new recency are not blocked by this guard. Do not silently remap/drop recovered timestamps. This edge was reviewed in source only; no restore test or recovery migration was added.
