# DALVETER GitHub Super Lab — installation plan

Status: staged, not installed external GitHub Apps; source imports not executed. No APK builds.

| Tool | Integration | Status |
|---|---|---|
| GitHub Actions | manual-only workflow included | configured, not run |
| Local Lab | existing scripts/lab/run.py | present in checkpoint, not run here |
| GitHub Projects / Issues | native UI | planned |
| OpenCode | https://opencode.ai/docs/github/ | needs verified model quota and App authorization |
| Context Mode | https://github.com/mksglu/context-mode | configure inside agent runner after inspecting current upstream instructions |
| gh-aw | https://github.com/github/gh-aw | needs engine authorization, sandbox and safe outputs |
| Gemini CLI | https://github.com/google-github-actions/run-gemini-cli | needs authorized free quota |
| Codex action / OpenHands | upstream docs | optional, no paid API |
| Detekt / ktlint / Spotless / Konsist / Kover | Gradle plugins | inspect existing versions first; do not apply mutually overlapping formatters blindly |
| Reviewdog | workflow | optional read-only checks then PR annotations |
| Semgrep / Gitleaks / OSV / Trivy | CLI pinned releases | validate exact versions and license before enabling |
| actionlint / Zizmor / REUSE / Scorecard | CLI or action | validate pinned versions before enabling |
| CodeQL | native security feature | verify eligibility, configure no APK build |
| Renovate / Dependabot | one updater only | verify current dependency config; no autonomous merge |
| Gradle Actions / Android SDK | runner setup | audit wrapper and SDK before use |
| Release Please / Fastlane / emulator / Maestro / MobSF / LeakCanary / Paparazzi / Roborazzi | later quality/release stages | no packaging until authorized |

## Activation sequence
- Complete the verified source import and reconcile this staging branch with its final commit.
- Verify existing workflow files and remove or disable automatic packaging paths before merging. Existing Gradle guard: gradle/verify-no-packaging.init.gradle.
- Run manual local source checks, then enable limited source-only CI. Never run assemble, bundle, install, connected Android tests, or packaging-related tasks before release authorization.
- Use least privilege, SHA-pinned actions, bounded job time and no untrusted pull_request_target execution. No auto-merge, no schedule until cost checks.
- Install external Apps only for DALVETER, no account-wide scopes, no paid plans or automatic billing. Do not put tokens in repo.
- Context Mode is not a free model; measure actual context savings and never claim unlimited quotas.
