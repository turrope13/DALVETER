# DALVETER work queue
Updated 2026-12-20. Source baseline: a28df30e785680366023fd6aee92583c6b74b0ef for the recorded full JVM/Lint and targeted repeats; integration documentation may have a newer head. See [LATEST_CHECKPOINT.md](LATEST_CHECKPOINT.md) and [PETRO_MULTI_AGENT_PROTOCOL.md](PETRO_MULTI_AGENT_PROTOCOL.md).

| Priority | Track | Work and acceptance | Current gate |
|---|---|---|---|
| 1 | Maps + environment | Execute the unchanged diagnostic at d955c7f34f3ab13eed70a466cac9f8dd064603ad. Record both touch/visibility outcomes at the same viewport and exact evidence for any timeout. Distinguish toolchain/preflight failure from a failed assertion. | Test is durable; no verified runner. Local cloud resets lost generated resources; workflow draft not approved to run. No repeated blind reprovisioning. |
| 2 | Weather | Recover the byte-verified 2dc9fb35… freshness candidate from its saved project checkpoint; run synthetic MET test-only RED, then seven-case GREEN, with independent review. Old weather-matrix timing failure is separate. | Source candidate saved; runtime NOT RUN. No remote MET request or release-default change. |
| 3 | GPS / Field | Review treatment of missing permission, weak/old location and state labels on the frozen source; propose one targeted regression only with exact evidence. | Read-only lane assigned. No device claim. |
| 4 | Offline encyclopedia | Check Cyrillic search, back/empty state and accessibility on the frozen source; identify one targeted regression if current tests do not cover it. | Read-only lane assigned. No content/medical claims or device claim. |
| 5 | Maps data | Reuse the previously verified Kaliningrad SAF input; certify first real offline rendered pixels and attribution, not merely import, readiness labels or hash. | Queued after map UI, viable no-cost Android runner and distribution gates. |
| 6 | Design Ultra Lab | Verify real-device/IME and 200% behavior before proposing merge of the separate Home branch; continue vector/icon work without duplicating the first six assets. | Prototype, source and Robolectric evidence are saved; physical acceptance open. |
| 7 | Local AI and data safety | Record actual GGUF download/inference and persistence on the same permitted compatible Android build; validate restore only in disposable synthetic fixtures and never lift the default guard on partial proof. | GGUF absent in full JVM; physical and restore write acceptance not verified. |
| 8 | Release / integration | Rerun appropriate targeted and full gates on any changed source, then device/permission/upgrade checks, store metadata/privacy/attribution, owner-only signing and publishing. | No release package, no publication readiness claim. |

## Work in progress and slot reuse
Use 4–6 native subagents when independent deliverables, resources and quota justify it. Reduce automatically when runner access/quota is constrained or work would collide; never enforce a permanent two-agent cap or start agents just to fill slots. The ceiling remains six active children with Petro in the seventh position. Keep one heavy Android/Gradle runner at a time even when other lanes are active. Petro coordinates architecture, branch integration, builds and quality decisions. Every candidate has one code owner; Architect and Auditor remain independent for major tasks.

The six logical assignments are dynamic:
1. Maps, GPS and navigation.
2. Interface modernization, UX and Compose — continues in parallel with feature validation.
3. Original graphics, image creation, icons, design system and visual assets — separate from the Compose owner and continues during runner work.
4. Local AI, weather and external data sources.
5. Encyclopedia, app functionality and open-source research.
6. Independent verification, testing, defensive security and performance.

When an agent finishes or a blocker changes, review first; assign the next unblocked priority with exact inputs and a distinct owner. Save confirmed changes and outputs; never label inactivity as background execution. Each report across these directions includes the active agent count with tasks/results, free slots and reasons any are idle, interface progress, new graphics count with explicit validation levels (source/render/Android/device), and exact links to changes and available mockups or real screenshots (clearly distinguished).

Early exit rules: zero financial spend, no separate Work/Codex tasks, no paid API or tool, no Figma or DroidBridge, no nested agents, no untested merge. Use verified GPT‑6.2 Astra Ultra, Max only if allowed fallback needed; return to GPT‑6.3 Astra only after the existing monitor proves a real launch. Dot and separate Work/Codex limits must not be conflated.

## Активный выпуск: P0 Android cloud recovery

[Протокол P0](reports/2026-12-20_PETRO_P0_COMPLETE_RECOVERY.md) имеет приоритет над прежним порядком. Сначала официальный кэш AGP/Robolectric и точный `d955c7f`; два селектора карты отдельно от остальных тестов. Затем, без параллельных тяжёлых Gradle-процессов, GPS после аудита, погода, UI, энциклопедия, ИИ и резервное копирование; полный JVM/Lint и все доступные независимые проверки. Native/Qwen, эмулятор и APK имеют отдельные критерии. Существующий workflow не изменять вслепую; разовая бесплатная проверка только после локальной валидации и независимого аудита, без main/публикации.

## P0 mirror evidence · 20.12.2026
[Mirror recovery receipt](reports/2026-12-20_PETRO_P0_MAVEN_MIRROR.md). Cloud verified official mirror bytes for SDK 27/34/35; 26 timeout. Exact hosted pinned 34/35 verification and first-failure sanitized AGP diagnostic: [50630555260](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50630555260). Broad Gradle mirror bootstrap remains separate and is not authorized by binary checks. 238 host Kotlin and 19 synthetic tool tests do not unblock Android. If an exact real map XML is absent, do not claim application/regression readiness. Never publish SDK binaries, use paid resources or alter main.

## Active rotation policy · 17:04 MSK

[Resource rule](PETRO_ZERO_WORK_CODEX.md) supersedes historical dispatch notes. Queue below is **18 distinct tasks** (three per role), tracked independently of model agent capacity. Root continues first available safe deterministic work. No usage-trial agents, no auto-spawn trigger. A new task moves READY → ACTIVE → REVIEW → VERIFIED, or WAIT with a concrete unblock condition; completed facts move to [completed](PETRO_COMPLETED_TASKS.md).

| ID | Priority | Owner slot | State | Next action and acceptance |
|---|---|---|---|---|
| A1 | P0 | Architecture | WAIT | Isolated clean-worktree replay of trusted Gradle dependency inputs; exact offline report and uncached source identity. Requires verified or independently scoped mirror inputs; no cache export yet. |
| A2 | P1 | Architecture | READY | Inventory ownership of repository, GPS and screen-state lifecycles; preserve cancellation/stale state boundaries and add scoped tests before changing public APIs. |
| A3 | P2 | Architecture | READY | Measure startup and local database event costs against existing instrumentation. Do not optimize from prevalence guesses. |
| D1 | P2 | Design | WAIT | Validate map-source selection and onboarding down to 320 dp/200%; first require working input harness. |
| D2 | P2 | Design | READY | Audit existing home layout and theme contrast; preserve the primary action and urgent warnings, no accessibility regression. |
| D3 | P2 | Design | READY | Identify icons to migrate from prototypes only after licensing and Android contrast/readability validation. |
| M1 | P1 | Maps | ACTIVE | Review and execute only the scoped four-case original+pointer test and print safe exact XML receipt; known original red stays red until proven otherwise. |
| M2 | P1 | Maps | WAIT | Based on M1, distinguish fixture hit testing from UI on Android physical/verified virtual device; root delivery and source callback evidence. |
| M3 | P1 | Maps | WAIT | After M2, audit offline search and fix GPS v3 provenance before acceptance; no patch without cancellation and manual-coordinate regressions. |
| I1 | P1 | Intelligence | READY | Review local Qwen measured stage receipt separately from model install; kotlin fixture correctness first. |
| I2 | P1 | Intelligence | WAIT | On compatible approved Android, validate downloaded model SHA and one real local answer; never count guide fallback. |
| I3 | P2 | Intelligence | READY | Prove local encyclopedia Cyrillic search and correct offline-filter behavior without network consent. |
| F1 | P1 | Features | READY | Weather freshness, stale cache and seven scoped cases; no fabricated forecasts. |
| F2 | P0 | Features | READY | Synthetic storage wrong-version/restore interruption tests; no personal records and full restore still gated. |
| F3 | P2 | Features | READY | Check diary/gear date and unit conversions, recovering controlled drafts and accessibility. |
| Q1 | P0 | Quality | ACTIVE | Independently validate the new safe JUnit receipt in a guarded controller, then run one scoped companion experiment. |
| Q2 | P1 | Quality | WAIT | After targeted map adjudication, execute JUnit/Lint on exact candidate, record full vs selected cases and machine logs separately. |
| Q3 | P2 | Quality | READY | Validate archive bootstrap in clean supported host with pinned official input, ensure it never overwrites existing toolchains. |

Do not run two workers on the same files or concurrently run heavy Gradle on a constrained single executor. A spare slot alone is not authorization or a reason to run a task.

**Current deterministic run:** [50635402936](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50635402936), controller `6c5382f17f63445a2b801917f8767986f59c4455`, independently gated by Actionlint 1.7.11, YAML policy assertions, 9/9 Bash syntax blocks, seven embedded Python sections and tested receipt logic. This is automatic verification, not a model-agent code review. No more workflows until actual result. 10 ready, 6 waiting on evidence, 2 work items share this one active run; six model slots gated, zero model agents dispatched.
