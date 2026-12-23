# INTEGRATION REPORT (ЭТАП010 §3)

- Generated: 2026-12-23 · candidate HEAD `1a70b0021` · refs analyzed: **1045**
- Classification: OTHER=798, PRODUCT=222, ARCHIVE=15, TECHNICAL=5, ARENA_EXPERIMENT=4, CANDIDATE=1
- Unique (non-equivalent) commits across product branches: **1151** (grouped into 575 distinct patches)
- Queue: 192 branches — P0=64, P1=52, P2=42, P3=34
- Integration verdicts in queue: READY_TO_INTEGRATE=192

## Top integration candidates

| Prio | Branch | Unique | Files | Verdict | Sample subjects |
|---|---|---|---|---|---|
| P0 | `development/release-roadmap-20261216` | 47 | 132 | READY_TO_INTEGRATE | Isolate PNG validation and simplify BMP bounds without weakening check; Consolidate image parser primitives and activate unified validation ga |
| P0 | `development/release-lint-20261216` | 44 | 136 | READY_TO_INTEGRATE | Integrate five Grok image hardening patches with map track and fix JPE; Fix JPEG regression fixture and isolate BMP header validation |
| P0 | `development/route-navigation-worker-20261216` | 44 | 140 | READY_TO_INTEGRATE | Integrate five Grok image hardening patches with map track and fix JPE; Fix JPEG regression fixture and isolate BMP header validation |
| P0 | `development/release-data-gates-20261216` | 42 | 142 | READY_TO_INTEGRATE | Add cooperative cancellation to reviewed GPX export; Propagate screen coroutine cancellation to GPX export |
| P0 | `development/field-readiness-integration-20261216` | 39 | 152 | READY_TO_INTEGRATE | Harden route geometry snapshots and area cancellation; Reject insufficient map import budget before I/O and honor cancellatio |
| P0 | `development/weather-diary-identity-20261216` | 35 | 163 | READY_TO_INTEGRATE | Stream JPEG structural verification and require actual EOF; Validate photo structure and decode from the same bounded snapshot |
| P0 | `development/safety-delivery-20261216` | 34 | 169 | READY_TO_INTEGRATE | Require a finished JPEG scan before export; Stream JPEG structural verification and require actual EOF |
| P0 | `development/webp-canvas-match-20261216` | 34 | 171 | READY_TO_INTEGRATE | Require a finished JPEG scan before export; Stream JPEG structural verification and require actual EOF |
| P0 | `development/webp-bitstream-20261216` | 33 | 169 | READY_TO_INTEGRATE | Keep the track deletion result visible; Require a finished JPEG scan before export |
| P0 | `development/native-input-safety-20261216` | 32 | 164 | READY_TO_INTEGRATE | Record the Detekt budget pass; Keep the track deletion result visible |
| P0 | `development/planner-input-security-20261216` | 29 | 180 | READY_TO_INTEGRATE | Reject a late or repeated WebP VP8X header; Record CI evidence for the WebP header candidate |
| P0 | `development/unified-grok-chatgpt-20261216` | 27 | 192 | READY_TO_INTEGRATE | Harden AI model I/O, storage diagnostics and offline regression covera; Verify PNG chunk integrity and honor cancellation throughout photo exp |
| P0 | `development/gpx-ui-cancel-20261216` | 19 | 144 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |
| P0 | `development/gpx-cancel-20261216` | 18 | 139 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |
| P0 | `development/gps-track-batch-20261216` | 17 | 133 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |
| P0 | `development/map-import-batch-20261216` | 16 | 127 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |
| P0 | `development/heif-still-20261216` | 16 | 118 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |
| P0 | `development/jpeg-sof-20261216` | 15 | 117 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |
| P0 | `development/webp-canvas-20261216` | 15 | 117 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |
| P0 | `development/png-ihdr-20261216` | 15 | 117 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |
| P0 | `development/map-geometry-batch-20261216` | 15 | 120 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |
| P0 | `development/bmp-header-20261216` | 15 | 117 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |
| P0 | `development/dot-restore-primary-readback-sources-20261217` | 14 | 29 | READY_TO_INTEGRATE | test(backup): reproduce false GEAR restore counts on rejected writes; fix(backup): count GEAR restore only after confirmed persistence |
| P0 | `development/restore-cancel-batch-20261216` | 14 | 111 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |
| P0 | `development/data-safety-batch-20261216` | 13 | 101 | READY_TO_INTEGRATE | Extend offline knowledge UI smoke and detect app crash/ANR events; Require process-local verified model file identity before digest cache |

## Files
- `BRANCH_INDEX.json` — all refs with merge-base/cherry verdicts
- `UNIQUE_PATCHES.json` — distinct unique patches (sha → branches/subjects)
- `INTEGRATION_QUEUE.json` — prioritized work queue (P0 security … P3 polish)

Method: `git for-each-ref` + `git merge-base` + `git cherry` (patch-id equivalence) + `git diff-tree`. No checkouts, no history rewriting. Technical/archive refs are classified, not deep-analyzed.
