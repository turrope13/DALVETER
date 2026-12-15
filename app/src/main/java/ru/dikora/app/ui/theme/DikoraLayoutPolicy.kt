package ru.dikora.app.ui.theme

/** Prefer readable labels over decorative content on narrow or large-text screens. */
internal fun preferStackedDikoraContent(widthDp: Int, fontScale: Float): Boolean =
    widthDp < 360 || !fontScale.isFinite() || fontScale <= 0f || fontScale >= 1.3f

internal fun showDikoraBannerIllustration(widthDp: Int, fontScale: Float): Boolean =
    widthDp >= 400 && !preferStackedDikoraContent(widthDp, fontScale)

internal fun showDikoraDecorativeHeader(widthDp: Int, fontScale: Float): Boolean =
    !preferStackedDikoraContent(widthDp, fontScale)

internal fun dikoraControlHeightDp(fontScale: Float): Int = when {
    !fontScale.isFinite() || fontScale <= 0f || fontScale >= 2f -> 80
    fontScale >= 1.3f -> 64
    else -> 56
}

internal fun useIconOnlyDikoraNavigation(widthDp: Int, fontScale: Float): Boolean =
    useIconOnlyDikoraNavigation(widthDp.toFloat(), fontScale, 5)

/** Width after navigation insets; each destination needs room for its label. */
internal fun useIconOnlyDikoraNavigation(contentWidthDp: Float, fontScale: Float, destinations: Int): Boolean =
    !contentWidthDp.isFinite() || contentWidthDp <= 0f || destinations <= 0 ||
        !fontScale.isFinite() || fontScale <= 0f || fontScale >= 2f ||
        contentWidthDp.toDouble() / destinations < 56.0 * fontScale.coerceAtLeast(1f)

/** Width is the actual available content space inside a status card, excluding padding. */
internal fun preferStackedStatusPanel(contentWidthDp: Float, fontScale: Float): Boolean =
    !contentWidthDp.isFinite() || contentWidthDp < 280f ||
        !fontScale.isFinite() || fontScale <= 0f || fontScale >= 1.3f

/** Reserve 48 dp per navigation destination, even when the viewport is narrower. */
internal fun dikoraNavigationContentWidth(widthDp: Float, destinations: Int): Float {
    val minimumWidth = 48f * destinations.coerceAtLeast(1)
    return if (widthDp.isFinite() && widthDp > 0f) maxOf(widthDp, minimumWidth) else minimumWidth
}
