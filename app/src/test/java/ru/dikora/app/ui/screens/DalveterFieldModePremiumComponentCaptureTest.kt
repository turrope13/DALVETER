package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.R
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.DikoraExpeditionHeader
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.DikoraTokens

/** Isolated specimen of the actual shared production components used by FieldModeScreen.
 * This deliberately is NOT a full FieldMode screen, root navigation, or a representation of
 * live trip state. FieldMode's private compass has a sensor-registration DisposableEffect;
 * neither that screen nor any part of its repository/location/trip behavior is instantiated.
 * Application::class avoids application startup; all appearance settings are local arguments.
 * Existing local image assets only; no permissions, sensors, coordinates, network, actions. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f,
    application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterFieldModePremiumComponentCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun fieldModeComponentsPearlLight() = render(false, "light")
    @Test fun fieldModeComponentsNatureDark() = render(true, "dark")

    private fun render(dark: Boolean, suffix: String) {
        val appearance = AppearanceSettings(
            basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL,
            iconStyle = AppearanceIconStyle.ROUNDED,
            glassMode = AppearanceGlassMode.FROST,
            glassIntensity = 75,
            cardShape = AppearanceCardShape.ROUNDED,
            density = AppearanceDensity.COMPACT,
            motion = AppearanceMotion.OFF,
        )
        val noAction: () -> Unit = { error("Component specimen must not navigate or activate a field action") }
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        var width = 0
        var height = 0
        var density = 0f
        var font = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val localDensity = LocalDensity.current
            SideEffect {
                width = configuration.screenWidthDp; height = configuration.screenHeightDp
                density = localDensity.density; font = localDensity.fontScale
            }
            DikoraAppearanceTheme(darkTheme = dark, appearance = appearance) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(CAPTION, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        // Exact production arguments from FieldModeScreen; replaced callbacks, no screen.
                        DikoraExpeditionHeader(assetPath = "visual/bg_taiga_lake_sunrise.webp",
                            title = "Полевой режим", subtitle = "Маршрут, задачи и безопасность в пути",
                            icon = Icons.Rounded.Explore, onBack = noAction)
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DikoraAssetImage(assetPath = "images/hunting_hero.jpg",
                                contentDescription = "Полевой режим", modifier = Modifier.fillMaxWidth().height(110.dp),
                                shape = DikoraTokens.cardRadius, fallbackIcon = Icons.Rounded.Explore)
                            Text(EMPTY_CONTEXT_COPY, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            // Individual production button specimens, not a reconstruction of private FieldActionPair.
                            DikoraPrimaryButton(onClick = noAction, modifier = Modifier.fillMaxWidth()) {
                                DalveterAssetIcon(R.drawable.dv_tabler_calendar)
                                Text("Создать план")
                            }
                            OutlinedButton(onClick = noAction,
                                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight),
                                shape = DikoraTokens.controlRadius) {
                                DalveterAssetIcon(R.drawable.dv_tabler_route)
                                Text("Начать выезд")
                            }
                            Text(NOT_EXECUTED, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(390, width); assertEquals(844, height)
            assertEquals(1f, density, 0f); assertEquals(1f, font, 0f)
        }
        assertCompleteText(CAPTION)
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and hasText("Полевой режим"),
            useUnmergedTree = true).assertIsDisplayed()
        assertCompleteText("Полевой режим")
        assertCompleteText("Маршрут, задачи и безопасность в пути")
        assertCompleteText(EMPTY_CONTEXT_COPY)
        assertCompleteText(NOT_EXECUTED)
        val back = compose.onNodeWithContentDescription("Назад").assertIsDisplayed().assertIsEnabled()
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        assertUnclipped(back, "Back specimen")
        // The production local-image fallback's semantics belong to a small icon; require the full
        // 110dp image semantics to appear instead of capturing the transient placeholder.
        val image = compose.onNodeWithContentDescription("Полевой режим", useUnmergedTree = true)
        compose.waitUntil(20_000L) {
            compose.onAllNodesWithContentDescription("Полевой режим", useUnmergedTree = true)
                .fetchSemanticsNodes().size == 1 && runCatching {
                    val box = image.getUnclippedBoundsInRoot()
                    kotlin.math.abs((box.bottom - box.top).value - 110f) < 1f
                }.getOrDefault(false)
        }
        image.assertIsDisplayed().assertHeightIsEqualTo(110.dp).assertWidthIsEqualTo(358.dp)
        assertUnclipped(image, "Local image specimen")
        val buttons = listOf("Создать план", "Начать выезд").map { label ->
            assertCompleteText(label)
            val node = compose.onNode(hasText(label) and hasClickAction()).assertIsDisplayed().assertIsEnabled()
                .assertHeightIsAtLeast(48.dp).assertWidthIsEqualTo(358.dp)
            assertUnclipped(node, "Action specimen")
            node.getUnclippedBoundsInRoot()
        }
        assertEquals(buttons[0].left.value, buttons[1].left.value, 1f)
        assertEquals(buttons[0].right.value, buttons[1].right.value, 1f)
        assertTrue(buttons[0].bottom <= buttons[1].top)
        // No performClick/performTouchInput/navigation; callbacks must remain unexecuted.
        capture("redesign-premium-field-mode-components-$suffix")
    }

    private fun assertCompleteText(text: String) {
        val matcher = hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val node = compose.onNode(matcher, useUnmergedTree = true).assertIsDisplayed()
        assertUnclipped(node, "Text")
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val result = layouts.single()
        assertEquals(text, result.layoutInput.text.text)
        assertEquals(1f, result.layoutInput.density.fontScale, 0f)
        assertFalse(result.didOverflowHeight || (0 until result.lineCount).any(result::isLineEllipsized))
        assertFalse((0 until result.lineCount).any { line -> result.getLineRight(line) - result.getLineLeft(line) > result.size.width + 1f })
        assertTrue(result.lineCount > 0)
        assertEquals(text.length, result.getLineEnd(result.lineCount - 1, visibleEnd = true))
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height == 844 && view.resources.displayMetrics.densityDpi == 160)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val colors = mutableSetOf<Int>()
                for (y in 0 until bitmap.height step 12) for (x in 0 until bitmap.width step 12) colors += bitmap.getPixel(x, y)
                check(colors.size >= 24) { "Blank or incomplete component specimen capture" }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        const val CAPTION = "Изолированный образец компонентов полевого режима — не полный экран"
        const val EMPTY_CONTEXT_COPY = "Здесь появится поездка, связанная с существующими записями. Ничего не создаётся автоматически."
        const val NOT_EXECUTED = "Без подключения датчиков или действий."
        val CAPTURE_NAMES = setOf("redesign-premium-field-mode-components-light", "redesign-premium-field-mode-components-dark")
    }
}
