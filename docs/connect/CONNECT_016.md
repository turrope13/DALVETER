# CONNECT 016 — activity analytics (076–080)

- Selected GPX analysis: raw and assessed distance/time, low-speed and moving time, observed movement share, weighted average and peak interval speed, estimated stop count/duration, excluded-interval counts and interval coverage. Source GPX unchanged.
- Default heuristics: >120-second gap or >70 km/h edge excluded; missing/non-increasing timestamps excluded; speed >=1.5 km/h classified as moving; contiguous lower-speed runs of >=60 seconds are probable stops. Segment boundaries and invalid edges break runs. Not verified animal behavior. GPS jitter, sparse sampling, and transport affect results. Coverage measures valid edges, not wall-clock coverage. Overlapping tracks may count twice; files are not synchronized for comparison.
- Compare another GPX of same or another dog; signed A−B differences only for available data. Analysis on Dispatchers.Default; loading on IO; cancellation checks per edge.
- Explicit Storage Access Framework TXT export without names, coordinates, GPS timestamps, paths or hardware IDs; destination controlled by user.
- Synthetic JVM tests; Android SDK and hardware unavailable. Verify Android compilation, file-picker lifecycle, profile changes, large GPX rendering, denied write, export cancellation and physical GPS behavior before release. No change to live Garmin/Traccar protocols or map renderer.
