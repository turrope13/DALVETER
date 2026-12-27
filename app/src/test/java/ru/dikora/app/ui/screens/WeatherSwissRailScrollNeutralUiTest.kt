package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import androidx.compose.ui.graphics.Color
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Actual canonical rail; distinguish selected-tab red from the decorative position thumb. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi",
    application = Application::class, fontScale = 1f
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherSwissRailScrollNeutralUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun canonicalScrollThumbIsNeutralAndSelectedTabKeepsRedUnderline() {
        val selected = mutableStateOf(WeatherSection.NOW)
        val clicks = mutableListOf<WeatherSection>()
        val red=Color(0xFFED111C).toArgb()
        val neutral=Color(0xFF696C70).toArgb()
        var neutralFrames=0;var redFrames=0
        compose.setContent {
            DikoraAppearanceTheme(darkTheme = false, appearance = AppearanceSettings(basePalette=AppearanceBasePalette.SWISS, glassMode=AppearanceGlassMode.OFF, glassIntensity=0, motion=AppearanceMotion.OFF)) {
                val chrome=weatherSwissCanonicalChromeOrNull()
                val config=LocalConfiguration.current;val density=LocalDensity.current
                SideEffect { println("WEATHER_NEUTRAL_RAIL_DIAG_GUARD case=corrected width=${config.screenWidthDp} height=${config.screenHeightDp} font100=${(density.fontScale*100).roundToInt()} canonical=${chrome!=null}") }
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    WeatherSectionRail(selected.value) { section ->
                        clicks += section
                        selected.value = section
                    }
                }
            }
        }

        val rail = compose.onNodeWithTag("dv_weather_sections")
        rail.assertIsDisplayed()
        val indicator = compose.onNodeWithTag("dv_weather_scroll_indicator")
        indicator.assertIsDisplayed().assertHasNoClickAction()
        val scroll = rail.fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange]
        assertTrue("The compact rail must really overflow", compose.runOnIdle { scroll.maxValue() > 0f })
        fun sample(stage:String):IntRange {
            val result=assertThumbMatchesScroll(indicator,scroll,red,neutral)
            if(result.second)neutralFrames++ else redFrames++
            println("WEATHER_NEUTRAL_RAIL_NATIVE stage=$stage start=${result.first.first} end=${result.first.last} neutral=${result.second} red=${!result.second}")
            return result.first
        }
        assertSelectedUnderline(WeatherSection.NOW,red)
        val before = sample("before")
        rail.performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertTrue("A real horizontal swipe must move the rail", compose.runOnIdle { scroll.value() > 0f })
        val after = sample("after")
        assertTrue("The visible thumb must move with the swipe", after.first > before.first)
        compose.runOnIdle { assertTrue("A swipe must not select sections", clicks.isEmpty()) }

        val expected = listOf(
            WeatherSection.NOW, WeatherSection.FORECAST, WeatherSection.HOURLY,
            WeatherSection.DIARY, WeatherSection.OUTINGS, WeatherSection.PLACES, WeatherSection.HISTORY
        )
        assertEquals(expected, WeatherSection.entries.toList())
        for (section in expected) {
            val tag = "dv_weather_${section.name.lowercase(java.util.Locale.ROOT)}"
            val chip = compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().assertIsEnabled()
            val chipNode = chip.fetchSemanticsNode()
            val density = chipNode.layoutInfo.density
            val chipFull = chip.getUnclippedBoundsInRoot()
            val chipVisible = chip.getBoundsInRoot()
            val fullWidth = (chipFull.right - chipFull.left).value
            val fullHeight = (chipFull.bottom - chipFull.top).value
            val visibleWidth = (chipVisible.right - chipVisible.left).value
            val visibleHeight = (chipVisible.bottom - chipVisible.top).value
            val touchWidth = with(density) { chipNode.touchBoundsInRoot.width.toDp().value }
            val touchHeight = with(density) { chipNode.touchBoundsInRoot.height.toDp().value }
            val targetDiagnostic = "DV_WEATHER_RAIL_TARGET index=${section.ordinal} fontScale=${density.fontScale} " +
                "fullW=$fullWidth fullH=$fullHeight visibleW=$visibleWidth visibleH=$visibleHeight " +
                "touchW=$touchWidth touchH=$touchHeight"
            println(targetDiagnostic)
            assertEquals(targetDiagnostic, 1f, density.fontScale, 0f)
            assertTrue(targetDiagnostic, fullWidth >= 48f && fullHeight >= 48f &&
                visibleWidth >= 48f && visibleHeight >= 48f && touchWidth >= 48f && touchHeight >= 48f)
            chip.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val label = compose.onNodeWithText(section.title, useUnmergedTree = true).assertIsDisplayed()
            val visible = label.getBoundsInRoot()
            val full = label.getUnclippedBoundsInRoot()
            assertEquals((full.right - full.left).value, (visible.right - visible.left).value, 1f)
            assertEquals((full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
            val layouts = mutableListOf<TextLayoutResult>()
            label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action -> assertTrue(action(layouts)) }
            val layout = layouts.single()
            assertEquals(1f, layout.layoutInput.density.fontScale, 0f)
            assertFalse(layout.multiParagraph.didExceedMaxLines)
            assertTrue(layout.multiParagraph.height <= layout.size.height + 1f)
            assertEquals(section.title.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
            for (line in 0 until layout.lineCount) {
                assertFalse(layout.isLineEllipsized(line))
                assertTrue(layout.getLineLeft(line) >= -1f && layout.getLineRight(line) <= layout.size.width + 1f)
            }
            chip.performClick().assertIsSelected()
            assertSelectedUnderline(section,red)
        }
        compose.runOnIdle { assertEquals(expected, clicks) }
        sample("end")
        println("WEATHER_NEUTRAL_RAIL_REQUIRED neutral=$neutralFrames red=$redFrames selected=8 allTabs=7 swipe=true clicks=7")
        assertTrue("WEATHER_NEUTRAL_RAIL_REQUIRED neutral=$neutralFrames red=$redFrames",neutralFrames==3&&redFrames==0)
    }

    /** Verify rendered colored pixels against the measured horizontal scroll semantics. */
    private fun assertThumbMatchesScroll(
        indicator: SemanticsNodeInteraction,
        scroll: androidx.compose.ui.semantics.ScrollAxisRange,
        red: Int,
        neutral: Int
    ): Pair<IntRange,Boolean> {
        compose.waitForIdle()
        val node = indicator.assertIsDisplayed().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertEquals(390, node.size.width)
        assertEquals(5, node.size.height)
        assertTrue("Indicator must not be clipped", abs(bounds.width - node.size.width) <= 1f &&
            abs(bounds.height - node.size.height) <= 1f)

        // The native host cannot use PixelCopy here. Draw the actual attached decor and
        // sample only the measured indicator crop, with no fabricated pixels or resize.
        return compose.runOnIdle {
            val position = scroll.value() to scroll.maxValue()
            val view = compose.activity.window.decorView
            assertEquals(390, view.width)
            assertEquals(160, view.resources.displayMetrics.densityDpi)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val left = floor(bounds.left - origin[0]).toInt()
            val top = floor(bounds.top - origin[1]).toInt()
            val right = ceil(bounds.right - origin[0]).toInt()
            val bottom = ceil(bounds.bottom - origin[1]).toInt()
            val cropWidth = right - left
            val cropHeight = bottom - top
            assertEquals(390, cropWidth)
            assertEquals(5, cropHeight)
            assertTrue("Indicator crop must be inside decor",
                left >= 0 && top >= 0 && right <= view.width && bottom <= view.height)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                fun painted(ink:Int)=(0 until cropWidth).filter { x ->
                    (0 until cropHeight).any { y -> near(frame.getPixel(left + x, top + y), ink) }
                }
                val redPixels=painted(red);val neutralPixels=painted(neutral)
                assertTrue("Exactly one actual thumb color",redPixels.isEmpty()!=neutralPixels.isEmpty())
                val painted=if(neutralPixels.isNotEmpty())neutralPixels else redPixels
                val fraction = requireNotNull(weatherSectionScrollThumb(
                    cropWidth.toFloat(), position.second.roundToInt(), position.first.roundToInt(), false
                ))
                // Track inset is the same page gutter as the chips (16dp at mdpi).
                val trackWidth = cropWidth - 32f
                val start = 16f + trackWidth * fraction.startFraction
                val end = start + trackWidth * fraction.widthFraction
                assertEquals("Thumb starts at current scroll position", start, painted.first().toFloat(), 3f)
                assertEquals("Thumb width reflects visible fraction", end, painted.last().toFloat(), 3f)
                (painted.first()..painted.last()) to neutralPixels.isNotEmpty()
            } finally { frame.recycle() }
        }
    }

    private fun assertSelectedUnderline(section:WeatherSection,red:Int) {
        val n=compose.onNodeWithTag("dv_weather_${section.name.lowercase(java.util.Locale.ROOT)}").assertIsDisplayed().assertIsSelected()
        val bounds=n.fetchSemanticsNode().boundsInWindow
        val count=compose.runOnIdle {
            val view=compose.activity.window.decorView
            val orig=IntArray(2);view.getLocationInWindow(orig)
            val x=(bounds.left-orig[0]).roundToInt();val y=(bounds.top-orig[1]).roundToInt()
            val w=bounds.width.roundToInt();val h=bounds.height.roundToInt()
            assertTrue(x>=0&&y>=0&&x+w<=view.width&&y+h<=view.height&&w>=48&&h>=48)
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val hits=(5 until w-5).count{dx->(h-5 until h).any{dy->near(bitmap.getPixel(x+dx,y+dy),red)}}
                val white=(5 until w-5).count{dx->near(bitmap.getPixel(x+dx,y+6),Color.White.toArgb())}
                val redAll=(0 until h).sumOf{dy->(0 until w).count{dx->near(bitmap.getPixel(x+dx,y+dy),red)}}
                println("WEATHER_NEUTRAL_RAIL_DIAG_INK section=${section.name} viewW=${view.width} viewH=${view.height} x=$x y=$y w=$w h=$h redBottom=$hits redAll=$redAll white=$white")
                assertTrue("Actual selected-tab red underline",hits*100>=(w-10)*80)
                hits
            }finally{bitmap.recycle()}
        }
        println("WEATHER_NEUTRAL_RAIL_SELECTED section=${section.name} red=$count")
    }

    private fun near(pixel: Int, expected: Int): Boolean =
        listOf(0, 8, 16, 24).all { shift ->
            abs(((pixel ushr shift) and 255) - ((expected ushr shift) and 255)) <= 8
        }
}
