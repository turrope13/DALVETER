# Detekt setup
Selected CLI version 1.23.8, built against Kotlin 2.0.21, which matches the imported Gradle version catalog. CLI mode avoids Android Gradle packaging and does not alter the application. This is syntax/static analysis without configured Android classpath, not full type-resolved analysis.
Official compatibility: https://detekt.dev/docs/introduction/compatibility/
CLI: https://detekt.dev/docs/1.23.8/gettingstarted/cli/
Release: https://github.com/detekt/detekt/releases/tag/v1.23.8
The release API returned a null digest for the CLI jar. The manually triggered workflow therefore requires an independently verified SHA-256, checks it before execution and fails closed. No release digest guessed, no CLI download or execution confirmed. Before activation verify source directories and JDK on the final import, and review findings before applying a baseline. Do not automatically suppress findings. No APK or AAB.
