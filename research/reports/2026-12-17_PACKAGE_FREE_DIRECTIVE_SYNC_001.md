# DALVETER — package-free directive sync

Source/CI baseline: candidate #234, documentation head `51bbe131b19a0bacee4ef0648a4fa5c057296cd3`; last application CI at `7ae682455374eea96d821dfdee1c0e069393ba19` ([50023378232](https://github.com/turrope13/DALVETER/actions/runs/50023378232)). This change replaces historical grants in AGENTS.md and the cross-chat policy. Manual and historical package jobs remain out of scope, not authorized to run.

- PASS (read-only): inspected trigger sections for all 32 workflows at the candidate documentation head. Historical APK-producing jobs are restricted to named historical push branches or manual dispatch; this dedicated documentation branch `validation/source-only-directive-20261217` matches none. Both pull-request triggers target main, unlike this draft. The exact current main tree has no .github/workflows directory.
- NOT_RUN: product regression, emulator, handset, package, signing and publishing. No workflow is modified or manually dispatched by this change; historical product tests are cited for their original SHA only.
- Application source, schema, configuration and user data remain unchanged. No API credits or paid runners used. Rollback: leave the documentation draft unmerged or revert the documentation commit on its own branch.
- Next gate: confirm effective Android component protection in the merged manifest evidence without building a package. Physical testing remains separate.
