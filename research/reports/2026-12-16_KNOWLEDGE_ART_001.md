# KNOWLEDGE-ART-001 — 2026-12-16

Integration base 997bd817321ad726ff7bb4beb65a679b620bc376; parent afca76db149950ea0b95b4688da91b8b603ae477 (knowledge recovery PR #11); isolated branch development/knowledge-art-20261216. Stage exact field arithmetic app and host test files from 82e0255277286f891e19dd19204e4f29ba8b0edc (PR #10), without closing or merging the original PR. No changes to main or release-integration ref.

## Confirmed evidence
- Base Android run 49743745947: 1246 PASS, 1 skipped, 0 failures/errors of 1247; actual packaged manifest and debug signature PASS. Super Lab 49743752280 and Semgrep 49743745971 PASS. Source quality 49743745928 FAIL.
- Knowledge recovery Android run 49744248544: 1249 PASS, 1 skipped, 0 failures/errors of 1250; manifest findings empty, PASS. Detekt 49744248533 FAIL.
- Field arithmetic run 49742342622: all 8 host jobs PASS, field-device group PASS. Detekt 49742342689 FAIL 14039 vs baseline 14037 (previous 14053). No lint threshold changes.
- Real Android emulator run 49743746024: 8/13 scenarios PASS, 09-knowledge FAIL. Downloaded artifact 16973637747 (DALVETER-emulator-evidence); failure-crash.txt contains main thread java.lang.VerifyError: Verifier rejected KnowledgeScreenKt.KnowledgeScreen, [0x5686] copy1 v0<-v315 type=Reference: java.lang.Object cat=1, classes12.dex. Stack enters from DikoraApp.kt:1534. failure-activity.txt and failure.xml confirm Nexus Launcher is foreground after crash. This is actual ART rejection, not a catalogue read error or a mere selector mismatch. Remaining emulator scenarios NOT_RUN.

## Changes
- Introduce deliberately non-inline Compose layout slots for header, filters, body and a separate composition boundary for dialogs/advanced filters; keep existing state owners, callback behavior, rendering order, ColumnScope weight/alignment, and UI content. Goal: reduce generated method size/register pressure. This is a targeted candidate, not a claim that ART fix is verified. No compiler/version changes or disabled verification.
- Root catalogue search field is collapsed by default. Change emulator online/offline knowledge checks to require both actual catalogue heading and identifier button, not navigation tab or hidden search field. Add selector regression covering actual root, incomplete/foreign UI and home false positives. Continue to require actual real-emulator evidence.
- Stage the reviewed battery projection source/tests exactly as tested in PR #10, retaining the report, and the already validated retry fix from PR #11 by ancestry. Enable existing Android validation, emulator, expanded host, and Detekt workflows on this branch. No new dependencies, storage format changes, permissions, paid resources, Figma, DroidBridge or release publishing.

## Research and tools
Existing GitHub Actions artifact download, ZIP inspection in isolated local container and Android crash log are used for evidence. Official Compose references consulted: https://developer.android.com/develop/ui/compose/performance/bestpractices (inline layouts and recomposition boundaries), https://developer.android.com/develop/ui/compose/architecture (state/events and grouping parameters). Public documentation only, no third-party code or library copied, no new dependency/license obligation. Context Mode runtime unavailable in this chat; bounded reads used.

## Validation and next steps
New Android/ART/host/Detekt NOT_RUN at authoring; require new SHA results. If VerifyError persists, split state/effects into smaller explicit state holders and inspect generated DEX, without changing Android API support. If knowledge opens, finish planner and offline scenarios and test search flow. MobSFscan legacy OS risk, ktlint, Detekt and final release/device validation remain open. No autonomous merge. Rollback by retaining the prior refs and abandoning this isolated candidate.
