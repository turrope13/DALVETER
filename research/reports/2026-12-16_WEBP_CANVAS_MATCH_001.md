# WEBP-CANVAS-MATCH-001 — 2026-12-16

Base e8e3e91 on development/webp-bitstream-20261216. A VP8X canvas and the following VP8 or VP8L frame were checked separately, so a 4×2 canvas could wrap a 2×2 frame. The probe now rejects that mismatch. A canvas that already matches the frame is still accepted. One new JUnit method. The older extended-header fixture now declares a 2×2 canvas. Local Detekt 1.23.8 is 14005/14037 with no rule increase.

The new test was not executed here: this environment has no Android SDK. GitHub Actions on this commit is the test run. minSdk is unchanged. main is unchanged.
