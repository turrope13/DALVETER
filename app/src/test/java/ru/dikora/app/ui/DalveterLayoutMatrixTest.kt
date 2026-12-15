package ru.dikora.app.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import android.graphics.Canvas
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.ui.screens.FieldCalculatorsPanel
import ru.dikora.app.ui.theme.DikoraTheme
import java.io.File

/** Real Compose layouts with Robolectric native graphics. Does not emulate device performance. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w840dp-h1200dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterLayoutMatrixTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val output = System.getProperty("dalveter.screenshotDir")?.let(::File)
    private data class Viewport(val width: Int, val scale: Int) {
        val height get() = when (width) { 320 -> 640; 360 -> 760; 390 -> 844; 480 -> 900; else -> 1000 }
    }

    @Test fun fieldLight() = exercise(field = true, dark = false)
    @Test fun fieldDark() = exercise(field = true, dark = true)
    @Test fun homeLight() = exercise(field = false, dark = false)
    @Test fun homeDark() = exercise(field = false, dark = true)

    private fun exercise(field: Boolean, dark: Boolean) {
        val name = (if (field) "field" else "home") + (if (dark) "-dark" else "-light")
        val store = LocalStore(context)
        val originalWelcome = store.hasCompletedWelcome
        val originalTheme = store.isDarkTheme
        store.hasCompletedWelcome = true
        store.isDarkTheme = dark
        val sizes = listOf(320, 360, 390, 480, 600, 840).flatMap { width ->
            listOf(100, 125, 150, 200).map { Viewport(width, it) }
        }
        val viewport = mutableStateOf(sizes.first())
        val table = mutableListOf("width\theight\tscale\ttexts\toverflow")
        val violations = mutableListOf<String>()
        try {
            lateinit var host: android.view.View
            compose.setContent {
                host = LocalView.current
                val size = viewport.value
                val scale = size.scale / 100f
                val config = Configuration(LocalConfiguration.current).apply {
                    screenWidthDp = size.width
                    screenHeightDp = size.height
                    smallestScreenWidthDp = size.width
                    fontScale = scale
                }
                CompositionLocalProvider(
                    LocalDensity provides Density(1f, scale),
                    LocalConfiguration provides config
                ) {
                    Box(Modifier.size(size.width.dp, size.height.dp).testTag("viewport")) {
                        if (field) {
                            DikoraTheme(darkTheme = dark) {
                                Surface(Modifier.fillMaxSize()) {
                                    Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                                        FieldCalculatorsPanel()
                                    }
                                }
                            }
                        } else DikoraApp()
                    }
                }
            }
            if (!field) {
                compose.waitUntil(15000) {
                    compose.onAllNodes(androidx.compose.ui.test.hasTestTag("home-journal-CREATE"))
                        .fetchSemanticsNodes().isNotEmpty()
                }
            }
            compose.mainClock.advanceTimeBy(600)
            compose.waitForIdle()
            for (size in sizes) {
                compose.runOnIdle { viewport.value = size }
                compose.waitForIdle()
                val view = compose.onNodeWithTag("viewport")
                view.assertWidthIsEqualTo(size.width.dp).assertHeightIsEqualTo(size.height.dp)
                val nodes = compose.onAllNodes(
                    SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                    useUnmergedTree = true
                ).fetchSemanticsNodes()
                val layouts = mutableListOf<TextLayoutResult>()
                compose.runOnIdle {
                    for (node in nodes) {
                        if (node.boundsInRoot.isEmpty) continue
                        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
                    }
                }
                // Compose rounds fractional paragraph metrics to integer pixels.
                val overflow = layouts.filter { layout ->
                    layout.multiParagraph.didExceedMaxLines ||
                        layout.multiParagraph.height > layout.size.height + 1f ||
                        (0 until layout.lineCount).any { line ->
                            layout.isLineEllipsized(line) ||
                                // A centered line has a nonzero origin inside its parent.
                                layout.getLineRight(line) - layout.getLineLeft(line) > layout.size.width + 1f ||
                                (layout.layoutInput.text.text == "Офлайн-карты" &&
                                    layout.getLineEnd(line, visibleEnd = true) - layout.getLineStart(line) == 1) ||
                                layout.getLineLeft(line) < -1f
                        }
                }.map { "${it.size} h=${it.multiParagraph.height} left=${it.getLineLeft(0)} right=${it.getLineRight(0)} exceeded=${it.multiParagraph.didExceedMaxLines} ellipsis=${it.isLineEllipsized(0)} ${it.layoutInput.text.text.take(70)}" }
                val label = "$name-${size.width}-${size.scale}"
                assertTrue("$label has an empty layout", layouts.size >= 4)
                table += listOf(size.width, size.height, size.scale, layouts.size, overflow.size).joinToString("\t")
                for (text in overflow) violations += "$label: $text"
                if (output != null) {
                    output.mkdirs()
                    val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
                    compose.runOnIdle { host.draw(Canvas(bitmap)) }
                    assertEquals(size.width, bitmap.width)
                    assertEquals(size.height, bitmap.height)
                    File(output, "$label.png").outputStream().use {
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                    bitmap.recycle()
                }
            }
            assertTrue(violations.take(10).joinToString("\n"), violations.isEmpty())
        } finally {
            store.isDarkTheme = originalTheme
            store.hasCompletedWelcome = originalWelcome
            output?.let {
                it.mkdirs()
                File(it, "$name.tsv").writeText(table.joinToString("\n") + "\n")
                File(it, "$name-overflow.txt").writeText(violations.joinToString("\n"))
            }
        }
    }
}
