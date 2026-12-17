# PixelCopy validation: read-only Gradle task graph diagnosis

This is a distinct dry-run evidence task, not a restart or change to #206. Exact checkout parent `704c53c54d4b5069e19b7aab90de4c8905c05a91`, same runner-only Android instrumentation/source-set overlay and original two Gradle targets and exact flags. One standard free Ubuntu24.04 host; no system image installation, emulator or device, actual task execution/build/package, fixture/map/model, app endpoint, artifact or production/main changes. Compare the resulting intended task graph against the legacy pattern and report exact allowlisted IDs only. A graph diagnosis grants **no** permission to relax or execute any task.

PENDING. #206's original graph was not retained, so a reproducible match here diagnoses the same checkout/runner configuration without claiming to recover the private original artifact.
