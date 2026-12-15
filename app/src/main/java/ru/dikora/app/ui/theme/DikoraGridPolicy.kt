package ru.dikora.app.ui.theme

/** Keep text readable on narrow displays and at accessibility font scales. */
internal fun dikoraGridColumns(widthDp: Float, fontScale: Float, maximum: Int): Int {
    if (!widthDp.isFinite() || widthDp <= 0f || !fontScale.isFinite() || fontScale <= 0f) return 1
    val effectiveWidth = widthDp / fontScale.coerceAtLeast(1f)
    val desired = when {
        effectiveWidth >= 330f -> 3
        effectiveWidth >= 230f -> 2
        else -> 1
    }
    return desired.coerceAtMost(maximum.coerceAtLeast(1))
}

/** Fit cells into actual content width, including gaps and enlarged text. */
internal fun dikoraTileColumns(widthDp: Float, fontScale: Float, maximum: Int, minimumCellDp: Float, gapDp: Float): Int {
    if (!widthDp.isFinite() || widthDp <= 0f || !fontScale.isFinite() || fontScale <= 0f ||
        !minimumCellDp.isFinite() || minimumCellDp <= 0f || !gapDp.isFinite() || gapDp < 0f) return 1
    val scaledCell = minimumCellDp.toDouble() * fontScale.coerceAtLeast(1f)
    return ((widthDp.toDouble() + gapDp) / (scaledCell + gapDp)).toInt().coerceIn(1, maximum.coerceAtLeast(1))
}
