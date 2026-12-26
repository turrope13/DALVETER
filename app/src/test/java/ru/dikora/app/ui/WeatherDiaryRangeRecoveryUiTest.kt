package ru.dikora.app.ui

import android.app.DatePickerDialog
import android.content.Context
import android.content.DialogInterface
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherDiaryRangeRecoveryUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun invertedDatesExplainNoResultAndSwapPreservesOtherFilters() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val timestamp = LocalDate.of(2026, 7, 15).atTime(12, 0)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val records = listOf(
            WeatherObservation(id = "target", observedAt = timestamp, comment = "Проверка выбранной записи"),
            WeatherObservation(id = "other", observedAt = timestamp, comment = "Другая запись")
        )
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(emptyList(), records)
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("Filtering must not modify the diary")
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context))
        compose.setContent { DikoraTheme(darkTheme = false) {
            WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(), onOpenMapPlace = {}, onBack = {})
        } }
        compose.onNodeWithText("Дневник").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000L) { compose.onAllNodesWithText("Проверка выбранной записи").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Поиск по месту и заметке").performTextInput("выбранной")
        pick("Дата с", 20)
        pick("Дата по", 10)
        compose.onNodeWithText("Начальная дата позже конечной.").assertExists()
        compose.onNodeWithText("Наблюдения не найдены").assertDoesNotExist()
        compose.onNodeWithText("Поменять даты местами").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Проверка выбранной записи").assertExists()
        compose.onNodeWithText("Другая запись").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
    fun diaryDateFiltersMatchWidthAndHeightAt390() = checkDateFilterLayout(390, 844, stacked = false, fontScale = 1f)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun diaryDateFiltersStackAt320And200Percent() = checkDateFilterLayout(320, 760, stacked = true, fontScale = 2f)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w844dp-h390dp-land-mdpi", fontScale = 1f)
    fun diaryDateFiltersMatchWidthAndHeightInLandscape() = checkDateFilterLayout(844, 390, stacked = false, fontScale = 1f)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w844dp-h390dp-land-mdpi", fontScale = 2f)
    fun diaryDateFiltersStackInLandscapeAt200Percent() = checkDateFilterLayout(844, 390, stacked = true, fontScale = 2f)

    private fun checkDateFilterLayout(width: Int, height: Int, stacked: Boolean, fontScale: Float) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(emptyList(), emptyList())
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("Date layout/filter controls must not modify the diary")
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context))
        var measuredWidth = 0
        var measuredHeight = 0
        var measuredFont = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val density = LocalDensity.current
            SideEffect {
                measuredWidth = configuration.screenWidthDp
                measuredHeight = configuration.screenHeightDp
                measuredFont = density.fontScale
            }
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(), onOpenMapPlace = {}, onBack = {})
            }
        }
        compose.runOnIdle {
            assertEquals(width, measuredWidth)
            assertEquals(height, measuredHeight)
            assertEquals(fontScale, measuredFont, 0f)
        }
        compose.onNodeWithText("Дневник").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000L) { compose.onAllNodesWithText("Погодный дневник").fetchSemanticsNodes().size == 1 }
        checkDatePair("Дата с", "Дата по", stacked, fontScale)
        compose.onNode(hasText("Дата с") and hasClickAction()).performScrollTo().assertIsDisplayed()
        pick("Дата с", 20)
        checkDatePair("С 2026-07-20", "Дата по", stacked, fontScale)
        compose.onNode(hasText("Дата по") and hasClickAction()).performScrollTo().assertIsDisplayed()
        pick("Дата по", 25)
        checkDatePair("С 2026-07-20", "По 2026-07-25", stacked, fontScale)
        compose.onNode(hasText("Сбросить") and hasClickAction()).performScrollTo()
            .assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).performClick()
        checkDatePair("Дата с", "Дата по", stacked, fontScale)
        println("WEATHER_DATE_ALIGNMENT_OK width=$width height=$height stacked=$stacked font=$fontScale")
    }

    private fun checkDatePair(from: String, to: String, stacked: Boolean, fontScale: Float) {
        val first = compose.onNode(hasText(from) and hasClickAction()).assertExists()
        val second = compose.onNode(hasText(to) and hasClickAction()).assertExists()
        // Prove both controls can be reached even with a short landscape viewport.
        // Do not impose the new geometry until the original controls are reachable.
        first.performScrollTo().assertIsDisplayed().assertIsEnabled()
        second.performScrollTo().assertIsDisplayed().assertIsEnabled()
        // Measure both at the same final scroll position; unclipped bounds retain their layout.
        val a = first.getUnclippedBoundsInRoot()
        val b = second.getUnclippedBoundsInRoot()
        if (stacked) {
            assertEquals("WEATHER_DATE_STACK_LEFT", a.left.value, b.left.value, 1f)
            assertEquals("WEATHER_DATE_STACK_RIGHT", a.right.value, b.right.value, 1f)
            assertTrue("WEATHER_DATE_STACK_FULL_WIDTH", (a.right-a.left) >= 260.dp)
            assertEquals("WEATHER_DATE_STACK_GAP", 6f, (b.top-a.bottom).value, 1f)
        } else {
            assertEquals("WEATHER_DATE_PAIR_WIDTH", (a.right-a.left).value, (b.right-b.left).value, 1f)
            assertEquals("WEATHER_DATE_PAIR_TOP", a.top.value, b.top.value, 1f)
            assertEquals("WEATHER_DATE_PAIR_BOTTOM", a.bottom.value, b.bottom.value, 1f)
            assertEquals("WEATHER_DATE_PAIR_GAP", 6f, (b.left-a.right).value, 1f)
        }
        for (label in listOf(from, to)) {
            val button = compose.onNode(hasText(label) and hasClickAction()).performScrollTo()
                .assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
            val textNode = compose.onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed()
            val buttonBounds = button.getUnclippedBoundsInRoot()
            val textBounds = textNode.getUnclippedBoundsInRoot()
            assertEquals("WEATHER_DATE_LABEL_BUTTON_CENTER",
                (buttonBounds.left.value+buttonBounds.right.value)/2f, (textBounds.left.value+textBounds.right.value)/2f, 1.5f)
            val layoutResults = mutableListOf<TextLayoutResult>()
            textNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                assertTrue(action(layoutResults))
            }
            val layout = layoutResults.single()
            assertEquals(fontScale, layout.layoutInput.density.fontScale, 0f)
            assertTrue("WEATHER_DATE_LABEL_NOT_CLIPPED", !layout.didOverflowWidth && !layout.didOverflowHeight &&
                layout.lineCount > 0 && (0 until layout.lineCount).none(layout::isLineEllipsized))
            assertEquals(label.length, layout.getLineEnd(layout.lineCount-1, visibleEnd = true))
            // Prove actual centered lines rather than inspecting TextAlign metadata.
            for (line in 0 until layout.lineCount) {
                val lineCenter = (layout.getLineLeft(line) + layout.getLineRight(line)) / 2f
                assertEquals("WEATHER_DATE_LABEL_LINE_CENTER", layout.multiParagraph.width / 2f, lineCenter, 1.5f)
            }
        }
    }

    private fun pick(label: String, day: Int) {
        compose.onNodeWithText(label).performSemanticsAction(SemanticsActions.OnClick)
        compose.runOnIdle {
            val picker = ShadowDialog.getLatestDialog() as DatePickerDialog
            picker.datePicker.updateDate(2026, 6, day)
            picker.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        }
    }
}
