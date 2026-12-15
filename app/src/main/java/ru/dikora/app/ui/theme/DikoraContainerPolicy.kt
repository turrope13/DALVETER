package ru.dikora.app.ui.theme

/** Actual available width, not the width of the window. */
internal fun stackDikoraSection(widthDp: Float, fontScale: Float): Boolean =
    !widthDp.isFinite() || widthDp < 360f || !fontScale.isFinite() || fontScale <= 0f || fontScale >= 1.3f

internal fun showDikoraContainerIllustration(widthDp: Float, fontScale: Float): Boolean =
    widthDp >= 400f && !stackDikoraSection(widthDp, fontScale)

/** Compact hero reserves space for the heading rather than the photograph and mark. */
internal fun compactDikoraHomeHero(widthDp: Float, fontScale: Float): Boolean =
    !widthDp.isFinite() || widthDp < 320f ||
        !fontScale.isFinite() || fontScale <= 0f || fontScale >= 1.3f

/** Width after header padding: reserve room for navigation and text first. */
internal fun showDikoraModuleHeaderIcon(contentWidthDp: Float, fontScale: Float): Boolean =
    contentWidthDp.isFinite() && contentWidthDp >= 328f &&
        fontScale.isFinite() && fontScale > 0f && fontScale < 1.3f

internal fun showDikoraExpeditionBanner(widthDp: Float, heightDp: Int, fontScale: Float): Boolean =
    heightDp >= 480 && showDikoraContainerIllustration(widthDp, fontScale)

internal fun showDikoraRecommendationPhoto(contentWidthDp: Float, fontScale: Float): Boolean =
    contentWidthDp.isFinite() && contentWidthDp >= 280f &&
        fontScale.isFinite() && fontScale > 0f && fontScale < 1.3f
