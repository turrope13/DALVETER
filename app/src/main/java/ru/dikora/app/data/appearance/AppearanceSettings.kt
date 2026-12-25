package ru.dikora.app.data.appearance

/** Null primary accent uses the selected base; null navigation accent inherits primary. */
enum class AppearanceIconStyle { OUTLINE, ROUNDED }
enum class AppearanceBasePalette { NEUTRAL, VIOLET }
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
    val motion: AppearanceMotion = AppearanceMotion.SYSTEM
)

/** A bounded, versioned cosmetic-only value. No repair or write occurs on read. */
internal object AppearanceCodec {
    private const val VERSION = "3"
    private const val LEGACY_VERSION = "2"
    private const val DEFAULT_COLOR = "default"
    private const val INHERIT_COLOR = "inherit"
    // Longest valid v3 value: neutral + two canonical hex colors, rounded,
    // frost/clear, 100, rounded, comfortable, reduced.
    private const val MAX_DOCUMENT_LENGTH = 71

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
        return "$VERSION|$palette|$accent|$style|$glass|${value.glassIntensity}|$shape|$density|$navigationAccent|$motion"
    }

    fun decode(raw: String?): AppearanceSettings {
        if (raw == null || raw.length > MAX_DOCUMENT_LENGTH) return AppearanceSettings()
        val fields = raw.split('|')
        val legacy = fields.size == 4 && fields[0] == LEGACY_VERSION
        if (!legacy && (fields.size != 10 || fields[0] != VERSION)) return AppearanceSettings()
        val palette = when (fields[1]) {
            "neutral" -> AppearanceBasePalette.NEUTRAL
            "violet" -> AppearanceBasePalette.VIOLET
            else -> return AppearanceSettings()
        }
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
        return AppearanceSettings(accent, style, palette, glass, intensity, shape, density, navigationAccent, motion)
    }
}
