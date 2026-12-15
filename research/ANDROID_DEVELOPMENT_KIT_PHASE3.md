# Android Development Kit — phase 3, signed CLI experiment (2026-12-15)

Baseline: b966ebeed71da79da31578c73af7e6588fc83382. Official release notes list Android CLI 1.1.17205650 (December 2026). Official download documentation supplies a Google Debian repository and the Google Linux signing-key endpoint; the Linux signing-key fingerprint is published independently on Google's Linux repository page. The overview documents the --no-metrics switch.

Sources:
- https://developer.android.com/tools/agents/android-cli/release-notes
- https://developer.android.com/tools/agents/android-cli/download
- https://developer.android.com/tools/agents/android-cli
- https://www.google.com/linuxrepositories/

New probe uses a temporary APT state, scoped signed-by keyring, strict authentication, exact release selection, package metadata validation and recorded archive SHA-256. It extracts the signed package without system installation or maintainer scripts. It invokes only version and help in a temporary empty working directory and clean environment, with metrics disabled. It does not claim network sandboxing. If the exact release, signature or binary is unavailable, the job fails; no unsigned or moving-version fallback.

A new bounded workflow runs only on its own files in the Super Lab branch or manual dispatch. No automatic APK/AAB, emulator, device, model, SDK installation or paid service. External plugins still require separate verification. The live result is pending until CI provides evidence.

Previous phase: research integrity job 152812163225 and Python safety lint run 49619941008 succeeded. Kotlin-style failure from run 49619010098 remains open.
