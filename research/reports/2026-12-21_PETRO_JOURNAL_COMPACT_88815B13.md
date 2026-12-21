# ТЗ‑07 — minimal-width completed outing warning

Exact isolated candidate 88815b13540d158ea098f152e603e001f5f13c5d / tree bc7318048307fe02abe38b7f089d0d70d901d0ec. Earlier 338fccbd stopped at Kotlin type error; the corrected diagnostic test passes a lambda for the semantic label and preserves the actual checks. No change to production in that correction.

Fresh local Gradle 8.9/JDK17/SDK35, offline dependency resolution, packaging guard, only `:app:testDebugUnitTest --tests ru.dikora.app.ui.JournalCompletedEditCompactUiTest.compactInvalidIntervalWarningIsFullyVisibleAndSaveStaysDisabled`, --rerun, 5m33s, exit 0. 1/1 PASS, no error/skip. Fresh XML SHA-256 `4bb10e127f22be873fc7e25046418ab424f18a4a072e9148f1f1c8ff358e9190`.

Robolectric API 34 at 320 dp and measured 200% font: after selecting a day after the stored end, warning wraps, is not clipped and does not overlap Save. Save was disabled; one attempt to tap it produced zero submissions. This test is intentionally separate from compact editor long-draft/equality test (not selected), real full editor navigation, Android physical/TalkBack, and the isolated legacy open-slot regression. Local host OS egress isolation not attested. Whole ТЗ‑07 not accepted.
