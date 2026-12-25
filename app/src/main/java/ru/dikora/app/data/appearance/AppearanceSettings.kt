package ru.dikora.app.data.appearance

/** Null accent uses the selected base; neutral and outline are the defaults. */
enum class AppearanceIconStyle { OUTLINE, ROUNDED }
enum class AppearanceBasePalette { NEUTRAL, VIOLET }

data class AppearanceSettings(
    val accentHex: String? = null,
    val iconStyle: AppearanceIconStyle = AppearanceIconStyle.OUTLINE,
    val basePalette: AppearanceBasePalette = AppearanceBasePalette.NEUTRAL
)

/** A bounded, versioned cosmetic-only value. No repair or write occurs on read. */
internal object AppearanceCodec {
    private const val VERSION = "2"
    private const val DEFAULT_COLOR = "default"
    private const val MAX_DOCUMENT_LENGTH = 25

    fun isCanonicalHex(hex: String): Boolean = hex.length == 7 && hex[0] == '#' &&
        (1..6).all { hex[it] in '0'..'9' || hex[it] in 'A'..'F' }

    fun encode(value: AppearanceSettings): String? {
        val accent = value.accentHex ?: DEFAULT_COLOR
        if (value.accentHex != null && !isCanonicalHex(accent)) return null
        val style = when (value.iconStyle) {
            AppearanceIconStyle.OUTLINE -> "outline"
            AppearanceIconStyle.ROUNDED -> "rounded"
        }
        val palette = when (value.basePalette) {
            AppearanceBasePalette.NEUTRAL -> "neutral"
            AppearanceBasePalette.VIOLET -> "violet"
        }
        return "$VERSION|$palette|$accent|$style"
    }

    fun decode(raw: String?): AppearanceSettings {
        if (raw == null || raw.length > MAX_DOCUMENT_LENGTH) return AppearanceSettings()
        val fields = raw.split('|')
        if (fields.size != 4 || fields[0] != VERSION) return AppearanceSettings()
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
        return AppearanceSettings(accent, style, palette)
    }
}
