# Map input and contrast · 2026-12-20

## V8 observed
[CI 50635402936](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50635402936) at source `ed784c6ff2164fb2b71a389e2204cfd53e230801`: both Default cases failed, both Native passed; 0 skipped. The root saw one in-bounds press and release in both Initial and Final. Default timeout: no keyed list item or editable field; explicit semantic click (diagnostic only) entered the open state. Native touch reached visible panel. No direct delivery, physical Android result, or cause established.

## V9 experiment
[Source](https://github.com/turrope13/DALVETER/commit/4285310500b5206a4ef6425d97d86a95969203bf) adds an opt-in target observer to the search IconButton, tracking Initial/Main/Final delivery and consumption, both sibling actions, actual onClick and false→true state, plus resulting key/field. No original test or prior observer changed. Timeout diagnostic does not mask assertions; semantic control runs after recording touch state and is reported as a distinct phase. Because the observation modifier participates in hit testing, compare results with the two byte-identical ordinary controls. No production fix or merge. [One guarded CI job](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50636936465), controller `143bee962533fa4ebb39bc9540c1df19571ee59c`. Local validation: Bash 9/9, Python AST 8, six scalar parser checks, SHA-pinned Actionlint 1.7.11 PASS. Android result V9 pending at save time. Adb/emulator and KVM not available in the attached workspace; emulator comparison outstanding.

## D2 contrast (static, not screenshot)
Same source base: opaque palette roles, WCAG relative luminance using 4.5:1 normal text and 3:1 for essential non-text control cues. All 22 text-role pairs passed. Below-3 outlineVariant is not a failure where purely decorative. Review its actual use before modifying tokens. No rendering, image, night glare, layout, or font-scale claims.

```text
Light onPrimary/primary: 11.90 PASS
Light onPrimaryContainer/primaryContainer: 9.53 PASS
Light onSecondary/secondary: 9.34 PASS
Light onSecondaryContainer/secondaryContainer: 10.88 PASS
Light onTertiary/tertiary: 6.44 PASS
Light onTertiaryContainer/tertiaryContainer: 12.33 PASS
Light onBackground/background: 14.45 PASS
Light onSurface/surface: 15.38 PASS
Light onSurfaceVariant/surfaceVariant: 4.83 PASS
Light onError/error: 7.03 PASS
Light onErrorContainer/errorContainer: 13.26 PASS
Light outline/surface: 3.78 PASS
Light outlineVariant/surface: 1.86 REVIEW_IF_ESSENTIAL
Dark onPrimary/primary: 7.33 PASS
Dark onPrimaryContainer/primaryContainer: 10.08 PASS
Dark onSecondary/secondary: 7.48 PASS
Dark onSecondaryContainer/secondaryContainer: 8.33 PASS
Dark onTertiary/tertiary: 8.17 PASS
Dark onTertiaryContainer/tertiaryContainer: 7.49 PASS
Dark onBackground/background: 15.79 PASS
Dark onSurface/surface: 13.37 PASS
Dark onSurfaceVariant/surfaceVariant: 6.54 PASS
Dark onError/error: 7.72 PASS
Dark onErrorContainer/errorContainer: 7.24 PASS
Dark outline/surface: 5.05 PASS
Dark outlineVariant/surface: 2.40 REVIEW_IF_ESSENTIAL
toolbar search icon 11.90
```

## V9 observed (17:37 MSK follow-up)
[Fresh exact CI receipt](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50636936465), source `4285310500b5206a4ef6425d97d86a95969203bf`, tree `0a05d8ea55344167d175f7d6cd0aa8cf0ec31b27`. Exact tracked tree and no package before and after the run. Four tests executed; 2 PASS, 2 FAIL, 0 SKIP, 0 ERROR; Gradle 1.

| Test | Default | Native |
|---|---|---|
| Unchanged StarterBasemapOverviewUiTest | FAIL (panel wait timeout) | PASS |
| StarterMapTargetPointerProbeTest | FAIL | PASS |

- Default touch: root saw 1 down / 1 up inside bounds (Initial/Final); neither consumed at the root in Main or Final. Target saw 0 down / 0 up in all three passes; 0 click, 0 opening transition, no field, no observed sibling action. Later semantic control produced 1 click and 1 opening transition; not a touch success.
- Native touch: root and target saw 1 down / 1 up. Target saw both unconsumed in Initial and consumed in Main/Final; 1 click and 1 opening transition, field present, 0 sibling actions.
- This isolates the observed Default failure before target delivery in the instrumented Robolectric case. It does not identify an interceptor or prove a production defect. The observer may alter hit testing. Run unchanged app on Android before proposing changes to production touch behavior. No APK, no device test, no regression assertions altered.
