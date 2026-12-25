package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.ui.theme.DikoraTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h1000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerCalendarCompactUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>(effectContext = StandardTestDispatcher())

    @Test fun rightmostDateIsReachableAndNextMonthSelectionIsVisibleAtDoubleFont() {
        content(LocalDate.of(2027, 1, 1))
        compose.onNodeWithText("Проведите по календарю влево или вправо, чтобы увидеть все дни.").assertIsDisplayed()
        compose.onNodeWithContentDescription("воскресенье, 31 января 2027 · Планов: 2")
            .performScrollTo().performClick().assertIsSelected()
        assertWholeTarget("воскресенье, 31 января 2027 · Планов: 2")
        compose.onNodeWithContentDescription("Следующий месяц").performClick()
        compose.onNodeWithContentDescription("понедельник, 1 февраля 2027 · Планов: 0").assertIsSelected()
        assertWholeTarget("понедельник, 1 февраля 2027 · Планов: 0")
    }

    @Test fun restoredRightmostSelectionRevealsItselfWithoutManualScrolling() {
        content(LocalDate.of(2027, 1, 31))
        compose.onNodeWithContentDescription("воскресенье, 31 января 2027 · Планов: 2").assertIsSelected()
        assertWholeTarget("воскресенье, 31 января 2027 · Планов: 2")
    }

    private fun content(initial: LocalDate) {
        val time = LocalDate.of(2027, 1, 31).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val plans = (1..2).map { n -> PlannerPlan(
            id = "calendar-fixture-$n", title = "План $n", type = PlannerTripType.REST,
            startsAt = time, durationMinutes = 45, placeId = null, notes = "", goals = "",
            status = PlannerStatus.PLANNED, gearKitIds = emptyList(), checklist = emptyList(),
            linkedOutingIds = emptyList(), createdAt = time, updatedAt = time,
        ) }
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    var month by remember { mutableStateOf(YearMonth.from(initial)) }
                    var selectedDate by remember { mutableStateOf(initial) }
                    Box(Modifier.width(320.dp)) {
                        PlannerMonthCalendar(month, plans, selectedDate,
                            onMonthChange = { month = it; selectedDate = it.atDay(1) },
                            onDateSelected = { selectedDate = it })
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun assertWholeTarget(label: String) {
        val target = compose.onNodeWithContentDescription(label).assertIsDisplayed().getUnclippedBoundsInRoot()
        val viewport = compose.onNodeWithTag("planner-calendar-grid").getUnclippedBoundsInRoot()
        assertTrue("minimum touch width: $target", (target.right - target.left) >= 48.dp)
        assertTrue("minimum touch height: $target", (target.bottom - target.top) >= 48.dp)
        assertTrue("left edge hidden: $target vs $viewport", target.left >= viewport.left)
        assertTrue("right edge hidden: $target vs $viewport", target.right <= viewport.right)
    }
}
