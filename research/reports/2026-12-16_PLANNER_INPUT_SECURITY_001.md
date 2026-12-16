# PLANNER-INPUT-SECURITY-001

Date: 2026-12-16. Base: 90d032fcdb0f8fa733cdabed497b82bc2c6468b9, development/unified-grok-chatgpt-20261216 (PR #36).
Branch: development/planner-input-security-20261216. Separate from Arena PR #37 (offline index; main-based) and image/map changes.

## Work
1. Planner resource editor: prevent silent truncation of participant/reserve/rate/stock values. Preserve ordinary (including invalid) raw input within the existing 64-char parser budget; keep one extra char for oversized input so parser rejects it. Keep grouped Russian decimals intact, parse stock once per composition. No stored schema, preference names, or calculation changes.
2. Four host scenarios and one JUnit regression method cover invalid participant/reserve values, grouped maximum and invalid extra digit, bounded oversized input. Existing host resource group now runs with expanded field suite.
3. Security triage: previous provenance run 49794038823: provenance PASS, secret scan FAIL (six metadata findings). Three exact local SharedPreferences identifiers in Gear/Journal/Planner favorite stores, three references to those same literals in reviewed Gitleaks config; inspection confirmed these are fixed identifiers, not credentials. No credential value read or changed. Apply existing reviewed config on unified workflow, exact path + exact literal rule, express literal as explicit regex character classes so scanner can distinguish policy text from a credential assignment. Add isolated synthetic controls verifying all three exact exceptions, altered token-like values in same paths and matching literal outside approved path. Keep full checkout scan and failure exit; no broad ignore or lowered threshold. Run scan even if policy test fails. Include source/config/script changes in trigger paths.
4. Activate existing host, Detekt, actionlint, and provenance workflows on branch. No Android packaging, no paid runners, no new dependencies, no main merge.

## Tool discovery/use
Existing Gitleaks pinned commit 107a41827bb6698dbbff756b2300537774a1d84c and reviewed rules from DALVETER lab selected over adding another scanner. Existing JVM host script and Python stdlib used; no external source copied, no new license exposure. Existing Gitleaks fixture in dalveter-agent-smoke reviewed and extended for the three paths and unrelated path. Resource-based design from current app; no external model calls.

## Verification
- PASS: metadata-only inspection of prior six findings and source identifiers.
- New host, security controls, provenance, workflow lint and Detekt: PASS on the exact tested code SHA below.
- Android/JUnit, APK, emulator, native: NOT_RUN for this change; APK/AAB not requested.
- Audit kit, Context Mode runtime, full independent tool integration: NOT_RUN in connector-only environment.
- No claim of release readiness. Verify new CI on exact commit before integration.

Next: check targeted workflow results; fix failures without changing baseline budgets. Review Arena PR #37 independently against unified base, port only after tests; do not merge either branch automatically.

## Confirmed CI evidence
Tested source SHA: `a90ac746650fe29dfe92be12d22d3669a47f241d`.
- [Expanded host regression](https://github.com/turrope13/DALVETER/actions/runs/49796701306): 9/9 jobs PASS, 48/48 named host scripts PASS (connect 1, repository 9, field 7, AI 2, maps 7, data 11, weather-storage 4, backup 3, tracks 4). Planner resource script contains 30 scenarios (4 new); executed successfully. No fabricated per-case counts beyond source enumeration and successful exit.
- [Provenance and Gitleaks](https://github.com/turrope13/DALVETER/actions/runs/49796701567): PASS 2/2 jobs; synthetic negative and positive controls explicitly PASS, actual checkout scan reported no leaks found. Does not establish historical secret absence or absolute security.
- [Actionlint](https://github.com/turrope13/DALVETER/actions/runs/49796701401): PASS.
- [Detekt](https://github.com/turrope13/DALVETER/actions/runs/49796701266): PASS regression budget; raw exit 2, 13,992 findings vs 14,037 baseline, zero per-rule increases. Legacy findings remain.
- PR [#38](https://github.com/turrope13/DALVETER/pull/38), draft and mergeable at review. No merge.
- Arena PR #37 reviewed; its branch is based on main 8ebff2b; compared head to unified SHA, diverged (342 commits unique to unified, 3 unique to Arena). Additive coordination comment recommends forward port onto unified and notes callback retention. No changes to Arena branch.

This report-only follow-up does not change tested source. Keep tests attached to tested SHA; Android JUnit/Compose packaging and device remain NOT_RUN.
