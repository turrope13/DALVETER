# Super Lab cycle 005 — verified GitHub execution
## Actual CI evidence
- Source quality run: https://github.com/turrope13/DALVETER/actions/runs/49561328053 at b53b8bb355dcd35480e6e6b64f7b35b211bab117. Overall failure; all three external installers and SHA-256 verification succeeded.
- Provenance PASS: 24 archived files, 0 issues.
- Zizmor 1.16.3 PASS: five workflows audited, no reported findings, 9 suppressed by default. Not an assurance of full security.
- ShellCheck 0.11.0 installed and ran; FAIL: 9 warnings (3 unused variables, 5 CDPATH assignment warnings, 1 POSIX sh pipefail warning). Affected files: scripts/check-native-16k.sh, scripts/foundation/{multi_branch_plan,regression_baseline,run_audit,verify_complete_tree,verify_manifest_files}.sh, scripts/qa/webp-resource-audit.sh (7 files).
- ktlint 1.7.1 installed and ran; FAIL: summary 81,393 findings across 50 rules, mainly formatting. Do not confuse with runtime bugs or auto-format entire partial import. Review Android code style and do controlled batches after import.
- Dependency advisory run: https://github.com/turrope13/DALVETER/actions/runs/49561573792 at 406cbfe69be385c82dc9f9808f6844fb55b3005e. PASS: 4 parser tests and query of 14 explicitly versioned direct Maven dependencies, no returned advisories. 9 BOM-managed aliases unresolved. No transitive, plugin or native dependency coverage.
- Parser tests also ran locally in Python 3.13.5 (4/4). Local git blob hashes match repository versions: 905259a354dd8aa16d7e147ea112551d7c6046ec and 6a1d6b6d0f734977fac14cdaa002750aa72d98ff.
## Constraints
Standard GitHub hosted runners only, no paid model, no APK/AAB. Workflow runs are restricted to Super Lab branch. Each external CLI is installed for its job, not persistently on GitHub. Source import still partial at inspection (914a3f538495d701c32c62b756e83cc132356545). No app code changed. The old checkout action emits a Node 20 deprecation warning; audit and update its pinned release in a later change. Agent Apps require platform authorization; no bypass. 
