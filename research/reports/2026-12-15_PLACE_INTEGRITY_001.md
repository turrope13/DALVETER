# DALVETER — PLACE-INTEGRITY-001 / SECURITY-POLICY-001

Date: 2026-12-15 17:27 UTC. Roadmap R02/R03 advanced, not closed.
Repository: https://github.com/turrope13/DALVETER
Starting ref: development/data-safety-20261215 at 24e78a8611d783b2c6be71bbd19f3ae237154673
Main: 8ebff2bdd9d4c63fc9f07615ef762fc7c4ce871c
SUPER LAB: ae3092311bd6b09980786f9449dc2a72a2325217
Branch: development/place-integrity-20261215
Source changes: ef0a0821aec40aab02dcd1131f82145fc8476d3d
Draft PR: https://github.com/turrope13/DALVETER/pull/4, based on data-safety, not merged. Initial API mergeable=false/merge commit absent; review/recheck required. Final report commit SHA is resolved from current branch ref (cannot self-embed its own hash).

## Baseline and integration
Queried GitHub branches, recent commits and PR #1–#3. PR #1 merged main import into Super Lab; PR #2 draft, PR #3 draft based on Super Lab. Data-safety is 17 commits ahead and zero behind SUPER LAB at starting ref; carries real app changes. Reviewed AGENTS.md, SUPER_LAB_HANDOFF.md, source registry, priority revisions, archived source manifest (bounded inspection), DATA-SAFETY-005 and release roadmap. Historical run 49599686480 PASS 34 host groups; 49599686573 preflight PASS; 49599686494 Semgrep PASS; 49599686506 Detekt FAIL (14055 vs 14037); earlier 49599124278 MobSFscan FAIL. These runs precede this branch; not inherited as new verification. No proof all parallel archives were integrated. Created isolated child branch to avoid overwriting parallel work. Comparison before report: 5 ahead, 0 behind, 5 changed files.

## Cycle PLACE-INTEGRITY-001 — preserve saved-place documents
LocalStore previously parsed an array using Android's permissive JSON parser and reserialized known fields only. Added bounded strict JSON guard before reading; reject duplicate JSON object keys/trailing content, invalid or duplicate saved-place IDs, non-string IDs. Existing unknown top-level place fields remain readable where compatible, but block rewriting the entire document to avoid data loss. Known text fields and integer timestamps checked before any rewrite; no silent object/string or fractional timestamp coercion. Existing optional legacy fields remain optional; supported coordinate representations still normalize on rewrite. Validate candidate list IDs and decode encoded document before mutation; reject invalid coordinates, nonprivate rows, unsafe filenames, invalid JSON. Require successful commit, exact string readback, and decoded equality before confirmation. Existing restore writer lease and document lock retained. No migration, deletion, or change of stable IDs. Deliberate conservative tradeoff: if a document contains newer unknown fields, editing/deleting even an unrelated row is blocked until a lossless migration or field-preserving editor exists. No recovery, rollback or persistence across process death claimed.
Added seven Robolectric methods, including multiple invalid JSON/identity/type fixtures, valid legacy edit, invalid candidate, restore admission. Android tests and Kotlin/Android compilation NOT_RUN; no assertion that candidate is production-ready.

## Cycle SECURITY-POLICY-001 — manifest source gate
Existing gate accepted an exported launcher with one valid filter plus other actions, data or filters. Added exact single MAIN/LAUNCHER filter policy and checks for missing or duplicate literal component names. Integrated helper into existing manifest_policy.py. Does not canonicalize alternate package-name spellings, audit explicit intents or prove merged-manifest security, does not alter source AndroidManifest.xml or minSdk, and does not resolve StrandHogg. Ten new pure Python test methods (extra filters, action/category/data, duplicate action/names, malformed child, valid launcher/component).
Official references reviewed: https://developer.android.com/reference/android/content/SharedPreferences ; https://developer.android.com/reference/android/content/SharedPreferences.Editor ; https://developer.android.com/reference/org/json/JSONObject ; https://developer.android.com/guide/components/intents-filters ; https://developer.android.com/privacy-and-security/security-tips . Android commit can fail and in-memory observation is not a process-death proof; intent filters do not prevent explicit invocations. Reused existing strict scanner, restore gate, unittest and ElementTree; no external implementation copied or dependencies added, no new license obligation. Registry candidates remain reference-only.

## Files and commits
- b8be2cd24dae66ea49dd2c38c2a8a19776ad33f2 — app/src/main/java/ru/dikora/app/data/LocalStore.kt
- aacbdb07e91d03d5f1dd79dc97a6809ebe96f7ef — app/src/test/java/ru/dikora/app/data/SavedPlaceIntegrityTest.kt
- fcfb4bbe12c887ab9a7b78107ab7bc58aec6ce8e — research/launcher_policy.py
- a91f9f41b44a18f08e7b1883aefaaf63559d6ce5 — research/test_launcher_policy.py
- ef0a0821aec40aab02dcd1131f82145fc8476d3d — research/manifest_policy.py
- This report and research/LATEST_CHECKPOINT.md: documentation-only children.

## Verification
PASS: local Python unittest, 30/30 (10 new + 20 existing). All four exact Git blob hashes verified against connector: launcher_policy.py 837a9332ee11b1f68c2ce9fd47e4cbe51c875d17; test_launcher_policy.py 3898b10e5542128defd736ade7a7640111fd0386; manifest_policy.py 3c46356ef3b9c78b876c51d3862a22b6b8f5c8ed; test_manifest_policy.py b065af1133b9d6fe1a68ca2345afc1591411d769. Local test fixture set was manually reconstructed and checked by Git blob SHA, not full checkout.
PASS: source XML check on exact manifest (1720f235f74453c547fd5b1dc7c8023760ca0eba), legacy backup rules (49fc980ef50bd21ce3d3f8ca5f1680f7760c7b55), modern rules (b853a8d2452fe340b2e07d1899f3437e49fb123b): zero findings. Source-overlay discovery only within local fixture directory; complete checkout overlay scan NOT_RUN.
FAIL: none among current local executed tests. Historical failures Detekt/MobSFscan/ktlint not resolved.
BLOCKED: DroidBridge tunnel disconnected; local Git DNS unavailable; no Android JSON/SDK jar in local checked locations. Context Mode real execution NOT_RUN, used bounded connector reads; no claimed token savings.
NOT_RUN: seven Robolectric methods; Kotlin/Android compilation of LocalStore; whole host suite, full preflight, Semgrep, Detekt, MobSFscan, ktlint, merged manifest, device/restore tests. Existing workflow push branch scope excludes child branch; all commits used [skip ci] pending integration/review; no Actions run claimed for this branch. No APK/AAB or paid services initiated; no independent billing audit.
No release stages closed, no readiness percentage. Previous 85-row matrix historical for new app tree; deliberately not refreshed as PASS.

## Next
1. Review PR #4 and resolve mergeability, run source-only CI on candidate/integration branch with explicit no-packaging graph. Android tests remain deferred as required.
2. Expand LocalStore adapter checks (commit false/readback mismatch, concurrent mutations, unknown-field-preserving migration); validate existing records on device when authorized. Review callers' error handling. Do not remove unsupported rows.
3. R02 async settings writers, active-session admission, raw DAO/background writers, process-death recovery; keep production restore blocked.
4. R03 targeted Detekt findings by changed path; MobSFscan compatibility decision; no minSdk change without review. R04–R10 parallel.
Checkpoint: development/place-integrity-20261215 / ef0a0821aec40aab02dcd1131f82145fc8476d3d (source candidate, partial verification) / next: PR review and source regression; then remaining writer paths.
