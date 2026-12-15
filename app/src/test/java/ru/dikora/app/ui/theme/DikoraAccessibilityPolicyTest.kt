package ru.dikora.app.ui.theme

import org.junit.Assert.*
import org.junit.Test

class DikoraAccessibilityPolicyTest {
    @Test fun decorativeHeadersYieldToSmallScreensAndLargeText() {
        assertFalse(showDikoraDecorativeHeader(320, 1f))
        assertFalse(showDikoraDecorativeHeader(420, 1.3f))
        assertTrue(showDikoraDecorativeHeader(420, 1f))
    }
    @Test fun controlsGrowWithSystemFontScale() {
        assertEquals(56, dikoraControlHeightDp(1f))
        assertEquals(64, dikoraControlHeightDp(1.3f))
        assertEquals(80, dikoraControlHeightDp(2f))
    }
    @Test fun extremeConstraintsUseAccessibleIconNavigation() {
        assertTrue(useIconOnlyDikoraNavigation(260, 1f))
        assertTrue(useIconOnlyDikoraNavigation(420, 2f))
        assertTrue(useIconOnlyDikoraNavigation(320, 1.5f))
        assertFalse(useIconOnlyDikoraNavigation(420, 1f))
        assertFalse(useIconOnlyDikoraNavigation(420, 1.5f))
        assertTrue(useIconOnlyDikoraNavigation(419, 1.5f))
        assertTrue(useIconOnlyDikoraNavigation(280f, 1f, 6))
        assertFalse(useIconOnlyDikoraNavigation(280f, 1f, 5))
    }
    @Test fun layoutThresholdsAreConsistentAtExactBoundaries() {
        assertTrue(preferStackedDikoraContent(359, 1f))
        assertFalse(preferStackedDikoraContent(360, 1f))
        assertTrue(showDikoraDecorativeHeader(360, 1.29f))
        assertFalse(showDikoraDecorativeHeader(360, 1.3f))
        assertFalse(showDikoraBannerIllustration(399, 1f))
        assertTrue(showDikoraBannerIllustration(400, 1f))
        assertTrue(useIconOnlyDikoraNavigation(279, 1f))
        assertFalse(useIconOnlyDikoraNavigation(280, 1f))
    }

    @Test fun navigationContentKeepsMinimumTouchWidth() {
        assertEquals(240f, dikoraNavigationContentWidth(200f, 5), 0f)
        assertEquals(240f, dikoraNavigationContentWidth(240f, 5), 0f)
        assertEquals(360f, dikoraNavigationContentWidth(360f, 5), 0f)
        assertEquals(240f, dikoraNavigationContentWidth(Float.NaN, 5), 0f)
        assertEquals(48f, dikoraNavigationContentWidth(0f, 0), 0f)
    }

    @Test fun invalidScaleUsesConservativeLayout() {
        assertTrue(preferStackedDikoraContent(420, Float.NaN))
        assertFalse(showDikoraBannerIllustration(420, Float.POSITIVE_INFINITY))
        assertEquals(80, dikoraControlHeightDp(0f))
        assertTrue(useIconOnlyDikoraNavigation(420, -1f))
    }
}
