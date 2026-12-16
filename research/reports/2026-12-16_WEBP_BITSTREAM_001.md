# WEBP-BITSTREAM-001 — 2026-12-16

Base 690cf6c on development/native-input-safety-20261216. VP8X canvas size was checked, but a simple VP8 or VP8L chunk was accepted after four arbitrary bytes. The probe now requires a keyframe start code or a VP8L signature, reads the 14-bit frame size, and rejects a truncated header, a non-keyframe, or a frame whose pixel count exceeds the existing 100 million limit. Existing VP8X, animation and chunk-order rules are unchanged. One new JUnit method; older WebP fixtures now use a 2×2 keyframe header. Local Detekt 1.23.8 is 14003/14037 with no rule increase.

The new test was not executed here: this environment has no Android SDK. GitHub Actions on this commit is the test run. minSdk is unchanged. main is unchanged.
