# Реестр параллельных разработок DALVETER (ЭТАП 003 §2, v2)

- База: `f8dc7d312d63ab0385e71ed73fb45a1ba7d06940` (f8dc). Окно: коммиты ≥ 2026-12-16. Сгенерировано: 2026-12-22T05:12:53Z.
- Всего ref-ов: 1110; **интегрировано в базу: 102**; **уникальных не в базе: 1001**.
- Проверялось содержимое (is-ancestor / rev-list / diff --stat), а не названия. PR и ветки НЕ закрываются и НЕ удаляются.
- Diffstat-кап: BRANCH≤80, PR≤20, ARCHIVE≤12, OTHER≤10.

## A. Ветки разработчиков (petro/development/validation/arena)
_уникальных: 293, в базу интегрировано: 27, в таблице: 80_

| Дата | Ref | +commits | Темы | Diffstat | Субъект |
|---|---|---|---|---|---|
| 2026-12-22 | `arena/ci-k2-tests` (954fea931411) | +1 | BUILD/QA | 2 files changed, 132 insertions(+) | ci: add K2 testDebugUnitTest+lintDebug workflow (arena/ci-*) |
| 2026-12-21 | `arena/candidate-20261221-super-lab` (ec4da4084d36) | +322 | DATA PROTECTION, SECURITY | 77 files changed, 7022 insertions(+) | Merge Petro recovery context and provenance on f8dc code candidate |
| 2026-12-21 | `petro/recovery-unverified-20261220` (332cce84e630) | +321 | BUILD/QA, JOURNAL/DATA | 77 files changed, 7022 insertions(+) | docs: record five Journal green checks and experimental integration [s |
| 2026-12-21 | `arena/3ea62175-dalveter` (037c4574fe88) | +8 | OTHER | 38 files changed, 2800 insertions(+) | Android Ultra Lab: new-app template with local (kotlinc) and cloud (Ac |
| 2026-12-21 | `petro/design-functional-icons-unverified-20261221` (65d6aefc6706) | +2 | BUILD/QA | 9 files changed, 804 insertions(+) | [skip ci] Draft 24dp Android vector equivalents for Home quick tools |
| 2026-12-21 | `petro/map-attached-layer-unverified-20261221` (fd1f29c812b1) | +2 | BUILD/QA, MAPS | 8 files changed, 463 insertions(+), 25 deletions(-) | [skip ci] map: report attached bundled Layers source separately |
| 2026-12-21 | `petro/weather-pilot-zone-unverified-20261221` (03ad37ad0b82) | +2 | BUILD/QA, WEATHER | 5 files changed, 291 insertions(+), 18 deletions(-) | fix(weather): show timezone-aware labels only in the existing MET city |
| 2026-12-21 | `petro/weather-warning-ui-unverified-20261221` (c76bfe967e5a) | +2 | BUILD/QA, WEATHER | 1 file changed, 159 insertions(+) | [skip ci] Preserve compact weather warning assertions from cloud draft |
| 2026-12-20 | `petro/integration-20261220` (d32a67b1e487) | +12 | BUILD/QA, MAPS | 8 files changed, 193 insertions(+) | Record GPS audit decision and map test restart point |
| 2026-12-20 | `petro/design-ultra-lab-20261220` (b33aad092264) | +11 | BUILD/QA, DESIGN/UI | 29 files changed, 2327 insertions(+), 68 deletions(-) | Clip design boards to phone screens after rendered review [skip ci] |
| 2026-12-20 | `petro/native-regression-drafts-20261220` (f87c230fa898) | +9 | BUILD/QA, MAPS/GPS, WEATHER | 7 files changed, 234 insertions(+), 4 deletions(-) | Preserve GPX marker identity and absolute weather cache date boundary  |
| 2026-12-20 | `petro/nav-caption-unverified-20261220` (4ac10202b315) | +9 | BUILD/QA, MAPS/GPS | 28 files changed, 2537 insertions(+), 68 deletions(-) | Archive exact unverified navigation caption diffs [skip ci] |
| 2026-12-20 | `petro/ai-encyclopedia-stale-receipt-20261220` (14ffef5a97d9) | +6 | BUILD/QA, KNOWLEDGE | 5 files changed, 165 insertions(+), 1 deletion(-) | Test stale encyclopedia answer after history context reset [skip ci] |
| 2026-12-20 | `petro/ai-model-history-privacy-20261220` (dddf2e327ac3) | +6 | BUILD/QA | 5 files changed, 200 insertions(+), 1 deletion(-) | Test synthetic prompt history isolation after reset and scope revocati |
| 2026-12-20 | `petro/ai-synthetic-storage-batch-20261220` (e4a04cf349e6) | +6 | BUILD/QA | 6 files changed, 264 insertions(+), 1 deletion(-) | Assemble the three synthetic Android AI storage checks [skip ci] |
| 2026-12-20 | `petro/journal-completed-edit-clock-20261220` (58dc3ff379a8) | +2 | BUILD/QA, JOURNAL/DATA | 2 files changed, 57 insertions(+) | Protect completed outing start edits without blocking legacy note edit |
| 2026-12-20 | `petro/journal-finish-inline-20261220` (c3e1a9f401f9) | +2 | BUILD/QA | 2 files changed, 80 insertions(+), 10 deletions(-) | Type the shared guarded dialog-dismiss callback explicitly [skip ci] |
| 2026-12-20 | `petro/map-api35-one-tap-probe-20261220` (4283ff6d7157) | +2 | BUILD/QA, MAPS, OUTDOOR | 2 files changed, 361 insertions(+) | Reject ambiguous Android map search field evidence [skip ci] |
| 2026-12-20 | `petro/qwen-optional-first-sample-20261220` (bcabd0d8ba62) | +2 | BUILD/QA, LOCAL AI | 4 files changed, 322 insertions(+) | Prototype opt-in first sampled token measurement without private text  |
| 2026-12-20 | `petro/weather-warning-compact-20261220` (b3cfedd18a0f) | +2 | BUILD/QA, DESIGN/UI | 1 file changed, 159 insertions(+) | Assert compact warning typography against real layout [skip ci] |
| 2026-12-20 | `petro/gear-strict-archive-membership-20261220` (5baf91b64086) | +1 | BUILD/QA, OUTDOOR/PLANNING | 3 files changed, 129 insertions(+), 15 deletions(-) | Reject malformed archive kit membership before touching gear stores [s |
| 2026-12-20 | `petro/gps-unverified-20261220` (0ad14745bc86) | +1 | BUILD/QA | 3 files changed, 1223 insertions(+) | Preserve blocked GPS v3 as inert UNVERIFIED patches [skip ci] |
| 2026-12-20 | `petro/home-compact-map-tap-20261220` (884c9cf2da42) | +1 | BUILD/QA, DESIGN/UI, MAPS | 1 file changed, 125 insertions(+) | Test first-fold Home Map action on a compact screen [skip ci] |
| 2026-12-20 | `petro/knowledge-unverified-20261220` (0c5b55e14d1f) | +1 | BUILD/QA, KNOWLEDGE | 2 files changed, 58 insertions(+), 5 deletions(-) | Preserve Knowledge empty-state candidate as UNVERIFIED [skip ci] |
| 2026-12-20 | `petro/map-pointer-probe-unverified-20261220` (4d2c075f07fb) | +1 | BUILD/QA, MAPS | 1 file changed, 165 insertions(+) | Archive audited map touch observer as unverified diagnostic diff [skip |
| 2026-12-20 | `petro/map-target-probe-unverified-20261220` (4285310500b5) | +1 | BUILD/QA, MAPS | 2 files changed, 262 insertions(+), 3 deletions(-) | Isolate map search button pointer and click diagnostics [skip ci] |
| 2026-12-20 | `petro/p0-smoke-unverified-20261220` (b182e76ce90e) | +1 | BUILD/QA, DATA PROTECTION | 2 files changed, 314 insertions(+) | Archive proven synthetic smoke candidate pending caller migration [ski |
| 2026-12-20 | `petro/p0-visual-assets-20261220` (78657208a0da) | +1 | BUILD/QA | 2 files changed, 9 insertions(+) | Preserve unused visual outside APK assets pending test [skip ci] |
| 2026-12-20 | `petro/qwen-receipt-unverified-20261220` (6dbceb278fe8) | +1 | BUILD/QA, LOCAL AI | 2 files changed, 252 insertions(+) | test(ai): stage unwired Qwen phase receipt (UNVERIFIED) [skip ci] |
| 2026-12-20 | `petro/weather-gps-foreground-20261220` (bc2d5d07644d) | +1 | BUILD/QA, WEATHER | 2 files changed, 141 insertions(+), 6 deletions(-) | Cancel pending Weather GPS when Activity stops [skip ci] |
| 2026-12-20 | `petro/weather-unverified-20261220` (872431fdee31) | +1 | BUILD/QA, WEATHER | 2 files changed, 149 insertions(+), 42 deletions(-) | Preserve Weather freshness candidate as UNVERIFIED [skip ci] |
| 2026-12-19 | `dot/arena-gateway-mock-20261219` (5f92ef18c093) | +1 | OTHER | 3 files changed, 105 insertions(+) | Add disconnected Arena gateway mock contract and funding review |
| 2026-12-18 | `dot/restore-pending-journal-430` (945d7c8f5eb1) | +11 | DATA PROTECTION, JOURNAL/DATA | 8 files changed, 277 insertions(+), 18 deletions(-) | Record exact pending restore journal RED and GREEN |
| 2026-12-18 | `dot/backup-reviewed-export-picker-065-20261218` (8ff2dd2b3478) | +10 | DATA PROTECTION | 5 files changed, 176 insertions(+), 17 deletions(-) | docs(backup): record reviewed export picker evidence and limits |
| 2026-12-18 | `validation/dot-planner-saver-restore-20261218` (676008a0a14f) | +9 | BUILD/QA, DESIGN/UI | 8 files changed, 269 insertions(+), 15 deletions(-) | Record independent Compose saver restoration checks |
| 2026-12-18 | `dot/planner-dirty-dismiss-053-20261218` (aec318722d67) | +8 | DESIGN/UI, OUTDOOR/PLANNING | 5 files changed, 243 insertions(+), 3 deletions(-) | docs(planner): distinguish compact PASS from blocked editor UI |
| 2026-12-18 | `dot/planner-editor-draft-scope-057-20261218` (a97889f42189) | +8 | OUTDOOR/PLANNING | 6 files changed, 152 insertions(+), 15 deletions(-) | docs(planner): record verified draft scope checks and rollback |
| 2026-12-18 | `validation/dot-product-synthetic-map-render-068-20261218` (662443e28baf) | +8 | BUILD/QA | 9 files changed, 954 insertions(+) | Record actual offline raster passes and independently measured crop fa |
| 2026-12-18 | `dot/gear-maintenance-idempotent-055-20261218` (446c290ba03e) | +7 | OUTDOOR/PLANNING | 5 files changed, 155 insertions(+), 5 deletions(-) | docs(gear): record exact maintenance retry proof and limits |
| 2026-12-18 | `dot/restore-startup-diagnostics-056-20261218` (e011398a670a) | +7 | DATA PROTECTION | 6 files changed, 149 insertions(+), 12 deletions(-) | docs(restore): record exact typed startup diagnosis and read-only evid |
| 2026-12-18 | `dot/journal-delete-confirmation-snapshot-20261218` (0ae7246ce21e) | +6 | JOURNAL/DATA | 5 files changed, 119 insertions(+), 5 deletions(-) | docs(journal): record stale delete preservation and exact checks |
| 2026-12-18 | `dot/local-ai-dismiss-receipt-060-20261218` (f377b5f564ad) | +6 | OTHER | 5 files changed, 185 insertions(+), 41 deletions(-) | docs(ai): record local dismissal durability and retry checks |
| 2026-12-18 | `validation/journal-restart-068-ephemeral-20261218` (7391d6572a06) | +6 | JOURNAL/DATA | 3 files changed, 365 insertions(+) | Record verified Android 35 offline journal persistence |
| 2026-12-18 | `development/dot-ai-confirmed-delete-master-20261218` (220eb99839d5) | +5 | OTHER | 5 files changed, 140 insertions(+), 5 deletions(-) | docs: record successful AI confirmed-delete regression retry |
| 2026-12-18 | `development/dot-knowledge-queue-return-20261218` (5254c5fff32e) | +5 | DATA PROTECTION | 8 files changed, 370 insertions(+), 31 deletions(-) | Record exact reading queue recovery and accessible state evidence |
| 2026-12-18 | `development/dot-planner-preparation-recovery-20261218` (7c6914682c8d) | +5 | OUTDOOR/PLANNING | 7 files changed, 321 insertions(+), 10 deletions(-) | Record exact source-only Planner preparation verification |
| 2026-12-18 | `dot/backup-export-cancel-ux-066-20261218` (fc3bbb500c6f) | +5 | DATA PROTECTION | 4 files changed, 96 insertions(+), 3 deletions(-) | docs(backup): record corrected cancel contract and full synthetic retr |
| 2026-12-18 | `dot/restore-operation-admission-master` (6f08fcd1d2e0) | +5 | DATA PROTECTION | 4 files changed, 168 insertions(+), 12 deletions(-) | Record exact restore admission RED and GREEN outcomes |
| 2026-12-18 | `dot/restore-public-entrypoint-barrier-068` (e83d883b7d0b) | +5 | DATA PROTECTION | 4 files changed, 122 insertions(+), 120 deletions(-) | Record exact RED and GREEN backup entrypoint jobs |
| 2026-12-18 | `validation/dot-catalogue-runtime-font-master-20261218` (f7d4d545dce7) | +5 | MAPS | 7 files changed, 890 insertions(+) | Separate source Welcome scrollability from runtime catalogue evidence |
| 2026-12-18 | `validation/dot-safety-instrumentation-api35-20261218` (e61a13cbafd4) | +5 | BUILD/QA | 6 files changed, 416 insertions(+), 8 deletions(-) | ci: wait for verified offline emulator and classify Safety instrumenta |
| 2026-12-18 | `development/dot-offline-search-workspace-20261218` (a6746da14435) | +4 | MAPS | 6 files changed, 159 insertions(+), 4 deletions(-) | Record exact offline search allocation evidence |
| 2026-12-18 | `development/dot-photo-single-snapshot-master-20261218` (0cd4277eeee4) | +4 | OTHER | 5 files changed, 177 insertions(+), 68 deletions(-) | docs: record 30 passing photo export JVM regressions |
| 2026-12-18 | `dot/journal-noop-revision-051-20261218` (bb5d82a1d3a2) | +4 | JOURNAL/DATA | 4 files changed, 111 insertions(+), 12 deletions(-) | docs(journal): record no-op autosave preservation proof |
| 2026-12-18 | `dot/route-json-bom-048-20261218` (c66f88496c3f) | +4 | MAPS/GPS | 4 files changed, 123 insertions(+), 1 deletion(-) | docs(routes): record UTF-8 signature import evidence |
| 2026-12-18 | `validation/dot-safety-editor-geometry-20261218` (71c9caa7ab16) | +4 | OTHER | 3 files changed, 735 insertions(+) | test(safety): classify blocked upper-layer geometry without relaxing g |
| 2026-12-18 | `validation/emulator-068-future-warning-guarded-20261218` (a5b36d20306c) | +4 | PLATFORM | 8 files changed, 1608 insertions(+) | docs: record Android permission success and Safety editor observabilit |
| 2026-12-18 | `arena/99db60a7-dalveter` (a7e3b1b75234) | +3 | OTHER | 5 files changed, 197 insertions(+), 2 deletions(-) | docs(arena): normalize checkpoint line breaks |
| 2026-12-18 | `development/dot-ai-process-receipt-master-20261218` (21c4766b92e2) | +3 | OTHER | 4 files changed, 162 insertions(+), 26 deletions(-) | docs: preserve verified AI cold receipt RED and GREEN results |
| 2026-12-18 | `development/dot-gear-compare-diagnose-20261218` (e33de491f775) | +3 | OUTDOOR/PLANNING | 8 files changed, 279 insertions(+), 2 deletions(-) | Record exact Gear comparison diagnosis and 200 percent proof |
| 2026-12-18 | `development/dot-gear-inventory-classifier-20261218` (c49081555369) | +3 | OUTDOOR/PLANNING | 5 files changed, 163 insertions(+), 12 deletions(-) | Record exact offline gear classifier work-budget evidence |
| 2026-12-18 | `development/dot-journal-duration-streaming-20261218` (3b896ac5ed8f) | +3 | JOURNAL/DATA | 6 files changed, 162 insertions(+), 16 deletions(-) | Record exact offline journal duration work-budget evidence |
| 2026-12-18 | `development/dot-plus-code-recovery-20261218` (ae36444e5b9a) | +3 | OTHER | 6 files changed, 270 insertions(+), 11 deletions(-) | Record exact offline Plus Code component and host verification |
| 2026-12-18 | `development/dot-reader-trail-offsets-20261218` (cb7458657188) | +3 | BUILD/QA, KNOWLEDGE | 5 files changed, 169 insertions(+), 1 deletion(-) | Record independent Encyclopedia reader scroll position evidence |
| 2026-12-18 | `development/dot-track-inventory-metadata-20261217` (c9ad0780304b) | +3 | MAPS/GPS | 4 files changed, 101 insertions(+), 3 deletions(-) | Record exact saved-track inventory metadata evidence |
| 2026-12-18 | `dot/route-json-download-icon-047-20261218` (1f348302b9c4) | +3 | BUILD/QA, MAPS/GPS | 3 files changed, 67 insertions(+), 1 deletion(-) | docs(routes): retain exact three-way Android Lint XML comparison |
| 2026-12-18 | `validation/dot-android26-compatibility-066-20261218` (b3078fc12734) | +3 | OTHER | 2 files changed, 201 insertions(+) | Record Android 8 emulator provisioning blocker |
| 2026-12-18 | `validation/dot-safety-instrumentation-compile-20261218` (f43beb8db034) | +3 | BUILD/QA | 5 files changed, 214 insertions(+), 8 deletions(-) | ci: compile SDK 35 Safety instrumentation without packaging |
| 2026-12-18 | `validation/emulator-068-safety-entry-20261218` (275d311a8291) | +3 | PLATFORM | 7 files changed, 1086 insertions(+) | docs: record Android 35 Safety entry and measured permission state |
| 2026-12-18 | `validation/emulator-068-warning-cancel-20261218` (4eb642e60928) | +3 | MAPS/GPS | 2 files changed, 475 insertions(+) | docs: record Android 35 future-warning navigation blocker |
| 2026-12-18 | `development/dot-catalog-drawer-return-master-20261218` (fe26cee39215) | +2 | MAPS | 5 files changed, 169 insertions(+), 12 deletions(-) | Record exact drawer catalogue accessibility evidence |
| 2026-12-18 | `development/dot-control-center-menu-wrap-20261218` (ad11ac4deb8b) | +2 | BUILD/QA | 5 files changed, 154 insertions(+), 7 deletions(-) | Record independent Control Center 200 percent menu evidence |
| 2026-12-18 | `development/dot-field-battery-confirmation-20261218` (1bd15287a570) | +2 | OUTDOOR, PLATFORM | 4 files changed, 153 insertions(+), 7 deletions(-) | Record exact field battery accessibility and policy checks |
| 2026-12-18 | `development/dot-field-calculator-return-20261218` (4fe36e1f3cad) | +2 | OUTDOOR | 4 files changed, 130 insertions(+) | Record exact field calculator return and draft verification |
| 2026-12-18 | `development/dot-knowledge-browse-recovery-20261218` (7b3d4cd66806) | +2 | KNOWLEDGE | 5 files changed, 178 insertions(+), 3 deletions(-) | Record exact encyclopedia browse component checks |
| 2026-12-18 | `validation/dot-066-compose-worker-ab-20261218` (5d8f5113eded) | +2 | OTHER | 2 files changed, 78 insertions(+) | Record candidate 066 shared versus isolated worker evidence |
| 2026-12-18 | `validation/dot-map-retry-boundary-20261218` (83ee4793c717) | +2 | BUILD/QA | 3 files changed, 64 insertions(+), 1 deletion(-) | Record independent retry oracle diagnosis and exact source evidence |
| 2026-12-18 | `validation/dot-product-map-attribution-restart-068-20261218` (b417929cd70d) | +2 | OTHER | 6 files changed, 769 insertions(+) | Record separate synthetic attribution and cold restart run blocker |
| 2026-12-18 | `validation/dot-wave3-launch-test-cold-20261218` (ccaba4357304) | +2 | BUILD/QA | 2 files changed, 78 insertions(+) | Record exact cold launch pass without replacing full suite failure |
| 2026-12-18 | `validation/emulator-master-safety-editor-20261218` (6b3861effdbf) | +2 | OTHER | 2 files changed, 457 insertions(+) | docs: record guarded Safety editor focus result |

## B. PR- heads (drive-bundle/pull)
_уникальных: 428, в базу интегрировано: 0, в таблице: 20_

| Дата | Ref | +commits | Темы | Diffstat | Субъект |
|---|---|---|---|---|---|
| 2026-12-19 | `drive-bundle/pull/433/merge` (816a46dccc0a) | +12 | OTHER | 2 files changed, 125 insertions(+) | Merge 945d7c8f5eb1c20e89a128f0a2236941a3c4a57b into b4a1bfcac90081cbec |
| 2026-12-19 | `drive-bundle/pull/424/merge` (6b921682b2b7) | +6 | OTHER | 1 file changed, 61 insertions(+) | Merge 220eb99839d5227419691f03e6accd5240762fb4 into b4a1bfcac90081cbec |
| 2026-12-19 | `drive-bundle/pull/425/merge` (1ef25fcb08ff) | +6 | OTHER | 1 file changed, 64 insertions(+) | Merge e83d883b7d0bcbd5c331e8d0ed905f6403f9e749 into b4a1bfcac90081cbec |
| 2026-12-19 | `drive-bundle/pull/428/merge` (360583320893) | +6 | OTHER | 1 file changed, 63 insertions(+) | Merge f58059113d6dcc041e323ef9ee7013c0985fb4aa into b4a1bfcac90081cbec |
| 2026-12-19 | `drive-bundle/pull/431/merge` (1452e146fb8f) | +6 | OTHER | 1 file changed, 65 insertions(+) | Merge 49d7bffb57182bbf14c1a8cfd426e27e10c18b6b into b4a1bfcac90081cbec |
| 2026-12-19 | `drive-bundle/pull/429/merge` (dc503c90343c) | +5 | OTHER | 1 file changed, 61 insertions(+) | Merge 0cd4277eeee413017887dfc14e4a15c2cc3eae32 into b4a1bfcac90081cbec |
| 2026-12-19 | `drive-bundle/pull/432/merge` (d08d9fb0c4c5) | +4 | OTHER | 1 file changed, 81 insertions(+) | Merge 21c4766b92e26f7d401a9b82a13f2db6cfee9a9a into b4a1bfcac90081cbec |
| 2026-12-19 | `drive-bundle/pull/423/merge` (656cc0b383e8) | +3 | OTHER | 1 file changed, 49 insertions(+) | Merge fe26cee39215e692391da4d39f258f76022aa7e7 into b4a1bfcac90081cbec |
| 2026-12-19 | `drive-bundle/pull/437/merge` (f4e9533b4db5) | +1 | OTHER |  | Merge 9e49c54cab6221153333bf6e62e6b834afd32909 into b4a1bfcac90081cbec |
| 2026-12-18 | `drive-bundle/pull/407/merge` (c6518cd92783) | +15 | OTHER | 3 files changed, 396 insertions(+) | Merge 4ccb2a42c17b4b8b74be85567b162aea5be40dc9 into 2f8e4a906f6923b786 |
| 2026-12-18 | `drive-bundle/pull/400/merge` (9ebe347357be) | +11 | OTHER | 5 files changed, 176 insertions(+), 17 deletions(-) | Merge 8ff2dd2b3478eb4bf4d955cd0d84150a88528537 into 851b7f36fc6ade24fa |
| 2026-12-18 | `drive-bundle/pull/371/merge` (17b81df202a1) | +9 | OTHER | 5 files changed, 243 insertions(+), 3 deletions(-) | Merge aec318722d6745d81058c737a547001131ddd0c2 into 1444a147a7a94b9523 |
| 2026-12-18 | `drive-bundle/pull/385/merge` (c31c7532c03e) | +9 | OTHER | 6 files changed, 152 insertions(+), 15 deletions(-) | Merge a97889f421899ea5e949be42f13508344e87190c into e7f3cd67038ec1ec74 |
| 2026-12-18 | `drive-bundle/pull/408/merge` (89d5a833e38c) | +9 | OTHER | 3 files changed, 518 insertions(+) | Merge a361db860047e712a334667571bd83d8bd6b225f into 2f8e4a906f6923b786 |
| 2026-12-18 | `drive-bundle/pull/421/merge` (08adc41989cd) | +9 | OTHER | 8 files changed, 355 insertions(+) | Merge fe98e33914681f82d7e03cfbad0091f802b26ff6 into 8ebff2bdd9d4c63fc9 |
| 2026-12-18 | `drive-bundle/pull/377/merge` (fa5e603f1f00) | +8 | OTHER | 5 files changed, 155 insertions(+), 5 deletions(-) | Merge 446c290ba03e19b32c7d28a4d6fbf59d027a3aab into 7ad35532c563e910ec |
| 2026-12-18 | `drive-bundle/pull/380/merge` (fbb2b5f1a7dc) | +8 | OTHER | 6 files changed, 149 insertions(+), 12 deletions(-) | Merge e011398a670a1436673951fce5436154a5202b39 into 27d1edfe105369f40b |
| 2026-12-18 | `drive-bundle/pull/369/merge` (555f92efcc8f) | +7 | OTHER | 5 files changed, 119 insertions(+), 5 deletions(-) | Merge 0ae7246ce21e61c97ddd563c425ec924be818c1b into 1444a147a7a94b9523 |
| 2026-12-18 | `drive-bundle/pull/386/merge` (a693c48c8bce) | +7 | OTHER | 5 files changed, 147 insertions(+), 3 deletions(-) | Merge 6dffec70f4754fe814eae5f62b00c68e907a0bbf into e7f3cd67038ec1ec74 |
| 2026-12-18 | `drive-bundle/pull/392/merge` (4294fdf8225c) | +7 | OTHER | 5 files changed, 185 insertions(+), 41 deletions(-) | Merge f377b5f564ad63d5b0780157cc384f4b6a17eef4 into a7e0be8d3c339cbbc2 |

## C. Архивы drive-bundle (сводка, топ по объёму)
_уникальных: 81, в базу интегрировано: 1, в таблице: 12_

| Дата | Ref | +commits | Темы | Diffstat | Субъект |
|---|---|---|---|---|---|
| 2026-12-21 | `drive-bundle/archive/5663feafab15b6242bfd1efef04b11f2318aa01a` (5663feafab15) | +254 | BUILD/QA | 40 files changed, 6305 insertions(+) | [skip ci] Ignore the OS root when detecting enclosing tool layouts |
| 2026-12-21 | `drive-bundle/archive/9c9fd573915969286eec1ffbdbcbdca31d186825` (9c9fd5739159) | +89 | BUILD/QA, MAPS | 39 files changed, 4948 insertions(+) | test(map): require a Layers source transition after pilot mount [skip  |
| 2026-12-20 | `drive-bundle/archive/b41d73edb987388390433d9aa58a1578f813e17e` (b41d73edb987) | +88 | MAPS | 39 files changed, 4921 insertions(+) | test(map): distinguish bundled Chukotka source in Layers from child cr |
| 2026-12-21 | `drive-bundle/archive/1336e0b3861dcc2f5f897d197ea88cc4f29aa302` (1336e0b3861d) | +9 | BUILD/QA, PLATFORM, WEATHER | 7 files changed, 1036 insertions(+), 27 deletions(-) | test(weather): pair retry scheduler arms with the same foreground fixt |
| 2026-12-20 | `drive-bundle/archive/dde6ff00e80328e25f48572925b96ca49f4e8649` (dde6ff00e803) | +9 | BUILD/QA | 8 files changed, 343 insertions(+), 6 deletions(-) | Reuse user questions as drafts without replaying assistant output [ski |
| 2026-12-21 | `drive-bundle/archive/4bc1b52cee7d68f2e77ca6cb48f7c1be3b2a5f6d` (4bc1b52cee7d) | +8 | BUILD/QA, WEATHER | 7 files changed, 874 insertions(+), 27 deletions(-) | test(weather): observe retry-handler enqueue without draining the main |
| 2026-12-21 | `drive-bundle/archive/d79a639f8e7bb4bca06959862583121a94233635` (d79a639f8e7b) | +8 | BUILD/QA, PLATFORM, WEATHER | 6 files changed, 823 insertions(+), 27 deletions(-) | test(weather): distinguish retry registration and due-main work in a s |
| 2026-12-21 | `drive-bundle/archive/45840cf6eaa222f0a5fe6b6df4a0910e397c6751` (45840cf6eaa2) | +7 | BUILD/QA, WEATHER | 5 files changed, 643 insertions(+), 27 deletions(-) | test(weather): locate first stopped-request regression stage without c |
| 2026-12-21 | `drive-bundle/archive/64ac01ad7565277f402401c3970fe4b6f32f7667` (64ac01ad7565) | +7 | BUILD/QA, WEATHER | 7 files changed, 1021 insertions(+), 20 deletions(-) | fix(weather): reconcile GPS selection from the latest published weathe |
| 2026-12-20 | `drive-bundle/archive/25464ec2ac7cec62eaa801438c057ddb9777c01d` (25464ec2ac7c) | +7 | BUILD/QA, PLATFORM | 6 files changed, 287 insertions(+), 1 deletion(-) | Control for unchanged permissions in synthetic AI history test [skip c |
| 2026-12-21 | `drive-bundle/archive/3c2199921c6fed527d9259fead38e749ecca52e5` (3c2199921c6f) | +6 | BUILD/QA, JOURNAL/DATA | 3 files changed, 321 insertions(+) | Trace first unconfirmed completed-outing edit test boundary without lo |
| 2026-12-21 | `drive-bundle/archive/ad7f57fbfd238db3b467ef88e19055bb7d9f8849` (ad7f57fbfd23) | +6 | WEATHER | 7 files changed, 1014 insertions(+), 20 deletions(-) | test(weather): witness a second unrelated favorite update during the G |

## D. Прочие ref-ы
_уникальных: 199, в базу интегрировано: 74, в таблице: 10_

| Дата | Ref | +commits | Темы | Diffstat | Субъект |
|---|---|---|---|---|---|
| 2026-12-21 | `archive/petro-weather-selection-partial-20261221` (f2935ae41992) | +6 | BUILD/QA, WEATHER | 5 files changed, 604 insertions(+), 27 deletions(-) | fix(weather): fence GPS ownership and storage admission across stop [s |
| 2026-12-21 | `reports/android-ultra-lab` (4912c2eefe38) | +6 | BUILD/QA |  | ci report 20261221T122932Z-50800448307-template [skip ci] |
| 2026-12-21 | `archive/petro-qwen-stream-host-20261221` (4fe159ccaa44) | +1 | BUILD/QA, LOCAL AI | 4 files changed, 413 insertions(+) | test(ai): stage unwired Qwen decoded-chunk observation [skip ci] |
| 2026-12-20 | `verification/dot-m5-bundled-map-cache-0bce43a9` (8ac757b8b3e3) | +82 | BUILD/QA, MAPS | 39 files changed, 4831 insertions(+) | test(map): verify bundled pilot credits and cache ownership [skip ci] |
| 2026-12-20 | `test/weather-gps-held-receipt-h23-20261220` (e885d0ab4c33) | +2 | BUILD/QA, WEATHER | 3 files changed, 280 insertions(+), 6 deletions(-) | Add bounded synthetic Weather GPS commit-receipt regressions (test-onl |
| 2026-12-20 | `archives/f4381b82b8a2` (dd608f1d5df9) | +1 | OTHER |  | Archive DALVETER sources at f4381b82b8a27752e88ea0ca16a4eecc31534218 |
| 2026-12-18 | `ops/dalveter-autonomy-3` (69f8f7d17545) | +90 | OTHER | 94 files changed, 2684 insertions(+) | docs: record 14:45 green Android gate and Arena CONNECT import |
| 2026-12-18 | `pr/407` (4ccb2a42c17b) | +14 | DATA PROTECTION | 3 files changed, 396 insertions(+) | docs(backup): record real Android35 SAF cancellation and review PASS |
| 2026-12-18 | `audit/android35-068-20261218` (fe98e3391468) | +8 | DATA PROTECTION | 8 files changed, 355 insertions(+) | docs: audit restore coordinator implementation boundary |
| 2026-12-18 | `pr/408` (a361db860047) | +8 | MAPS/GPS | 3 files changed, 518 insertions(+) | Record verified GPX device-host byte agreement and completed emulator  |

## E. Интегрировано в базу f8dc (не дублировать)
- **BRANCH**: 27 ref-ов; примеры: `arena/f693796a-dalveter`, `development/backup-document-provider-20261216`, `development/backup-provider-cancel-20261216`, `development/candidate-quality-20261216`, `development/connect-cancel-20261216`, `development/knowledge-art-20261216`
- **ARCHIVE**: 1 ref-ов; примеры: `drive-bundle/archive/050aa60761b6c4a0dd88ee9d63c34451b50f6c02`

## F. Результаты сверки PR-heads #423–#437 с базой f8dc (22.12, ЭТАП003)
Метод: three-dot (кандидат) + two-dot (направление) по продуктовым файлам; валидация — только наш CI.
| PR | Вердикт | Причина |
|---|---|---|
| #423 fe26cee39 catalog drawer | **но-оп** | уже в базе (наша версия суперсет: есть HomeDrawerAssistantEntry + 2-й тест) |
| #424 220eb9983 AI confirmed-delete | skip | ядро в базе (ask(...mode), fixedAppHelp есть); two-dot = дивергентные реализации |
| #425 e83d883b7 backup entrypoint | skip | инверсия (f8dc новее: additions=0, deletions=5) |
| #426 3e38ea9bc antimeridian search | **но-оп** | фикс+тест (OfflineSearchTest.antimeridianSignsIndexTheSameMeridian) уже в f8dc, two-dot=0 |
| #427 ad024d5ed checklist restore | **но-оп** | addChecklistEntry(creationId)+checklistStringListSaver+тест уже в HEAD |
| #428 f58059113 weather recency | skip | инверсия (донорский saveGpsPlace vs наш saveGpsFix) |
| #429 0cd4277ee photo export | **но-оп** | two-dot=0 |
| #430 6f08fcd1d restore admission | **но-оп** | координатор уже имеет tryExclusive/admissionHeld (342ba3ada+01737c603 новее) |
| #431 49d7bffb5 weather expiry | **но-оп** | two-dot=0 |
| #432 21c4766b9 AI cold receipt | skip | инверсия (f8dc: allowCellular+openWifiConnection новее) |
| #433 945d7c8f journal restore | **но-оп** | ранее подтверждено |
| #434 3084c4194 read-only payloads | skip | та же линия, что #427 (уже в базе) |
| #435 a7e3b1b75 connect | **но-оп** | two-dot=0 |
| #436 105582a18 / #437 9e49c54ca | **но-оп** | three-dot пуст (в базе через PR #436/#437-линию f8dc) |
| #400 8ff2dd2b / #421 / #422 | **но-оп** | ранее подтверждено |
Остальные heads (#401–#420, #424-младшие) — старше базы (18.12 < f8dc 21.12), интегрированы линией #422.
