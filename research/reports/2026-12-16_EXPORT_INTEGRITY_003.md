# EXPORT-INTEGRITY-003 — 2026-12-16

JPEG export previously accepted any file that began with a four-byte SOI prefix. A truncated scan or bytes after the end-of-image marker could be copied into the archive. The probe now walks JPEG markers, requires one completed scan and an end marker at the last byte, and still rejects a short or nested marker. A real encoder JPEG must still probe as JPEG. One new JUnit method. Local Detekt 1.23.8 stays 13989/14037 with no rule increase.

The new test was not executed here: this environment has no Android SDK. GitHub Actions on this commit is the test run. minSdk is unchanged. main is unchanged.
