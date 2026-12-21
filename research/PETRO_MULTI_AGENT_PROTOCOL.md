# DALVETER — Autonomous Multi-Agent Engineering Protocol
Effective: 2026-12-20. Applies to every engineering team, including Design Ultra Lab.

## Admission and model selection
Before a major task, inspect the model catalog, running agents, exact branch and source commit, relevant changed paths, and exclusive owner per component. Catalog listing is not execution evidence. Verify by a minimal successful run when configuration changes; do not retry an already rejected model on each task. The established native GPT-6.3 Astra check continues every six hours. On a confirmed launch use `gpt-6.3-astra` with `max` or a verified higher useful mode, `xhigh` when `max` is unavailable. An unsupported-model error triggers the approved `gpt-6.2-astra` fallback at `ultra` (then `max` only if Ultra unavailable). Do not use any other model without owner authorization. Native agents start with `fork_turns="none"`. No nested agents. A reply proves execution of the requested configuration, not independent serving model attestation.

## Independent roles and integration
- Architect: read-only investigation, reproducible baseline, options, compatibility, risks, acceptance criteria.
- Builder: owns production writes and tests; use an isolated branch/worktree, smallest complete implementation, no placeholder or fabricated results.
- Auditor: first creates an independent baseline, abuse/data-loss/accessibility/performance checks and approval criteria without seeing Builder conclusions. After all first-pass results are collected, review the actual Builder diff on its exact SHA and compare test evidence. Independent baseline review is not code review. Rework and re-review any blocker.
- Root: reconcile evidence, avoid concurrent writes, run exact acceptance tests, preserve original failures and reruns separately, and publish verified checkpoints. A compile/preflight/capacity block is not a product test failure. No untested merge.
- Self-contained brief: scope, DALVETER repository URL, branch/exact base SHA, relevant files only, constraints, change boundaries, acceptance tests and evidence/receipt format. Never include secret or private data unnecessarily.

## Teams and runner ownership
Queue Android core, UI/UX, graphics, maps/navigation, local AI, weather, knowledge, fishing, hunting, tourism, field tools, database/backup, defensive security, performance, automated testing, open-source research, environment and release/integration. Use trios for large tasks, not routine mechanics; one runner at a time unless genuinely independent capacity exists. Reuse ongoing compatible roles instead of duplicating them and report which were reused. Design Ultra Lab can separate UX Architecture, Visual Design, Graphics, Compose Builder, Visual Audit and Performance Audit into waves. Do not mix mockups, JVM-rendered previews, emulator or phone evidence. Use local indexing, deterministic checks, hash-pinned inputs, compact handoffs and Context Mode when available; do not imply zero usage.

## Constraints and priority
Zero financial budget. No separate Work or Codex tasks, paid APIs, DroidBridge or Figma. No changes to main, release signing or publication without the agreed gates. Priorities: remaining regressions; Home and icon pack; actual detailed offline map pixels; legitimate local-model download/inference; trustworthy weather; visual prototypes; Android hands-on acceptance. Continue the existing work and preserve model/test boundaries.

## Execution Receipt template
Task / Repository / Branch / Base SHA / Result SHA:
For each agent: name / role / requested model / confirmed runtime model or unverified / effort / fork mode / observed UTC start and finish or unknown / status / changed paths / tests run, passed and failed / unverified checks / limitations.
Totals: started / completed / failed; fallback; integration status; GitHub links; next tasks. Durably record the exact revision and avoid conflating targeted, full, device and synthesized evidence.
