# DALVETER — DIARY-HOST-INTEGRATION-002

Date: 2026-12-15. Branch development/safety-checklists-20261215. Parent a8ff1885c747c0f097f1e9e0ddc594307ffa2e17.

Extract production activity source from Compose into pure Kotlin, preserving exact semantics (global deduplication, kind-independent earliest month, selected-kind counts, local zone, completed months). UI now calls the same function as tests. Existing host model extraction reads exact Room data declarations without annotations; no substitute domain models. Extend host test from 11 to 15 scenarios: real rows + calculateJournalStatistics, conflicting identities across kinds, same instant across zones, current/future/ambiguous history, other-kind coverage. Register source/model dependencies in existing trigger list. No DB/schema/write/dependency changes. Host test NOT_RUN at initial commit; actual Room/Compose NOT_RUN. No APK/AAB, no paid resources, no DroidBridge, no auto merge.
