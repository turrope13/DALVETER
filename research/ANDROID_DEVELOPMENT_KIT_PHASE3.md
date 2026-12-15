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

## First experiment: FAIL
Run 49620489028 passed syntax, then rejected the key because the initial fingerprint was obsolete. Google explicitly lists EB4C1BFD4F042F6DDDCCEC917721F63BD38B4796 as active primary and 4CCA1EAF950CEE4AB83976DCA040830F7FAC5991 as obsolete. Corrected the pin and isolated APT configuration from system hooks. Signature checks remain mandatory. No CLI executed in the first run.

## Repeat experiment: PASS
Run 49620627750 (job 152814604194) verified the signed amd64 package version 1.1.17205650, SHA-256 393800a0d3ad1d1620bc7a3a8396a42df35cb8061c89aec6105f71934f28183c, and executed version/help successfully. No APK or device operation. This proves temporary Linux x86_64 use, not installation in Termux or agent integration.
