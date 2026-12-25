package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/**
 * Actual FieldCalculatorsPanel, not the full FieldMode root. Every calculator
 * stays collapsed. No app repository, private data, GPS/GPX editor, clipboard,
 * sensor, account, permission, or network action is opened by this fixture.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi",
    application = Application::class, fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterFieldCalculatorsPremiumCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun premiumFieldCalculatorsPearlLight() = render(false, "light")
    @Test fun premiumFieldCalculatorsNatureDark() = render(true, "dark")

    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    private val collapsed = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Свёрнуто")
    private val labels = listOf("Время движения", "Расстояние и азимут", "Масштаб карты",
        "Форматы координат", "Код местоположения", "Запись GPS-трека", "Просмотр GPX-треков",
        "Точка по азимуту", "Расход топлива", "Запас хода", "Запас энергии",
        "Запасы воды и продуктов", "Бюджет поездки")
    private val warning = "Расчёты автономные и ориентировочные. Не учитывают проходимость, рельеф, погоду и препятствия."

    private fun render(dark: Boolean, suffix: String) {
        val appearance = AppearanceSettings(
            basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL,
            motion = AppearanceMotion.OFF
        )
        var width = 0
        var height = 0
        var density = 0f
        var font = 0f
        var background = Color.Unspecified
        var ink = Color.Unspecified
        var scrollOffset = 0
        var scrollLimit = 0
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        compose.setContent {
            val configuration = LocalConfiguration.current
            val densityInfo = LocalDensity.current
            val scroll = rememberScrollState()
            SideEffect {
                width = configuration.screenWidthDp
                height = configuration.screenHeightDp
                density = densityInfo.density
                font = densityInfo.fontScale
            }
            DikoraAppearanceTheme(darkTheme = dark, appearance = appearance) {
                val scheme = MaterialTheme.colorScheme
                val offset = scroll.value
                val limit = scroll.maxValue
                SideEffect {
                    background = scheme.background
                    ink = scheme.onBackground
                    scrollOffset = offset
                    scrollLimit = limit
                }
                // A background modifier paints pixels but does not supply
                // LocalContentColor. Match the root Scaffold's background and ink.
                Surface(modifier = Modifier.fillMaxSize(), color = scheme.background,
                    contentColor = scheme.onBackground) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text("ПОЛЕВЫЕ КАЛЬКУЛЯТОРЫ", Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            color = scheme.onBackground)
                        Text("Тестовый компонент · без данных и датчиков", Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.bodyMedium, color = scheme.onBackground)
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FieldCalculatorsPanel()
                        }
                    }
                }
            }
        }
        compose.runOnIdle {
            assertEquals(390, width)
            assertEquals(844, height)
            assertEquals(1f, density, 0f)
            assertEquals(1f, font, 0f)
            assertEquals(if (dark) Color(0xFF13231D) else Color(0xFFEDF1F8), background)
            assertEquals(0, scrollOffset)
            assertTrue(scrollLimit > 0 && scrollLimit < Int.MAX_VALUE)
        }
        compose.onAllNodes(button and collapsed and hasClickAction()).assertCountEquals(13)
        compose.onNode(button and collapsed and hasText(labels.first())).assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(56.dp)
        capture("redesign-premium-field-calculators-top-$suffix", background, ink)

        // Only scrolling: no tool header or separate action is clicked.
        for (label in labels) {
            compose.onNode(button and collapsed and hasText(label)).performScrollTo()
                .assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(56.dp)
        }
        val warningNode = compose.onNodeWithText(warning).performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertTrue(scrollOffset > 0) }
        compose.onAllNodes(button and collapsed and hasClickAction()).assertCountEquals(13)
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        compose.waitForIdle()
        capture("redesign-premium-field-calculators-bottom-$suffix", background, ink,
            warningNode.fetchSemanticsNode().boundsInWindow)
    }

    private fun capture(name: String, background: Color, ink: Color, warningBounds: Rect? = null) {
        check(name in names)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height == 844)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                // Real rendered gutters in both frames, not a color-token-only
                // assertion. The warning inherits the actual Surface ink.
                for (y in listOf(211, 422, 633)) {
                    assertEquals("Native left gutter", background.toArgb(), bitmap.getPixel(8, y))
                    assertEquals("Native right gutter", background.toArgb(), bitmap.getPixel(381, y))
                }
                if (warningBounds != null) {
                    val origin = IntArray(2)
                    view.getLocationInWindow(origin)
                    val left = (warningBounds.left - origin[0]).roundToInt()
                    val top = (warningBounds.top - origin[1]).roundToInt()
                    val right = (warningBounds.right - origin[0]).roundToInt()
                    val bottom = (warningBounds.bottom - origin[1]).roundToInt()
                    assertTrue("Warning bounds inside actual decor", left >= 0 && top >= 0 &&
                        right > left && bottom > top && right <= view.width && bottom <= view.height)
                    val expected = ink.toArgb()
                    var foundInk = false
                    for (py in top until bottom) for (px in left until right) {
                        val pixel = bitmap.getPixel(px, py)
                        if ((pixel ushr 24) == 255 && listOf(0, 8, 16).all { shift ->
                                abs(((pixel ushr shift) and 255) - ((expected ushr shift) and 255)) <= 2
                            }) foundInk = true
                    }
                    assertTrue("Actual warning ink matches onBackground", foundInk)
                }
                val palette = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    palette.add(bitmap.getPixel(x, y))
                }
                check(palette.size >= 6)
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        val names = setOf(
            "redesign-premium-field-calculators-top-light", "redesign-premium-field-calculators-bottom-light",
            "redesign-premium-field-calculators-top-dark", "redesign-premium-field-calculators-bottom-dark"
        )
    }
}
