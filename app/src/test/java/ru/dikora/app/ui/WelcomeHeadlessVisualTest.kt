package ru.dikora.app.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.ui.theme.DikoraPalette
import java.io.File

/** Synthetic first-run rendering. No account, network, device, or guest admission action. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w840dp-h1200dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WelcomeHeadlessVisualTest {
    @get:Rule val compose = createComposeRule()
    private data class Viewport(val width: Int, val height: Int, val font: Int)

    @Test fun welcomeLight() = exercise(false)
    @Test fun welcomeDark() = exercise(true)

    private fun exercise(dark: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalStore(context)
        val originalWelcome = store.hasCompletedWelcome
        val originalTheme = store.isDarkTheme
        val axes = listOf(Viewport(360, 760, 100), Viewport(360, 760, 200),
            Viewport(760, 360, 100), Viewport(760, 360, 200))
        val viewport = mutableStateOf(axes.first())
        val output = System.getProperty("dalveter.screenshotDir")?.let { File(it, "welcome") }
        output?.let { check(it.isDirectory || it.mkdirs()) }
        val theme = if (dark) "dark" else "light"
        val rows = mutableListOf("file\twidth\theight\tscale\ttexts\toverflow")
        store.hasCompletedWelcome = false
        store.isDarkTheme = dark
        try {
            lateinit var host: android.view.View
            compose.setContent {
                host = LocalView.current
                val size = viewport.value
                val orientation = if (size.width > size.height) Configuration.ORIENTATION_LANDSCAPE
                    else Configuration.ORIENTATION_PORTRAIT
                val config = Configuration(LocalConfiguration.current).apply {
                    screenWidthDp = size.width
                    screenHeightDp = size.height
                    smallestScreenWidthDp = minOf(size.width, size.height)
                    this.orientation = orientation
                    fontScale = size.font / 100f
                }
                CompositionLocalProvider(LocalDensity provides Density(1f, size.font / 100f), LocalConfiguration provides config) {
                    Box(Modifier.size(size.width.dp, size.height.dp)) { DikoraApp() }
                }
            }
            for (size in axes) {
                compose.runOnIdle { viewport.value = size }
                val guestLabel = "Продолжить как гость"
                compose.waitUntil(20_000) { compose.onAllNodesWithText(guestLabel).fetchSemanticsNodes().isNotEmpty() }
                for (label in listOf("DALVETER", "Подготовьтесь к пути")) {
                    val labelNode = compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
                    val textLayouts = mutableListOf<TextLayoutResult>()
                    labelNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                        check(it(textLayouts)) { "No rendered text layout for $label" }
                    }
                    val color = textLayouts.single().layoutInput.style.color
                    assertTrue("Unspecified text color in $label", color.isSpecified)
                    val background = if (dark) DikoraPalette.DarkBackground else DikoraPalette.WarmIvory
                    val hi = maxOf(color.luminance(), background.luminance())
                    val lo = minOf(color.luminance(), background.luminance())
                    val contrast = (hi + 0.05f) / (lo + 0.05f)
                    println("WELCOME_CONTRAST theme=$theme size=$size label=$label ratio=$contrast")
                    assertTrue("$label contrast $contrast below 4.5:1 in $theme", contrast >= 4.5f)
                }
                val guest = compose.onNode(hasText(guestLabel) and hasClickAction())
                guest.performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                val nodes = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                    useUnmergedTree = true).fetchSemanticsNodes()
                val layouts = mutableListOf<TextLayoutResult>()
                compose.runOnIdle {
                    for (node in nodes) if (!node.boundsInRoot.isEmpty) {
                        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
                    }
                }
                assertTrue("At least two measured visible labels", layouts.size >= 2)
                val overflow = layouts.count { layout ->
                    layout.multiParagraph.didExceedMaxLines ||
                        layout.multiParagraph.height > layout.size.height + 1f ||
                        (0 until layout.lineCount).any { line ->
                            layout.isLineEllipsized(line) ||
                                layout.getLineRight(line) - layout.getLineLeft(line) > layout.size.width + 1f
                        }
                }
                val filename = "welcome-$theme-${size.width}x${size.height}-${size.font}.png"
                rows += listOf(filename, size.width, size.height, size.font, layouts.size, overflow).joinToString("\t")
                if (output != null) {
                    output.mkdirs()
                    val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
                    try {
                        compose.runOnIdle { host.draw(Canvas(bitmap)) }
                        File(output, filename).outputStream().use {
                            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                    } finally { bitmap.recycle() }
                }
                assertTrue("Visible label clipping in $filename", overflow == 0)
                assertFalse("Inspection must not admit the guest", store.hasCompletedWelcome)
            }
        } finally {
            store.hasCompletedWelcome = originalWelcome
            store.isDarkTheme = originalTheme
            output?.let { File(it, "welcome-$theme.tsv").writeText(rows.joinToString("\n") + "\n") }
        }
    }
}
