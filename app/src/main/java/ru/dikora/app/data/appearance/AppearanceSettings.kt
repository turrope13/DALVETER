package ru.dikora.app.data.appearance

/** Null primary accent uses the selected base; null navigation accent inherits primary. */
enum class AppearanceIconStyle { OUTLINE, ROUNDED }
enum class AppearanceBasePalette {
    NEUTRAL, VIOLET, PEARL, NATURE, TAIGA, MARBLE, WOOD,
    TAIGA_V2, MARBLE_V2, AURORA_V2, GRAPHITE_V2, WOOD_V2, LAKE_V2, STONE_V2,
    SWISS
}
/** FLAT retains existing vector artwork; RELIEF is optional decorative Home badge art only. */
enum class AppearanceBadgeStyle { FLAT, RELIEF }
enum class AppearanceGlassMode { OFF, FROST, CLEAR }
enum class AppearanceCardShape { NORMAL, ROUNDED }
/** Renderers may vary spacing, but must always retain at least 48dp touch targets. */
enum class AppearanceDensity { COMFORTABLE, COMPACT }
/** SYSTEM follows platform animation preferences; REDUCED/OFF never override reduced motion. */
enum class AppearanceMotion { SYSTEM, REDUCED, OFF }

data class AppearanceSettings(
    val accentHex: String? = null,
    val iconStyle: AppearanceIconStyle = AppearanceIconStyle.OUTLINE,
    val basePalette: AppearanceBasePalette = AppearanceBasePalette.NEUTRAL,
    val glassMode: AppearanceGlassMode = AppearanceGlassMode.OFF,
    // Intensity is retained while glass is disabled; OFF ignores it in the renderer.
    val glassIntensity: Int = 50,
    val cardShape: AppearanceCardShape = AppearanceCardShape.NORMAL,
    val density: AppearanceDensity = AppearanceDensity.COMFORTABLE,
    val navigationAccentHex: String? = null,
    val motion: AppearanceMotion = AppearanceMotion.SYSTEM,
    val badgeStyle: AppearanceBadgeStyle = AppearanceBadgeStyle.FLAT
)

/** A bounded, versioned cosmetic-only value. No repair or write occurs on read. */
internal object AppearanceCodec {
    private const val STYLE_V2_VERSION = "5"
    private const val VERSION = "4"
    private const val PREVIOUS_VERSION = "3"
    private const val LEGACY_VERSION = "2"
    private const val DEFAULT_COLOR = "default"
    private const val INHERIT_COLOR = "inherit"
    // Longest valid v4 value: longest historical palette + both canonical hex colors,
    // rounded/frost/100/rounded/comfortable/reduced/relief. v3 still max 71.
    // V5 graphite-v2 adds four characters; old encodings never change.
    private const val MAX_DOCUMENT_LENGTH = 82

    fun isCanonicalHex(hex: String): Boolean = hex.length == 7 && hex[0] == '#' &&
        (1..6).all { hex[it] in '0'..'9' || hex[it] in 'A'..'F' }

    fun isValid(value: AppearanceSettings): Boolean =
        (value.accentHex == null || isCanonicalHex(value.accentHex)) &&
            (value.navigationAccentHex == null || isCanonicalHex(value.navigationAccentHex)) &&
            value.glassIntensity in 0..100

    fun encode(value: AppearanceSettings): String? {
        if (!isValid(value)) return null
        val accent = value.accentHex ?: DEFAULT_COLOR
        val style = when (value.iconStyle) {
            AppearanceIconStyle.OUTLINE -> "outline"
            AppearanceIconStyle.ROUNDED -> "rounded"
        }
        val palette = when (value.basePalette) {
            AppearanceBasePalette.NEUTRAL -> "neutral"
            AppearanceBasePalette.VIOLET -> "violet"
            AppearanceBasePalette.PEARL -> "pearl"
            AppearanceBasePalette.NATURE -> "nature"
            AppearanceBasePalette.TAIGA -> "taiga"
            AppearanceBasePalette.MARBLE -> "marble"
            AppearanceBasePalette.WOOD -> "wood"
            AppearanceBasePalette.TAIGA_V2 -> "taiga-v2"
            AppearanceBasePalette.MARBLE_V2 -> "marble-v2"
            AppearanceBasePalette.AURORA_V2 -> "aurora-v2"
            AppearanceBasePalette.GRAPHITE_V2 -> "graphite-v2"
            AppearanceBasePalette.WOOD_V2 -> "wood-v2"
            AppearanceBasePalette.LAKE_V2 -> "lake-v2"
            AppearanceBasePalette.STONE_V2 -> "stone-v2"
            AppearanceBasePalette.SWISS -> "swiss"
        }
        val glass = when (value.glassMode) {
            AppearanceGlassMode.OFF -> "off"
            AppearanceGlassMode.FROST -> "frost"
            AppearanceGlassMode.CLEAR -> "clear"
        }
        val shape = when (value.cardShape) {
            AppearanceCardShape.NORMAL -> "normal"
            AppearanceCardShape.ROUNDED -> "rounded"
        }
        val density = when (value.density) {
            AppearanceDensity.COMFORTABLE -> "comfortable"
            AppearanceDensity.COMPACT -> "compact"
        }
        val navigationAccent = value.navigationAccentHex ?: INHERIT_COLOR
        val motion = when (value.motion) {
            AppearanceMotion.SYSTEM -> "system"
            AppearanceMotion.REDUCED -> "reduced"
            AppearanceMotion.OFF -> "off"
        }
        // Canonical historical choices remain byte-exact V3, including explicit reset.
        // Only new palettes or explicit relief need the V4 extension; one persisted key.
        val historicalPalette = value.basePalette == AppearanceBasePalette.NEUTRAL || value.basePalette == AppearanceBasePalette.VIOLET
        val extended = !historicalPalette || value.badgeStyle == AppearanceBadgeStyle.RELIEF
        val version = if (palette.endsWith("-v2")) STYLE_V2_VERSION else if (extended) VERSION else PREVIOUS_VERSION
        val core = "$version|$palette|$accent|$style|$glass|${value.glassIntensity}|$shape|$density|$navigationAccent|$motion"
        val badge = when (value.badgeStyle) {
            AppearanceBadgeStyle.FLAT -> "flat"
            AppearanceBadgeStyle.RELIEF -> "relief"
        }
        return if (extended) "$core|$badge" else core
    }

    fun decode(raw: String?): AppearanceSettings {
        if (raw == null || raw.length > MAX_DOCUMENT_LENGTH) return AppearanceSettings()
        val fields = raw.split('|')
        val legacy = fields.size == 4 && fields[0] == LEGACY_VERSION
        val previous = fields.size == 10 && fields[0] == PREVIOUS_VERSION
        val current = fields.size == 11 && fields[0] == VERSION
        val styleV2 = fields.size == 11 && fields[0] == STYLE_V2_VERSION
        if (!legacy && !previous && !current && !styleV2) return AppearanceSettings()
        val palette = when (fields[1]) {
            "neutral" -> AppearanceBasePalette.NEUTRAL
            "violet" -> AppearanceBasePalette.VIOLET
            "pearl" -> if (current) AppearanceBasePalette.PEARL else return AppearanceSettings()
            "nature" -> if (current) AppearanceBasePalette.NATURE else return AppearanceSettings()
            "taiga" -> if (current) AppearanceBasePalette.TAIGA else return AppearanceSettings()
            "marble" -> if (current) AppearanceBasePalette.MARBLE else return AppearanceSettings()
            "wood" -> if (current) AppearanceBasePalette.WOOD else return AppearanceSettings()
            "taiga-v2" -> if (styleV2) AppearanceBasePalette.TAIGA_V2 else return AppearanceSettings()
            "marble-v2" -> if (styleV2) AppearanceBasePalette.MARBLE_V2 else return AppearanceSettings()
            "aurora-v2" -> if (styleV2) AppearanceBasePalette.AURORA_V2 else return AppearanceSettings()
            "graphite-v2" -> if (styleV2) AppearanceBasePalette.GRAPHITE_V2 else return AppearanceSettings()
            "wood-v2" -> if (styleV2) AppearanceBasePalette.WOOD_V2 else return AppearanceSettings()
            "lake-v2" -> if (styleV2) AppearanceBasePalette.LAKE_V2 else return AppearanceSettings()
            "stone-v2" -> if (styleV2) AppearanceBasePalette.STONE_V2 else return AppearanceSettings()
            "swiss" -> if (current) AppearanceBasePalette.SWISS else return AppearanceSettings()
            else -> return AppearanceSettings()
        }
        if (styleV2 && !fields[1].endsWith("-v2")) return AppearanceSettings()
        val accent = when {
            fields[2] == DEFAULT_COLOR -> null
            isCanonicalHex(fields[2]) -> fields[2]
            else -> return AppearanceSettings()
        }
        val style = when (fields[3]) {
            "outline" -> AppearanceIconStyle.OUTLINE
            "rounded" -> AppearanceIconStyle.ROUNDED
            else -> return AppearanceSettings()
        }
        // Green v2 stores exactly these three settings. Its absent fields take
        // deterministic defaults in memory; no migration writes on read.
        if (legacy) return AppearanceSettings(accent, style, palette)
        val glass = when (fields[4]) {
            "off" -> AppearanceGlassMode.OFF
            "frost" -> AppearanceGlassMode.FROST
            "clear" -> AppearanceGlassMode.CLEAR
            else -> return AppearanceSettings()
        }
        val intensityText = fields[5]
        if (intensityText.length !in 1..3 || intensityText.any { it !in '0'..'9' }) return AppearanceSettings()
        val intensity = intensityText.toIntOrNull() ?: return AppearanceSettings()
        if (intensity !in 0..100 || intensity.toString() != intensityText) return AppearanceSettings()
        val shape = when (fields[6]) {
            "normal" -> AppearanceCardShape.NORMAL
            "rounded" -> AppearanceCardShape.ROUNDED
            else -> return AppearanceSettings()
        }
        val density = when (fields[7]) {
            "comfortable" -> AppearanceDensity.COMFORTABLE
            "compact" -> AppearanceDensity.COMPACT
            else -> return AppearanceSettings()
        }
        val navigationAccent = when {
            fields[8] == INHERIT_COLOR -> null
            isCanonicalHex(fields[8]) -> fields[8]
            else -> return AppearanceSettings()
        }
        val motion = when (fields[9]) {
            "system" -> AppearanceMotion.SYSTEM
            "reduced" -> AppearanceMotion.REDUCED
            "off" -> AppearanceMotion.OFF
            else -> return AppearanceSettings()
        }
        val badge = if (current || styleV2) when (fields[10]) {
            "flat" -> AppearanceBadgeStyle.FLAT
            "relief" -> AppearanceBadgeStyle.RELIEF
            else -> return AppearanceSettings()
        } else AppearanceBadgeStyle.FLAT
        // Reject noncanonical dual encodings, including V4 versions of ordinary historical settings.
        if (current && badge == AppearanceBadgeStyle.FLAT &&
            (palette == AppearanceBasePalette.NEUTRAL || palette == AppearanceBasePalette.VIOLET)) return AppearanceSettings()
        return AppearanceSettings(accent, style, palette, glass, intensity, shape, density, navigationAccent, motion, badge)
    }
}
