# DALVETER Super Lab — handoff

## Workflow
1. Use the current Super Lab branch and compare with main before every integration.
2. Read root AGENTS.md; run the smallest relevant host test, then the broader regression group.
3. Use Context Mode for bounded reads and test summaries. Its MCP server passed a synthetic functional probe; actual OpenCode model-driven tool hooks and token savings remain unverified.
4. Preserve all raw findings. Detekt per-rule budget blocks count increases but does not detect same-count replacements. ktlint remains a separate failing formatting baseline. Do not bulk-format the app or suppress findings for a green badge.
5. Run the integration preflight, source provenance, security checks and relevant host regressions. Record commit and run URL, and distinguish PASS, FAIL, BLOCKED and NOT_RUN.
6. Do not execute Android packaging before the authorized release stage; no paid service, runner or model. Do not automatically merge generated code. No arbitrary shell commands through research/host_plan.py.

## Validated tools and evidence
- Context Mode/OpenCode installation, doctor and independent MCP probe: runs 49570645373 and 49572244907. No model call.
- Host regression: 22/22 groups run 49574024869; 19/19 additional group runs 49576202567; 12/12 deep group runs 49579280126. These are 53 successful group executions across historical runs, not necessarily 53 distinct groups.
- Native host sanitizers: 49574965366; ARM64 syntax-only JNI and exact NDK: 49575758400. No linked Android binary.
- Dependency OSV direct Maven: 23/23 declared libraries, no returned advisories, run 49575659975. pip-audit direct Pillow and Renovate validator: 49577243857. Renovate bot not activated.
- Actionlint, ShellCheck, Zizmor, Ruff, Semgrep, Gitleaks: individual run evidence in cycle reports. MobSFscan source-only: run 49580576326, one ERROR rule requires review.
- Detekt regression count gate: run 49579925361, raw analyzer exit 2, 14037 findings retained, no increases; not a clean codebase.
- Source catalogue: 134 entries (19 verified revision/root license, 114 candidates, one license review pending), 36 archived source files checked. Discovery run 49580322201 surfaced nine unreviewed candidates; results are metadata only.
- Deterministic host-plan smoke: 49580066998. Not an autonomous AI agent.

- Android CLI signed package 1.1.17205650 version/help passed, run 49620627750. Six local skills and seven pinned upstream references validated in run 49619941157. No external model call or APK. Android CLI documentation search/fetch PASS, run 49621409336; official Room migration article returned 17001 bytes. IntegritySummary host probe PASS (70 cases), run 49621409365. Detekt threshold PASS, raw exit 2. Semgrep initially flagged explicit yaml.BaseLoader; see phase 6 for rule refinement and test evidence.

## Security and release blockers
- MobSFscan android_task_hijacking2: source manifest currently allows Android API 26+ via Gradle and has one exported launcher. Android official guidance https://developer.android.com/privacy-and-security/risks/strandhogg recommends minimum API 30 to fully mitigate the OS-level StrandHogg variants. Do not change minSdk or claim mitigation without compatibility decision and device testing. Source-manifest policy is a limited regression check, not a cure or merged-manifest verification.
- All actual Android packaging, emulator/device smoke, merged manifest, Android native linking and release readiness checks are deferred per user instruction.
- Existing Kotlin debt and upstream component license checks remain open. GeographicLib is a reference test only, not vendored.
- No verified free model/provider for unattended coding, no actual autonomous code generation or confirmed token savings. Never use paid credentials by default.
- Public standard hosted runners used, billing not independently inspected. Tool installations are per-job. Most triggers are intentionally scoped to the Super Lab branch; activate main triggers only after review.
- Draft PR #2 is the integration vehicle. Do not merge solely because source preflight passes.

## Cross-chat handoff / pause
Read `research/CROSS_CHAT_LAB_POLICY.md` first. User paused laboratory expansion on 2026-12-15. Latest confirmed phase 6 checks: registry PASS 49622023263, Semgrep PASS 49622023342, Detekt threshold PASS 49622023337; 70+15 host scenarios PASS and full ktlint FAIL in 49622023237. Do not start new work until requested.

## Stage 004 freeze (2026-12-22)

Super Lab expansion is frozen by the stage-004 preservation directive. Everything needed to resume is archived on branch `arena/archive-20261222-full` (`research/arena/`: §7 docs, K2 evidence ×35, infra, PARALLEL_DEV_REGISTRY §F verdicts for PR #423–437, AT002 report, recovery bundles). Green baseline for resumption: `arena/ci-prod-003=e7be17628f95` (1878/0/0/1, lint 0/137). No new lab runs, no trigger activation, no service enablement until a new brief arrives. Older versions of this handoff remain in git history.
