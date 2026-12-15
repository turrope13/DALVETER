# DALVETER — PLANNER-STORAGE-004

Date 2026-12-15 UTC. Branch development/safety-checklists-20261215. Parent a5483e4c61732bdb0d1b73b7a864af259a18b92e. Source and report committed atomically.

## Finding and changes
PLANNER could silently discard unknown future fields on a typed JSON rewrite. Reuse bounded strict JSON guard; reject unknown plan, checklist and resource profile fields before any transform; verify exact model round-trip before commit and strict readback. Read-only access continues for otherwise valid future documents; absent legacy resource profile remains supported. Propagate CancellationException. Preserve restore admission, lock order, preference key, schema, stable IDs and existing link checks. No external dependency or copied code.

## Evidence and limits
Two additional Robolectric methods cover three nested field levels, duplicate/trailing JSON, cancellation and raw-byte preservation. NOT_RUN; no Android compile/device evidence. Host regression 44/44 is historical, not evidence for this change. Strict bounds may reject oversized/invalid legacy documents, requiring reviewed recovery instead of automatic rewrite. Cross-store stable read remains read-only. No APK/AAB, paid services, DroidBridge or auto merge. Next: current host/static/security CI.
