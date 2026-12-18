package ru.dikora.app.ui

import android.app.Application
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.TripResourceProfile
import ru.dikora.app.ui.screens.GearKitInventoryCandidateRow
import ru.dikora.app.ui.screens.PlannerResourcePanel
import ru.dikora.app.ui.theme.DikoraTheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigDecimal
import java.security.MessageDigest

/** Synthetic Compose captures. Never installs the app or opens user storage. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w840dp-h1000dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerGearVisualMatrixTest {
    @get:Rule val compose = createComposeRule()
    private val output = System.getProperty("dalveter.screenshotDir")?.let { File(it, "planner-gear") }

    private data class Frame(val orientation: String, val width: Int, val height: Int, val scale: Int)
    private val frames = listOf(100, 200).flatMap { scale ->
        listOf(Frame("portrait", 360, 760, scale), Frame("landscape", 760, 360, scale))
    }
    private val plan = PlannerPlan("fixture-plan", "Тестовый выезд", PlannerTripType.REST,
        1_800_000_000_000L, 240, null, "", "", PlannerStatus.PLANNED,
        emptyList(), emptyList(), emptyList(), 1L, 1L).copy(resourceProfile = TripResourceProfile(
        participants = 4, waterRate = BigDecimal("1.5"), foodRate = BigDecimal("0.7"),
        costRate = BigDecimal("350"), reservePercent = 10, waterStock = BigDecimal("2"),
        foodStock = BigDecimal("1"), budgetStock = BigDecimal("1200"), fixedCost = BigDecimal("250")))
    private val gear = listOf(
        item("fixture-lamp", "Налобный фонарь", GearCondition.REPAIR, 2),
        item("fixture-map", "Бумажная карта маршрута", GearCondition.WORN, 0)
    )

    @Test fun plannerLight() = exercise(planner = true, dark = false)
    @Test fun plannerDark() = exercise(planner = true, dark = true)
    @Test fun gearLight() = exercise(planner = false, dark = false)
    @Test fun gearDark() = exercise(planner = false, dark = true)

    private fun exercise(planner: Boolean, dark: Boolean) {
        val surface = (if (planner) "planner" else "gear") + (if (dark) "-dark" else "-light")
        val current = mutableStateOf(frames.first())
        val table = mutableListOf("file\torientation\twidth\theight\tscale\tlayouts\toverflow\tcolors\tsha256")
        val violations = mutableListOf<String>()
        var emittedSaves = 0
        lateinit var host: android.view.View
        compose.setContent {
            host = LocalView.current
            val frame = current.value
            val font = frame.scale / 100f
            val config = Configuration(LocalConfiguration.current).apply {
                orientation = if (frame.orientation == "portrait") Configuration.ORIENTATION_PORTRAIT
                    else Configuration.ORIENTATION_LANDSCAPE
                screenWidthDp = frame.width
                screenHeightDp = frame.height
                smallestScreenWidthDp = minOf(frame.width, frame.height)
                fontScale = font
            }
            CompositionLocalProvider(LocalDensity provides Density(1f, font), LocalConfiguration provides config) {
                key(frame.orientation, frame.scale) {
                    DikoraTheme(darkTheme = dark) {
                        Box(Modifier.size(frame.width.dp, frame.height.dp).testTag("planner-gear-viewport")) {
                            Surface(Modifier.fillMaxSize()) {
                                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
                                    if (planner) {
                                        PlannerResourcePanel(plan, saving = false) { _, _ -> emittedSaves++ }
                                    } else {
                                        val picked = remember { mutableStateOf(emptySet<String>()) }
                                        gear.forEach { item ->
                                            GearKitInventoryCandidateRow(item, item.id in picked.value) { checked ->
                                                picked.value = if (checked) picked.value + item.id else picked.value - item.id
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            for (frame in frames) {
                compose.runOnIdle { current.value = frame }
                compose.waitForIdle()
                val viewport = compose.onNodeWithTag("planner-gear-viewport")
                viewport.assertWidthIsEqualTo(frame.width.dp).assertHeightIsEqualTo(frame.height.dp)
                if (planner) checkPlanner() else checkGear()
                compose.waitForIdle()
                val name = "$surface-${frame.orientation}-${frame.scale}.png"
                val layouts = visibleTextLayouts()
                val overflow = layouts.filter { layout ->
                    layout.multiParagraph.didExceedMaxLines ||
                        layout.multiParagraph.height > layout.size.height + 1f ||
                        (0 until layout.lineCount).any { i ->
                            layout.isLineEllipsized(i) || layout.getLineRight(i) - layout.getLineLeft(i) > layout.size.width + 1f
                        }
                }
                assertTrue("$name lacks measurable visible text", layouts.size >= 4)
                overflow.forEach { violations += "$name: ${it.layoutInput.text.text.take(80)} (size=${it.size})" }
                val bitmap = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
                val rendered = try {
                    compose.runOnIdle { host.draw(Canvas(bitmap)) }
                    val colors = mutableSetOf<Int>()
                    var opaque = 0
                    var samples = 0
                    for (y in 0 until bitmap.height step 4) for (x in 0 until bitmap.width step 4) {
                        val pixel = bitmap.getPixel(x, y)
                        colors += pixel
                        if (Color.alpha(pixel) == 255) opaque++
                        samples++
                    }
                    assertTrue("$name is blank or unexpectedly transparent",
                        colors.size >= 8 && opaque >= samples * 9 / 10)
                    val bytes = ByteArrayOutputStream().use { stream ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                        stream.toByteArray()
                    }
                    colors.size to bytes
                } finally {
                    bitmap.recycle()
                }
                val hash = MessageDigest.getInstance("SHA-256").digest(rendered.second).joinToString("") {
                    "%02x".format(it.toInt() and 0xff)
                }
                val row = listOf(name, frame.orientation, frame.width, frame.height, frame.scale, layouts.size,
                    overflow.size, rendered.first, hash).joinToString("\t")
                table += row
                println("DALVETER_VISUAL_FRAME\t$row")
                output?.let { dir ->
                    dir.mkdirs()
                    File(dir, name).writeBytes(rendered.second)
                }
            }
            assertEquals("No change was saved", 0, emittedSaves)
            assertTrue(violations.joinToString("\n"), violations.isEmpty())
        } finally {
            output?.let { dir ->
                dir.mkdirs()
                File(dir, "$surface.tsv").writeText(table.joinToString("\n", postfix = "\n"))
                File(dir, "$surface-overflow.txt").writeText(violations.joinToString("\n"))
            }
        }
    }

    private fun checkPlanner() {
        compose.onNodeWithText("Рассчитать ресурсы группы").assertIsDisplayed().performClick()
        val participants = compose.onNode(hasSetTextAction() and hasText("Участников (1–1000)"))
        participants.performScrollTo().assertTextContains("4").performTextReplacement("5")
        compose.onNodeWithText("Сохранить параметры ресурсов").performScrollTo().assertIsEnabled().assertIsDisplayed()
        compose.onNodeWithText("Плановое окончание:", substring = true).performScrollTo().assertIsDisplayed()
        participants.assertTextContains("5")
    }

    private fun checkGear() {
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
        val first = compose.onNode(hasText(gear[0].name) and isToggleable() and role)
        val second = compose.onNode(hasText(gear[1].name) and isToggleable() and role)
        compose.onAllNodes(isToggleable(), useUnmergedTree = true).assertCountEquals(2)
        first.assertIsDisplayed().assertIsOff().performClick().assertIsOn()
        second.assertIsOff()
        compose.onNodeWithText("Учтено: 2 шт.", substring = true).assertExists()
        compose.onNodeWithText("Нет в наличии", substring = true).assertExists()
        compose.onNodeWithText("Состояние: Требует ремонта").assertExists()
        compose.onNodeWithText("Состояние: Изношенное").assertExists()
    }

    private fun visibleTextLayouts(): List<TextLayoutResult> {
        val nodes = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true).fetchSemanticsNodes()
        return buildList {
            compose.runOnIdle {
                nodes.filterNot { it.boundsInRoot.isEmpty }.forEach { node ->
                    node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(this)
                }
            }
        }
    }

    private fun item(id: String, name: String, condition: GearCondition, quantity: Int) =
        GearItem(id, name, GearCategory.CAMPING, GearDirection.UNIVERSAL, null, null, null, null,
            condition, null, quantity, "", "", 1L, 1L)
}
