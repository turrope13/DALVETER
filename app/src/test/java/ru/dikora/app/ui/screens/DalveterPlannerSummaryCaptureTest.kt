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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Actual Planner workspace summary components, with explicitly labeled synthetic data.
 * Neither the complete PlannerScreen nor any personal records, routes or calendar actions are opened. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f,
    application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterPlannerSummaryCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun plannerSummaryLight() = render(false, "redesign-planner-summary-light")
    @Test fun plannerSummaryDark() = render(true, "redesign-planner-summary-dark")

    private fun render(dark: Boolean, name: String) {
        val appearance = AppearanceSettings(basePalette = AppearanceBasePalette.NEUTRAL,
            iconStyle = AppearanceIconStyle.ROUNDED, cardShape = AppearanceCardShape.ROUNDED,
            density = AppearanceDensity.COMPACT, motion = AppearanceMotion.OFF)
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        var width = 0
        var height = 0
        var density = 0f
        var font = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val localDensity = LocalDensity.current
            SideEffect {
                width = configuration.screenWidthDp
                height = configuration.screenHeightDp
                density = localDensity.density
                font = localDensity.fontScale
            }
            DikoraAppearanceTheme(darkTheme = dark, appearance = appearance) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 16.dp, vertical = 12.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(CAPTION, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PlannerWorkspaceSummaryFrame(expanded = true, onToggle = { error("Capture must not navigate or toggle") }) {
                            PlannerWorkspaceSummaryMetrics(METRICS)
                            DETAILS.forEachIndexed { index, text ->
                                Text(text, style = MaterialTheme.typography.bodySmall,
                                    color = if (index == DETAILS.lastIndex) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(390, width)
            assertEquals(844, height)
            assertEquals(1f, density, 0f)
            assertEquals(1f, font, 0f)
        }
        assertCompleteText(CAPTION)
        val frame = compose.onNodeWithTag("planner-summary").assertIsDisplayed().assertWidthIsEqualTo(358.dp)
        assertUnclipped(frame, "Expanded summary")
        compose.onNodeWithTag("planner-summary-badge", useUnmergedTree = true).assertIsDisplayed()
            .assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp).assert(hasClickAction().not())
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and hasText("Мои путешествия"),
            useUnmergedTree = true).assertIsDisplayed()
        assertCompleteText("Мои путешествия")
        val toggle = compose.onNodeWithTag("planner-summary-toggle").assertIsDisplayed().assertIsEnabled()
            .assertHasClickAction().assertHeightIsAtLeast(48.dp)
        assertUnclipped(toggle, "Disclosure")
        assertCompleteText("Свернуть", hasAnyAncestor(hasTestTag("planner-summary-toggle")))
        val boxes = METRICS.mapIndexed { index, (label, value) ->
            val tag = hasTestTag("planner-summary-metric-$index")
            val node = compose.onNode(tag, useUnmergedTree = true).assertIsDisplayed()
            assertUnclipped(node, "Metric")
            assertCompleteText(label, hasAnyAncestor(tag))
            assertCompleteText(value, hasAnyAncestor(tag))
            node.getUnclippedBoundsInRoot()
        }
        boxes.chunked(2).forEach { (first, second) ->
            assertEquals((first.right - first.left).value, (second.right - second.left).value, 1f)
            assertEquals(first.top.value, second.top.value, 1f)
            assertEquals(first.bottom.value, second.bottom.value, 1f)
            assertTrue(first.right <= second.left)
        }
        assertTrue(boxes[0].bottom <= boxes[2].top)
        DETAILS.forEach { assertCompleteText(it) }
        // Every metric and detailed line must fit this one viewport. No scroll or stitched evidence.
        capture(name)
    }

    private fun assertCompleteText(text: String, scope: SemanticsMatcher? = null) {
        val matcher = hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val node = compose.onNode(if (scope == null) matcher else matcher and scope, useUnmergedTree = true)
            .assertIsDisplayed()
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
            check(view.width == 390 && view.height == 844) { "Expected exact 390x844 host" }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    sampledColors.add(bitmap.getPixel(x, y))
                }
                check(sampledColors.size >= 6) { "Capture has insufficient pixel variation" }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        const val CAPTION = "Синтетические данные · сводка планировщика"
        val METRICS = listOf("Всего планов" to "3", "Текущие и ближайшие" to "2", "Завершённые" to "1", "Подготовка" to "—")
        val DETAILS = listOf(
            "3 планов · текущие и ближайшие: 2 · запланировано 2 · завершено 1 · отменено 0",
            "Черновики 0 · подготовка 0 · в процессе 0",
            "0 завершённых планов связаны с фактическими выездами · выездов JOURNAL: 0",
            "Без места: 1 · прогресс подготовки неизвестен (GEAR или локальные отметки недоступны)",
            "Рыбалка 2 · охота 0 · отдых 1",
        )
        val CAPTURE_NAMES = setOf("redesign-planner-summary-light", "redesign-planner-summary-dark")
    }
}
