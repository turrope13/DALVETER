# KNOWLEDGE-RECOVERY-001 — 2026-12-16

Base 997bd817321ad726ff7bb4beb65a679b620bc376, development/release-integration-20261216. Isolated branch development/knowledge-recovery-20261216; do not cancel Android/emulator evidence for PR #7. Previous preflight 49743752280 and Semgrep 49743745971 PASS; source quality 49743745928 FAIL, Android 49743745947 and emulator 49743746024 in progress at review. PR #10 host 49742342622 PASS; Detekt 49742342689 FAIL 14039 vs baseline 14037, improved by 14 relative to 8386840. PR #10 not merged.

## Application defect
AssetKnowledgeCatalogProvider used lazy<Result<KnowledgeCatalog>>. An initial read/parse failure was cached for the provider lifetime, preventing the UI retry path from performing a new asset read. Replace with synchronized success-only cache, validated catalogue before cache, cancellation propagation, same production Context constructor and asset path. No persistent data migration, no storage clearing, no network. The emulator failure at 09-knowledge is not proven to be caused by this defect.

## Tests
Three Robolectric/JUnit regression cases: transient read fails then succeeds and caches; invalid catalogue fails then succeeds; cancellation propagates and subsequent read succeeds. Existing Android validation and Detekt branch triggers extended only to isolated branch. New CI pending at commit creation; no claimed PASS. No dependencies added. Existing Android SDK/JUnit/Robolectric used, no new tools necessary. No paid resources, Figma, DroidBridge or release publishing. Context Mode not available in current chat; bounded connector reads used. Next review Android and Detekt results, compare with integration head, and diagnose actual emulator failure artifacts.
