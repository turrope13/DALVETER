# DALVETER — Glass / Expressive UI (2026-12-25)

## Approved direction
Owner selected screenshots 4 (FILO), 5 (Manuscript) and 1 (Breezy Weather) at 16:50 MSK; approved selective Liquid Glass at 16:51, expanded personalization at 16:52, smooth transitions/animations at 16:52, and requested real screenshots only after verification at 16:53. This is a separate UI-only branch backed by last verified 87cc996c809dab578d7329b69448aab9b486794b (76 focused tests passed). Do not merge the unverified module candidate automatically. Preserve all prior source branches. No main changes, publication, paid dependency/API, DroidBridge or Figma.

## Visual contract
- Original DALVETER identity; expressive but controlled graphite/ink surfaces, violet/emerald palettes customizable by user. No copying third-party artwork, fonts or logos without confirmed rights.
- Home: exactly three equal-height symmetrical blocks at normal 390dp width: Weather, Outing, Community. No invented operational/weather/community data. Maintain existing routes and accessibility at 320dp / 200% font (allow layout to adapt rather than clip).
- Five equal bottom tabs: Главная, Карта, Выезд, Инструменты, Ещё. Floating dock, subtle optical rim, thicker expressive icon badges, clear circular arrows; at compact font, honor existing accessible label strategy and 48dp touch targets.
- Use selective glass on navigation, top chrome and decorative arrow affordances. Dense readable card surfaces and outdoor-safe contrast, both light/dark. Avoid glowing neon, hard outlines and oversized empty areas.
- True refraction/blur optional after compatibility/performance validation; native Compose tinted gradients/rim fallback is NOT true refraction. Map rendering, data/state, functions, GPS and map theme remain unchanged.
- Smooth custom motion for selected tab, buttons, panels; use bounded motion, no perpetual animation, support system duration scaling and user reduced/off. Do not retain obsolete clickable destinations during transition.

## Appearance
Extend previous versioned appearance settings with glass mode off/frost/clear, intensity bounded 0..100, card shape, layout density, separate navigation accent inheriting primary, and motion system/reduced/off. Keep current defaults/legacy records backward-readable in memory; no silent write; one explicit confirmation and verified save/reset. Add previews with honest labels, high contrast and 48dp minimum. New preferences only; no unrelated data, map or permissions.

## Source candidates and licensing
- FILO: https://github.com/Rajesh2215043/FILO (visual inspiration only pending license confirmation).
- Manuscript: https://github.com/YashjitPal/Manuscript (project declares Apache-2.0; visual inspiration).
- Breezy Weather: https://github.com/breezy-weather/breezy-weather (LGPL-3.0; visual inspiration, no direct code/assets copied).
- Backdrop: https://github.com/Kyant0/AndroidLiquidGlass (Apache-2.0 reported; verify exact release and dependencies before use).
- Haze: https://github.com/chrisbanes/haze (Apache-2.0; verify exact version/API/toolchain and benchmark).
- Compose Animation official: https://developer.android.com/develop/ui/compose/animation/composables-modifiers
- Compose animation duration scale: https://developer.android.com/reference/kotlin/androidx/compose/ui/MotionDurationScale
- Android official Jetsnack: https://github.com/android/compose-samples/tree/main/Jetsnack (Apache-2.0; animated navigation/shape examples).
- Real on-device example from author: https://github.com/vvccwang/android-liquid-glass (MIT example; not a DALVETER test).
No new dependency accepted solely by catalog availability or README claims.

## Acceptance
Separate source-only donors and exact commits. Keep 76 existing confirmed tests; add codec migration/invalid/confirmation, icon and card geometry, press/selection animation and motion-off checks, contrast, light/dark and 320dp large-font actual Robolectric; inspect screenshot artifacts. Test navigation callbacks once, no map/data changes. Full app/device acceptance remains separate; no claim about physical Android performance without measurement. Deliver actual verified screenshots (not generative visuals) to owner.