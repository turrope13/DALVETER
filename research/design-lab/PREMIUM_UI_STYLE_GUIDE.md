# DALVETER Premium UI — visual contract (2026-12-25)

Approved visual baseline: original Inkscape layouts and Blender icons in DALVETER_PREMIUM_UI_DESIGN_CONCEPTS_20261225.zip. These are design concepts, not app screenshots. Current accepted application gate: b87766920cbaafd5919ae677b785cbbf98779f91 (228 tests / 42 synthetic frames). This specification is a staged implementation contract, not verification.

## Structure that does not change
- Five equal persistent navigation destinations: Главная, Карта, Выезд, Инструменты, Ещё.
- Three symmetric Home blocks: Погода, Выезд, Сообщество. Actual labels, local state, warnings, routes, callbacks and data remain truthful.
- No changes to map content, rendering, GPS, data providers, persistence beyond explicitly requested appearance preferences, feature routes, packaging, main or release.
- Preserve old Graphite and Violet palette documents, explicit saved settings and legacy map-local theme. New appearance choices are draft until one explicit confirmation.

## Premium style families
PEARL: luminous porcelain / midnight titanium; NATURE: misty sage / woodland; TAIGA: cool conifer / spruce night; MARBLE: porcelain stone / steel; WOOD: warm cream / walnut. Legacy NEUTRAL, VIOLET retained. Optional recipes use resolved accessible accents, not independent unvalidated color channels.
User-selectable components: palette/preset, custom primary and navigation color, vector pack, large decorative FLAT/RELIEF badges, radius, density, glass simulation/intensity, system/reduced/off motion. No implied change to special map/safety glyphs. Actual presets must map to real supported schemes; no automatic commit.

## Component rhythm
Use approved equal visual cards, compact 198dp normal Home target grows freely for text/accessibility; 18dp horizontal Home gutter, 12dp normal inter-card rhythm, full labels and measured text. Actual touch area ≥48dp. At narrow widths/200% text, expand/wrap/stack/scroll without capping text or hiding essential labels. No overlap/navigation clipping.
Typography: one coherent existing native family for body/labels, medium/semibold hierarchy and stable baseline; ~22–24sp major titles, ~14sp explanatory text, accessible scaled fonts. Do not copy mockup pixel size into fixed unscaled text.
Iconography: native selected functional icon pack, consistent 22–24dp strokes/glyphs; 30dp decorative round arrows and equal spacer anchors. Original three transparent Blender badges may be used on Home under RELIEF, never as sole functional text. Avoid heavy common borders; opaque semantic/input/focus states must retain strong boundaries. Soft decorative rim and native 1–3dp depth, no full-frame GPU blur. Maintain contrast ≥4.5:1 for body labels, ≥3:1 functional non-text elements. Test gradient extrema/actual themed roles, not just ideal sample colors.

## Motion (user explicitly requested)
Use existing native Compose animation APIs (spring for interruptible premium selection, short faded transitions, existing press feedback and optional explicit preview). Meaningful actions/select state and hit targets update immediately; decoration only is animated. SYSTEM respects device animation scale; REDUCED shall remain shallow or snap; OFF/scale0 snap. No replay/autoplay when no useful state change, no animation on map/field safety controls. No geometry reflow to fake motion. If a pressed/selected action changes route, do not retain interactive outgoing nodes. Lottie may be useful for individually approved original illustrations later, but no dependency needed for common UI motion. Hardware blur/refraction remains held pending verified performance/device proof.

## Primary references (ideas only, no unlicensed copied assets)
- Compose Material3: https://developer.android.com/develop/ui/compose/designsystems/material3
- Spring/interruption: https://developer.android.com/develop/ui/compose/animation/customize
- Compose animation quick guide: https://developer.android.com/develop/ui/compose/animation/quick-guide
- Jetsnack pattern concept: https://github.com/android/compose-samples
- Already pinned Tabler MIT SVG icons: https://github.com/tabler/tabler-icons/tree/169bd1f5f60ebfd2db9c9f74b8eb0f10fd860621
- Material Symbols Apache 2 vectors: https://github.com/google/material-design-icons
- Pastel coordinated flavor inspiration MIT: https://github.com/catppuccin/catppuccin
- User-customizable colors: https://github.com/FossifyOrg
- Haze native blur ready solution: https://github.com/chrisbanes/haze ; latest SDK/toolchain + hardware acceptance remain incompatible/unverified; no dependency addition.
