# DALVETER — SAFETY-STORAGE-002

Date: 2026-12-15. Branch development/safety-checklists-20261215. Parent 8178afa9ce22d0f3872246b9122efd2bcb972e30. Source and report committed atomically.

## Problem
SAFETY readUnsafe parsed JSONObject and reconstructed typed data; unknown root/plan/contact/group/item fields could disappear in the next successful rewrite. Duplicate JSON keys and trailing content could be normalized away by permissive parsing. New explicit checklist append must not worsen this risk.

## Changes
Use existing project-owned strict guardBackupJson before JSON parsing (same bounded scanner already used by saved-place codec). Unknown fields remain readable when their known fields are valid, but all writes reject them before transforming data. Check schema at five object levels and preserve stored raw document on rejection. Validate the candidate encoded document, known-field schema and exact model round-trip before writing; retain confirmed commit/readback and existing restore-write admission. No schema migration, no dependency, no paid resources, no copied upstream code. Added two Robolectric test methods covering five unknown-field levels and duplicate/trailing raw documents. Previous checklist tests remain.

## Evidence and limits
New Android storage checks NOT_RUN (no Android test environment in this session); no claim of Android compile or runtime success. Previous host checklist 9/9 PASS applies to unchanged model/repository/test sources, not new storage code. Strict JSON scanner uses existing default size/depth/value/key limits; overly large or malformed legacy documents may become unreadable rather than being rewritten; require a separately reviewed recovery path. No new release gate closed. Remote Actions not triggered by isolated branch. Existing Detekt and MobSFscan FAIL, full Android/UI NOT_RUN. No APK/AAB, DroidBridge, production restore or auto merge. Next: Android acceptance and integration, then remaining DIARY/NAVIGATION and static/security gates.
