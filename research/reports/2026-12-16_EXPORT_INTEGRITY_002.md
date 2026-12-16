# EXPORT-INTEGRITY-002 — 2026-12-16

Base e5a8e1c31a38d09ac16a1478b5d3e98020102517 on development/export-integrity-20261216 (PR #19). A separate branch could not be created: GitHub integration returned 403 on git ref creation. This commit stays on the existing candidate branch. main is unchanged.

## WebP container
The PNG probe already requires IHDR first. The WebP probe accepted VP8X after an image chunk and accepted more than one VP8X. The RIFF WebP container requires the extended header, when present, to be the first chunk. Reject a late or repeated VP8X before reading it as a valid static image. Keep the existing rejection of animation flag 0x02 and of ANIM/ANMF. Odd-length padding for VP8X is consumed in that same branch. A lone VP8 chunk and a leading VP8X followed by exactly one VP8 or VP8L chunk remain accepted at the structural probe. This is container integrity, not bitstream authenticity and not a successful export. Android decoding, SHA-256 and the 16 MiB bound are unchanged.

## Verification
Added DikoraExportTest.webpProbeRequiresSingleLeadingExtendedHeader. It was not executed here: this session has no Android SDK, Robolectric run or Detekt. Parent evidence remains the PR #19 note: Android 1258/1259 PASS, emulator 18/18 PASS, host 9/9 PASS, Detekt FAIL 14042/14037, all on the parent SHA, not on this commit. No new dependency, network call, paid resource, Figma asset or publication.
