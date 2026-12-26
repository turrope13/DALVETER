# Detekt setup — cycle 009

Detekt CLI 1.23.8 is selected for Kotlin 2.0.21. It runs independently of Android Gradle and performs static analysis without Android type-resolution classpath.

- Official CLI docs: https://detekt.dev/docs/1.23.8/gettingstarted/cli/
- Release: https://github.com/detekt/detekt/releases/tag/v1.23.8
- Independently published digest: https://github.com/Homebrew/homebrew-core/blob/main/Formula/d/detekt.rb
- Formula blob SHA: 4b8835bd8341e118fdb12125117a5e51c7a467c9
- Exact JAR SHA-256: 2ce2ff952e150baf28a29cda70a363b0340b3e81a55f43e51ec5edffc3d066c1

The old manual hash input was replaced with the verified pinned digest. The workflow downloads and validates the release before executing it, summarizes findings by rule and propagates the analyzer exit code. No automatic baseline or corrections. No APK/AAB. Automatic runs are scoped to the Super Lab branch.

Rules live in `config/detekt/detekt.yml`. It is the Detekt 1.23.8 default set. `MaxLineLength` and `MagicNumber` are off, because they counted formatting and constants rather than defects. `FunctionNaming` allows a leading capital so Compose functions are not flagged. The historical budget in `research/detekt-budget.json` still records the old default-run counts; a drop in those two rules is expected and is not a suppression.
