# CONNECT 018 — cycles 086–090

- 086: collapse backup and diagnostic sections; clear backup password when collapsing; profile search by name/model/family with 8 results per page. Selection is unchanged by filtering.
- 087: memoize offline dog positions/trails by their inputs; Mapsforge trail layers are updated independently of point overlays. No changes to online map payload.
- 088: indexed playback uses cumulative segment ends and binary search instead of allocating one frame object per point. Preview computes bounds over the complete track, samples up to 2,000 points, does not bridge source segments or projection seams, and renders the current exact playback point. Original GPX and statistics remain complete. Short segments/extrema may be absent from sampled geometry; the preview explicitly reports its reduced resolution.
- 089: searchable profile selection, persistent page/filter, selected profile remains visible in summary.
- 090: horizontal scrolling for chip/action rows on narrow screens; preview and summary statistics computed off the UI thread.

Verification: JVM tests exercise 100,000-point playback and preview, segment isolation, cancellation, projection seams, search and existing regressions. Android/Mapsforge runtime, layout on real devices, energy consumption, Garmin hardware and Connect IQ compilation remain unverified. No new dependencies or fees. Group configuration layout remains unpaginated; no claim of measured speedup.
