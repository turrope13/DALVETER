package ru.dikora.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.PlannerUpdateResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

/** Checks rendered text layout on Home, not a physical-device or TalkBack result. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeMyPlansAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun fullUpcomingPlanTitleIsReadableAtDoubleFont() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalStore(context)
        val planner = SharedPreferencesPlannerStorage(context)
        val wasWelcomeCompleted = store.hasCompletedWelcome
        val title = "Маршрут вдоль реки до северной переправы"
        // One clock sample for the fixture; a zero-based test clock must not generate
        // an invalid createdAt (the real planner rejects non-positive timestamps).
        val now = System.currentTimeMillis().coerceAtLeast(1L)
        val zone = ZoneId.systemDefault()
        val year = Instant.ofEpochMilli(now).atZone(zone).year + 1
        val day = LocalDate.of(year, 3, 11)
        val startsAt = day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val plan = PlannerPlan(
            id = "synthetic-home-my-plans-a11y", title = title, type = PlannerTripType.REST,
            startsAt = startsAt, durationMinutes = 45, placeId = null, notes = "", goals = "",
            status = PlannerStatus.PLANNED, gearKitIds = emptyList(), checklist = emptyList(),
            linkedOutingIds = emptyList(), createdAt = now, updatedAt = now
        )
        check((planner.load() as PlannerLoadResult.Success).plans.isEmpty()) {
            "Expected an empty Robolectric planner before inserting the synthetic plan"
        }
        try {
            check(planner.update { it + plan } is PlannerUpdateResult.Updated)
            store.hasCompletedWelcome = true
            var measuredEnvironment: HomeTestEnvironment? = null
            compose.setContent {
                val configuration = LocalConfiguration.current
                val resources = LocalContext.current.resources.configuration
                val density = LocalDensity.current
                SideEffect {
                    measuredEnvironment = HomeTestEnvironment(
                        configuration.screenWidthDp, resources.screenWidthDp, resources.fontScale,
                        density.fontScale, density.density
                    )
                }
                Box(Modifier.fillMaxSize().testTag("home-my-plans-a11y-viewport")) { DikoraApp() }
            }
            compose.runOnIdle {
                val actual = requireNotNull(measuredEnvironment)
                assertEquals(320, actual.composeWidthDp)
                assertEquals(320, actual.androidWidthDp)
                assertEquals(2f, actual.androidFontScale, 0f)
                assertEquals(2f, actual.composeFontScale, 0f)
                assertEquals(1f, actual.pixelsPerDp, 0f)
            }
            compose.onNodeWithTag("home-my-plans-a11y-viewport").assertWidthIsEqualTo(320.dp)

            // The product tag includes the journal mode. Match its stable part so
            // initial loading/review state cannot decide whether this planner test runs.
            val homeList = SemanticsMatcher("Home scroller in any journal mode") { node ->
                node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("home-journal-") == true
            } and hasScrollAction()
            compose.waitUntil(15_000) { compose.onAllNodes(homeList).fetchSemanticsNodes().isNotEmpty() }
            compose.onAllNodes(homeList).assertCountEquals(1)
            compose.onNode(hasContentDescription("Уведомления и обзор") and hasClickAction())
                .assertIsDisplayed().performClick()
            val detailed = hasTestTag("home-detailed-overview") and hasScrollAction()
            compose.waitUntil(15_000) { compose.onAllNodes(detailed).fetchSemanticsNodes().size == 1 }
            val heading = hasText("Мои планы") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
            compose.onNode(detailed).performScrollToNode(heading)

            // No production card tag exists. Enforce unique unmerged Text using the
            // exact fixture title after scrolling to the always-present section heading.
            // Other Home summaries contain the title only as part of a longer string.
            // Semantics keep the full title even when pixels are ellipsized (control below).
            val titleLeaf = hasText(title, substring = false) and hasAnyAncestor(detailed)
            compose.waitUntil(15_000) {
                compose.onAllNodes(titleLeaf, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onAllNodes(titleLeaf, useUnmergedTree = true).assertCountEquals(1)
            val titleInteraction = compose.onNode(titleLeaf, useUnmergedTree = true)
                .performScrollTo().assertIsDisplayed()
                .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult))
            // A real clickable Card must own this exact Text. Check after discovery
            // so losing the card action is not reported as a planner loading timeout.
            val cardMatcher = hasClickAction() and hasAnyAncestor(detailed) and hasAnyDescendant(titleLeaf)
            compose.onAllNodes(cardMatcher, useUnmergedTree = true).assertCountEquals(1)
            val card = compose.onNode(cardMatcher, useUnmergedTree = true).fetchSemanticsNode()
            val titleNode = titleInteraction.fetchSemanticsNode()
            compose.runOnIdle {
                val issue = readabilityIssue(titleNode, title)
                assertNull("Upcoming Home plan title: $issue", issue)
                val labelBounds = titleNode.boundsInRoot
                val cardBounds = card.boundsInRoot
                assertTrue("The whole visible title must lie inside its clickable card",
                    labelBounds.left >= cardBounds.left && labelBounds.right <= cardBounds.right &&
                        labelBounds.top >= cardBounds.top && labelBounds.bottom <= cardBounds.bottom)
            }
        } finally {
            store.hasCompletedWelcome = wasWelcomeCompleted
            check(planner.update { plans -> plans.filterNot { it.id == plan.id } } is PlannerUpdateResult.Updated)
        }
    }

    @Test fun gateRejectsSingleLineClipEvenWhenSemanticsExposeAllText() {
        val title = "Маршрут вдоль реки до северной переправы"
        compose.setContent {
            Column(Modifier.width(160.dp)) {
                Text(title, Modifier.testTag("clip-control"), fontSize = 14.sp,
                    softWrap = false, maxLines = 1, overflow = TextOverflow.Clip)
                Text(title, Modifier.testTag("ellipsis-control"), fontSize = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(title, Modifier.testTag("wrap-control"), fontSize = 14.sp)
            }
        }
        val clipped = compose.onNodeWithTag("clip-control", useUnmergedTree = true)
            .assertTextEquals(title).fetchSemanticsNode()
        val ellipsized = compose.onNodeWithTag("ellipsis-control", useUnmergedTree = true)
            .assertTextEquals(title).fetchSemanticsNode()
        val wrapped = compose.onNodeWithTag("wrap-control", useUnmergedTree = true)
            .assertTextEquals(title).fetchSemanticsNode()
        compose.runOnIdle {
            val clippedIssue = readabilityIssue(clipped, title)
            assertTrue("Clipped control must fail for text overflow despite intact semantics: $clippedIssue",
                clippedIssue == "text overflows its measured box" || clippedIssue == "final character omitted")
            assertEquals("Home-style one-line ellipsis must fail despite intact semantics",
                "ellipsized line", readabilityIssue(ellipsized, title))
            val wrappedIssue = readabilityIssue(wrapped, title)
            assertNull("Wrapped positive control: $wrappedIssue", wrappedIssue)
            assertTrue("Positive control must really wrap", readLayout(wrapped).lineCount > 1)
        }
    }

    private data class HomeTestEnvironment(
        val composeWidthDp: Int,
        val androidWidthDp: Int,
        val androidFontScale: Float,
        val composeFontScale: Float,
        val pixelsPerDp: Float
    )

    private fun readLayout(node: SemanticsNode): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        check(node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
        return layouts.single()
    }

    /** Layout/rectangular clipping only: not a pixel, contrast, or TalkBack assertion. */
    private fun readabilityIssue(node: SemanticsNode, expected: String): String? {
        val layout = readLayout(node)
        check(layout.layoutInput.density.fontScale == 2f)
        check(layout.layoutInput.text.text == expected)
        if (layout.lineCount < 1) return "no laid-out lines"
        if ((0 until layout.lineCount).any { layout.isLineEllipsized(it) }) return "ellipsized line"
        if (layout.hasVisualOverflow) return "text overflows its measured box"
        if (layout.getLineEnd(layout.lineCount - 1, visibleEnd = true) != expected.length)
            return "final character omitted"
        if (abs(node.boundsInRoot.width - layout.size.width) > 1f ||
            abs(node.boundsInRoot.height - layout.size.height) > 1f) return "clipped node bounds"
        return null
    }
}
