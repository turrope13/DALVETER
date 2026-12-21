# ТЗ‑07 — repaired legacy outing pause/resume

Source f5b9c7371badbcb188f7c36d930ae8f189ff3b52, tree 3ec0bdd729ad8e5ff0e734011dcfe401935a979a. Parent `2527edbe` actually failed on the exact native Room fixture with legacy status ACTIVE and a NULL slot. Fix changes exactly two source paths, narrow conditional DAO transition and repository branch. It normalizes only the addressed legacy row if no competing open outing or OPEN slot exists and current status/revision still match. No preferences reconciliation occurs before the guarded update returns one affected row. Existing ordinary OPEN path and six triggers remain unchanged. No general cross-store atomicity claim.

Fresh local JDK17/Gradle8.9/SDK35/Robolectric 4.14.1 validated inputs, `:app:testDebugUnitTest` with five exact selectors, --offline --rerun --max-workers=1, no APK packaging. Actual duration 5m17s, Gradle exit 0, **5 PASS / 0 FAIL / 0 SKIP / 0 ERROR**. Two fresh JUnit XML reports:

- `ru.dikora.app.data.journal.JournalLegacyOpenSlotRuntimeTest` XML SHA-256 `1a00e3f8402e322ac45c3007becceac4bea5aabcbf7a4a1343ce5637c168d5df`
- `ru.dikora.app.data.journal.JournalRepositoryTest` XML SHA-256 `7ce0c2288b9e6f606a0bce4390e8ffe1aa115388af9305cfb9d25cbd2f3e8d8a`

The original test unchanged: normal OPEN control first, real legacy Room file then Pause, close/reopen, Resume, preserves journal note and event, prevents second outing. Extra real Room selectors: ordinary pause/resume, early completion preserving pending place link, monotonic version under clock rollback, concurrent starts preserve exactly one outing and its link. Exact differential test `d48f6145` for two pre-guard legacy rows and pending synthetic preference edge remains NOT RUN and is not included.

Isolated integration checkpoint `f8dc7d312d63ab0385e71ed73fb45a1ba7d06940`, tree `f37e50246a693f4cdad4e04033ddd9f065136767`, branch `petro/candidate-20261221-map-weather-journal-untested`; overlays those two journal blobs and original legacy witness on 753eafe whose parent journal files are byte-identical to RED baseline. Weather and map source untouched. Exact combined test, full regression, APK and physical Android remain NOT RUN. Main and release untouched. Local host OS egress isolation not separately attested.
