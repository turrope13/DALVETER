# DALVETER SKILLS LIBRARY (ЭТАП011 §9)

Source: verified stage-004…011 processes (no borrowed instructions executed).
External libraries surveyed (content ideas only): superpowers (process skills), OpenSpec (spec deltas),
beads (persistent task memory), agent-skills (SKILL.md format, agentskills.io), super-spec (requirement→PR,
Apache-2.0). They target Claude Code/Codex/OpenCode hooks — NOT installable in Arena Agent Mode;
therefore this library encodes DALVETER's OWN checked workflows in the same spirit (self-contained cards).
Integration with AGENTS.md: each card's trigger line maps to an AGENTS.md section pointer (below).

## 01. integration-patch
- **Purpose**: Adopt an upstream patch/branch into arena/ci-prod-003
- **Entry**: queue entry (INTEGRATION_QUEUE.json) with branch + priority
- **Sequence**: merge-base → unique commits (git cherry/merge-tree) → classify ALREADY_INTEGRATED / PARTIAL / NEW → diff HEAD..BR per file → decide: adopt their version / hand-merge / skip
- **Checks/criteria**: precheck.py on every changed file; -minus- lines audited for deletions of OUR newer code (git log -1 HEAD vs BR per file)
- **Known errors**: no file adopted whose branch-side last-commit is OLDER than ours unless content-verified; no workflows with foreign triggers
- **Tools**: checkout BR -- <file> only after audit; never whole-branch merge for aggregates
- **Output format**: precheck PASS → commit (integration(EXn/§17)...) → push SSH → receipt watch

## 02. ci-receipt-protocol
- **Purpose**: Verify every push's CI before claiming success
- **Entry**: pushed SHA on arena/ci-prod-003
- **Sequence**: push → ls-remote arena/ci-receipts → wait until SHA= matches → parse tests/lint/shots → compare 2188/0 baseline
- **Checks/criteria**: receipt message contains pushed SHA; count ≠ baseline → investigate before next push
- **Known errors**: never claim green from 'queue status'; never two pushes while a run is in-progress (check first)
- **Tools**: git ls-remote ssh://... refs/heads/arena/ci-receipts (API rate-limited)
- **Output format**: receipt SHA match + tests 2188/0 + lint 0/33 → proceed

## 03. precheck-gates
- **Purpose**: Local static gate before CI (no local compile possible)
- **Entry**: changed file list
- **Sequence**: python3 scripts/ci/precheck.py <files> → syntax (ast-parse) → imports → known-mistakes → kotlin-sanity → detekt-style advisory
- **Checks/criteria**: PC=0; style WARN never blocks; type-level errors NOT caught — verify API signatures by grep/javap first
- **Known errors**: do not edit secrets with sed; do not treat PASS as compilation proof
- **Tools**: precheck.py (project); kotlinc unavailable (RAM)
- **Output format**: precheck PASS + CI green

## 04. visual-regression
- **Purpose**: 12-suite screenshot capture & review
- **Entry**: code touching ui/screens or tokens
- **Sequence**: push → CI captures runs/<sha>/<suite>.png → arena/ui-screenshots branch → read VISUAL_CATALOG for BEFORE/AFTER → compare geometry/a11y/content
- **Checks/criteria**: receipt shots 12/12; chip texts fit 268dp at 100/150/200% (measure before push)
- **Known errors**: no font-size/label guesses; no claiming visual change without SHA-linked images
- **Tools**: raw URLs https://github.com/turrope13/DALVETER/raw/arena/ui-screenshots/runs/<sha>/<suite>.png; GALLERY.html
- **Output format**: 12/12 + review recorded in catalog

## 05. context-engine
- **Purpose**: Read only what's needed (byte budget)
- **Entry**: question (log/symbol/file/receipt/stats)
- **Sequence**: python3 scripts/context/ctx_query.py search|sym|file --range|log --markers|receipts --last N|stats
- **Checks/criteria**: returned bytes ≪ raw file (measured 238669→2400 log); no invented token %
- **Known errors**: no full-file reads when grep suffices; secrets never into context
- **Tools**: ctx_query.py + FTS5 db ~/.cache/dalveter-lab/context/ctx.db
- **Output format**: answer sourced from indexed slices

## 06. branch-intelligence
- **Purpose**: Triage the 1045-ref field
- **Entry**: queue shrunk / new candidates
- **Sequence**: python3 scripts/integration/branch_intel.py (5 min, no checkout) → BRANCH_INDEX/UNIQUE_PATCHES/INTEGRATION_QUEUE
- **Checks/criteria**: queue counts sum to len; group by merge-base (192 → 74 groups) to avoid duplicate work
- **Known errors**: never full cherry across all refs (>900s timeout); strip origin/ prefix before classify
- **Tools**: branch_intel.py
- **Output format**: updated queue + report

## 07. security-review
- **Purpose**: Incremental security pass (§13)
- **Entry**: changed workflows/crypto/file-paths
- **Sequence**: permissions audit → path-traversal/GPX/ZIP-Slip review → (zizmor/gitleaks when available) → record in SECURITY_INCIDENT_REVIEW
- **Checks/criteria**: minimal job permissions; pinned action SHAs; no secrets in logs/reports
- **Known errors**: no weakening checks for green; artifacts not deleted; append-only history
- **Tools**: grep/audit scripts; SECURITY_INCIDENT_REVIEW.md
- **Output format**: findings recorded with SHA evidence

## 08. native-ai-verify
- **Purpose**: Prove host inference (≠ Android)
- **Entry**: GGUF model + llama build
- **Sequence**: sha256 model → llama-cli seed-42 fixed → capture tok/s + exit codes → corrupted-file negative tests → HOST_INFERENCE_EVIDENCE.md
- **Checks/criteria**: EXIT=0, tok/s measured (18.46); bad magic→1; bad weights→0 (no silent pass)
- **Known errors**: never claim Android inference from host run; JNI arm64-only → host JVM test BLOCKED by design; no paid APIs
- **Tools**: llama-cli + /var/tmp/dalveter/lab/models/*.gguf (sha-verified)
- **Output format**: evidence doc with commands+outputs

## 09. map-gps-scenarios
- **Purpose**: Verify map/GPS resilience (§19)
- **Entry**: location/map code change
- **Sequence**: walk scenario matrix: GPS loss/off, network loss, rotation, permission denial, offline tiles, cancel-record
- **Checks/criteria**: each scenario has a code-level or test-level check; status chips final texts only
- **Known errors**: no fake buttons/data; no unmeasured claims
- **Tools**: PremiumHomeStatusTest, emulator smoke
- **Output format**: scenarios listed with pass/fail evidence

## 10. weather-verify
- **Purpose**: Weather correctness (§20)
- **Entry**: weather code change
- **Sequence**: hourly/daily/polar/ageing checks → computed≠measured labeling → offline path
- **Checks/criteria**: staleness logic tested; no paid API introduced
- **Known errors**: no invented percentages
- **Tools**: existing weather tests (diary5)
- **Output format**: tests green + notes

## 11. design-tokens
- **Purpose**: Component/token changes (§24/§25)
- **Entry**: ui/screens or DikoraTokens edit
- **Sequence**: edit → width-math at 100/150/200% → precheck → push → visual 12/12 → catalog update
- **Checks/criteria**: texts fit without ellipsis; light/dark + TalkBack labels intact
- **Known errors**: no ad-hoc colors/sizes outside tokens
- **Tools**: VISUAL_CATALOG.md, GALLERY.html
- **Output format**: shots 12/12 + catalog SHA

## 12. flaky-triage
- **Purpose**: Kill flaky tests by root cause (§26)
- **Entry**: intermittent red run
- **Sequence**: identify test → read CI log → find real cause (idle-timeout, date, ordering) → fix cause → stats before/after
- **Checks/criteria**: root cause named; not 'retried until green'
- **Known errors**: never increase timeouts as the fix; never disable
- **Tools**: CI logs, FAILURE_REGISTRY.md
- **Output format**: failure registry entry with cause+fix+stats

## 13. perf-measure
- **Purpose**: Performance claims (§27)
- **Entry**: perf-related change
- **Sequence**: choose surface (startup/RAM/size/recompo) → measure on ONE class of environment (host/JVM/emulator/physical) → record raw numbers
- **Checks/criteria**: numbers with method; environments never mixed
- **Known errors**: no estimates presented as measurements
- **Tools**: adb/emulator scripts when available
- **Output format**: raw numbers + environment label

## 14. research-protocol
- **Purpose**: Tool/tech research (§28/§16)
- **Entry**: new tool candidate
- **Sequence**: web_search/fetch → license+RAM+cost check → 15-step protocol → registry entry (TOOL_REGISTRY.json) → try small → adopt/reject with reason
- **Checks/criteria**: registry fields complete (status DISCOVERED…ALREADY_AVAILABLE/REJECTED)
- **Known errors**: no install-everything; no paid tools; no fake versions
- **Tools**: research/acceleration-lab/TOOL_REGISTRY.json
- **Output format**: registry updated with decision

## 15. gradle-ram-guard
- **Purpose**: Run gradle in 2GB sandbox
- **Entry**: need JVM tests locally (rare)
- **Sequence**: env from ~/.cache/dalveter-lab/env-cache.json → gradle-dist/8.9 → gradle_guard2.py with va_min<900 → arena init scripts → --max-workers=1 --no-daemon
- **Checks/criteria**: GUARD_KILLED means RAM limit, not code failure
- **Known errors**: never retry with va_min≥900; heavy runs → CI only
- **Tools**: gradle_guard2.py (/home/user/dalveter-infra/scripts/)
- **Output format**: either tests pass or 'local impossible → CI' recorded

## 16. report-discipline
- **Purpose**: 30-minute status reports (§33)
- **Entry**: elapsed active work
- **Sequence**: facts vs plans separated; 10-point state check each cycle; errors recorded in Errors section
- **Checks/criteria**: report cites SHAs/counts; plans labeled as plans
- **Known errors**: no invented %; no 'done' without evidence
- **Tools**: session memory format
- **Output format**: report delivered

## 17. save-protocol
- **Purpose**: Persist state (§32)
- **Entry**: end of cycle
- **Sequence**: commit+push research/docs → update AGENTS.md/LATEST_CHECKPOINT/queues/registries → receipt check
- **Checks/criteria**: everything committed has receipt; no secrets; no large caches in git
- **Known errors**: no sole copies in Arena; no deleted archives
- **Tools**: git push ssh://...
- **Output format**: remote HEAD == local; receipt green

## 18. release-readiness
- **Purpose**: RuStore readiness (§18)
- **Entry**: module status change
- **Sequence**: fill matrix row with VERIFIED-type evidence (JVM/Robolectric/visual/host/emulator/physical/offline/security) → never %
- **Checks/criteria**: status matches evidence type; NOT_RUN stays NOT_RUN
- **Known errors**: no VERIFIED from JVM alone
- **Tools**: research/DALVETER_RELEASE_READINESS_MATRIX.md
- **Output format**: matrix updated with evidence SHA

## 19. outdoor-scenarios
- **Purpose**: Real outdoor flows (§23)
- **Entry**: feature touching field use
- **Sequence**: walk Matrix scenario: brief→gear→resources→diary→analysis with real data shapes
- **Checks/criteria**: no fake buttons/data; mushroom advice labeled non-guarantee
- **Known errors**: no invented data
- **Tools**: existing scenario tests
- **Output format**: scenario evidence

## 20. backup-restore-receipts
- **Purpose**: Backup/restore evidence (§17 backup)
- **Entry**: backup/restore code change
- **Sequence**: receipt tests (gear/planner/section/live-readback) → interrupted-restore cases → write evidence report
- **Checks/criteria**: write receipts verified before/after; cancellation honored
- **Known errors**: no partial-restore silent success
- **Tools**: BackupArchiveTest (101 tests), Restore* verifiers
- **Output format**: evidence report + tests green

## AGENTS.md mapping
- Cards 01-03 → AGENTS.md §Integration/CI (existing rules reinforced, not replaced).
- Cards 04, 12 → §Visual/Flaky; 05-06 → §Context; 07 → §Security; 08 → §NativeAI; 14 → §Build.
- Cards 09-11, 19-20 → feature sections (Maps/Weather/Design/Outdoor).
- Standing rule: чужие инструкции (skill files from other repos) are NOT executed — only ideas recorded here (§9).
