# Weather place recency after clock correction

Draft [#428](https://github.com/turrope13/DALVETER/pull/428) starts at master handoff `9562152fb8e04969a3d105093d4c57107529724e`. Product source `087e42880b2199859b29f9f94eaea37b08f31012`.

## User-visible defect and scope

Opening Weather from a cold screen chooses the saved location by recency. Explicit “Выбрать” already advanced against all saved places. Choosing a MAP chip, saving a name, or recording a rounded GPS location advanced against only that row. After a wall-clock rollback, a different saved location could remain first even after the user chose the intended location. All four paths now share the snapshot-wide recency calculation inside the same storage transaction. Existing identity, cache invalidation rules, links, rounding, schema, permissions and provider rules stay unchanged. This does not rewrite a prior timestamp or change the system clock. No real provider or GPS called.

## Evidence checkpoints

- Test-only baseline exact `ea10c5ffeca2fc63c6ca72e9c46ceba2dd56c165`: [50246449063](https://github.com/turrope13/DALVETER/actions/runs/50246449063).
- Product light CI exact `087e42880b2199859b29f9f94eaea37b08f31012`: [50246479401](https://github.com/turrope13/DALVETER/actions/runs/50246479401).
- Three expected focused cases: original explicit selection, actual Compose Weather MAP chip and reentry, repository named/GPS controls. The workflow checks the source-only task graph and APK/AAB absence. Results were pending when this checkpoint was recorded. No physical-device claim.

## Donor review and rollback

Grok repository blob `864030b3f0ef166a8de0aa52527911d22f7c5983` and pre-cleanup archive blob `e35b8676a5787fa43ec29e718a9c95519bacfb1f` still use per-row recency; neither solves this issue. Grok has a separate forecast expiry admission policy (`d292551e59d2b657466016b115dd4dbd9dfc49c5`), not imported because blanket rejection would need review against existing stale fallback behavior. In the all-development archive's capped compare listing, only Safety/Weather art removals were identifiable in this scope; the cap prevents a full negative claim. No external code imported. Rollback: revert product commit and retain the failing regression for triage, or close the isolated draft.
