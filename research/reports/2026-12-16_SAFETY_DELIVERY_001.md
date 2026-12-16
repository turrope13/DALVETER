# SAFETY-DELIVERY-001

Date: 2026-12-16. Source PR #39, head 690cf6c8462d5a30a484f3a7294051f784bf6304; source verified native run 49797904499 and provenance 49797904524 on c869865f2230cdc17a5ef3471c05bf766b2ae035. Target development/safety-delivery-20261216. Main comparison: 347 commits ahead, zero behind. No main merge.

## Parallel work
- Arena #37 (41b4cd3be6110d30524b1828b5f5ae1ea136b879), offline text/index cancellation; push host run 49798350453 SUCCESS. No offline-index edits here.
- PR #40 (e8e3e912a68508c81969b53989fb6292628a25ff), WebP bitstream geometry; Detekt SUCCESS, Android CI in progress at discovery. Remains separate, not imported.

## Problem and change
The receiver previously reloaded the plan and then posted outside the reconciliation lock. If reconciliation cancelled obsolete notices between these operations, the stale receiver could subsequently recreate a notice. Move final durable plan read, identity check, clock decision and notification side effect into the existing reconciliation monitor. Preserve restore-admission policy: notification delivery does not acquire a document-writer lease. Registration and cancellation still require writer admission. Existing public JNI, data formats and Android PendingIntent identities are unchanged. This serializes reconciliation, not all storage edits or direct restore paths; no guarantee of OS delivery or complete race elimination is claimed.

## Super Lab and checks
Reused pinned project engineering-verification skill, source catalogue and MIT Superpowers license evidence (522986dabe61efd8bee711a6ffe30df679cf6195), existing Kotlin/JVM regression, Detekt 1.23.8 SHA-pinned installer and Actionlint pinned revision. No new dependencies or unreviewed third-party scripts; no copied external code. Existing source-only workflows activated on isolated branch, no packaging workflows enabled.
Three new host scenarios cover stale/early/ambiguous/failing snapshots, delivery during exclusive restore admission, and serialized delivery/reconciliation ordering. Existing seven cases retained. Host script, broader regression, Detekt and workflow lint PENDING at commit, record exact workflow evidence in follow-up. Android compiler/runtime, device notification and APK/AAB NOT_RUN. Revert this isolated commit to roll back.

Next: collect host and static evidence on source SHA; investigate failures without changing baseline. Independently review #37 and #40 before any integrated candidate; do not auto-merge.
