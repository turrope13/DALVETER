# Arena synthetic map comparator: archived evidence, not an Android acceptance gate

Files were supplied by the repository owner and archived byte-for-byte, verified by independently computing SHA-256. Arena reports Python exit 0 and 8/8 on deterministic synthetic fixtures. The attached JSON has 8 expected/actual matches. Dot did not run this Python source or a new on-device test for this record.

- `map_frame_algorithm_test.py.txt`: `e902ce2450bd2c0fc5329b45bdac30245609f8bbd526381809218ec0b186390a`
- `results.json`: `03c825e3213c5acb58bc0620f8dd4035e51a4099acf2fe98037e043708b13799`

The positive fixture uses inverse sampling of already rasterized input while the comparator uses forward splatting. That checks the comparator, not Mapsforge rerasterization. Exact pixel equality rejects a one-pixel shift and boundary-only rerasterization (196 and 764 mismatches) with the same inconclusive transform status, distinct from stale 1x, blank, clipping or resized viewport. Retain test as a synthetic control. Do not copy the acceptance threshold to the live renderer or characterize an inconclusive output as a product defect. The last visible-area guard is unreachable after validating equal view rectangles and visible rectangles equal to their own views; a future Android oracle should independently distinguish layout/viewport change and clipping.

For live validation, check direct renderer zoom and center on stable paired captures, calculate projection from known geometry in advance, measure actual view bounds and global visible rectangle, and use stable feature interiors to avoid edge antialias dependence. Test scale and cold offline restart separately. No production code, existing workflows, integration PR or main changes in this archive.
