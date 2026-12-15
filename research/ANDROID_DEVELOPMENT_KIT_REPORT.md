# Android Development Kit — source integration, 2026-12-15

Baseline: ae3092311bd6b09980786f9449dc2a72a2325217, existing draft PR #2. Added to the existing registry, not a second lab. 134 total sources, 19 verified revision/root-license pins. Six priority repositories were checked at exact commits; results below. No APK/AAB, external agent execution, new dependencies or app source changes.

- android/android-cli-plugin: revision_and_root_license_verified (Apache-2.0)
- android/skills: revision_and_root_license_verified (Apache-2.0)
- obra/superpowers: revision_and_root_license_verified (MIT)
- GuillemRoca/agent-skills-android: revision_and_root_license_verified (MIT)
- ashtanko/compose-android-template: revision_and_root_license_verified (MIT)
- android/architecture-templates: revision_and_root_license_verified (Apache-2.0)

Remaining candidates were catalogued, not verified or installed. Code on the Go metadata reports GPL-3.0; use as an external IDE only, not as embedded code. The Compose template metadata reports MIT, not Apache-2.0; the root license is the authority for the pinned revision. Official Android CLI plugin contains skills, not the Android CLI binary. The template is for greenfield projects; do not run its generator on DALVETER. No Firebase, paid models, auto-billing, or DroidBridge. Context Mode and OpenCode retain their earlier smoke-test status; no new model invocation. Workflow execution and Android/runtime validation not performed in this change. See ANDROID_DEVELOPMENT_KIT.md for operational gates.
