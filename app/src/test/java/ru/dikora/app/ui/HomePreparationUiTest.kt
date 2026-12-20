package ru.dikora.app.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerChecklistEntry
import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h760dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomePreparationUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun emptyHomeOpensPlanEditorAtLargeFont() = withFreshHome {
        compose.onNodeWithText("Перед выездом").assertIsDisplayed()
        val primary = hasTestTag("home-preparation-primary") and hasText("Создать план") and hasClickAction()
        compose.waitUntil(15_000) { compose.onAllNodes(primary).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(primary).assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Новый план").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Новый план").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun offlineRowFollowsMapBeforeOtherToolsAndOpensOfflineCenterAtLargeFont() = withFreshHome {
        val map = hasTestTag("home-primary-map") and hasText("Карта") and hasClickAction()
        val offline = hasTestTag("home-preparation-offline") and hasText("Офлайн-карты") and
            hasText("Открыть офлайн-центр") and hasClickAction()
        val weather = hasTestTag("home-primary-weather") and hasClickAction()
        val field = hasTestTag("home-primary-field") and hasClickAction()
        compose.onNode(map).assertIsDisplayed()

        // Labels may run below the fold at 200%; inspect the rows in their shared lazy item.
        compose.onNodeWithTag("home-journal-CREATE").performScrollToNode(offline)
        val rows = listOf(map, offline, weather, field).map {
            compose.onNode(it).fetchSemanticsNode().positionInRoot.y
        }
        assertTrue("Expected vertical order: map, offline, weather, field; positions: $rows",
            rows.zipWithNext().all { (above, below) -> above < below })

        compose.onNode(offline).assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Офлайн-центр").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Офлайн-центр").assertIsDisplayed()
    }

    @Test fun upcomingDraftOpensItsOwnDetailsBeforeAnOlderDraft() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = PlannerRepository(SharedPreferencesPlannerStorage(context))
        val now = System.currentTimeMillis()
        fun saveDraft(title: String, startsAt: Long, needsPreparation: Boolean = false) = runBlocking {
            repository.save(PlannerPlanDraft(
                title = title,
                type = PlannerTripType.REST,
                startsAt = startsAt,
                durationMinutes = 90,
                placeId = null,
                notes = "",
                goals = "",
                status = PlannerStatus.DRAFT,
                gearKitIds = emptySet(),
                checklist = if (needsPreparation) {
                    listOf(PlannerChecklistEntry(title = "Проверить снаряжение", kind = PlannerChecklistKind.TASK))
                } else emptyList(),
            )).getOrThrow()
        }
        val draft = saveDraft("Просроченный черновик", now - 172_800_000L, needsPreparation = true)
        val upcoming = saveDraft("Ближайший черновик", now + 172_800_000L)
        try {
            withFreshHome {
                val primary = hasTestTag("home-preparation-primary") and hasText("Открыть план") and hasClickAction()
                compose.waitUntil(15_000) { compose.onAllNodes(primary).fetchSemanticsNodes().isNotEmpty() }
                val home = compose.onNodeWithTag("home-journal-CREATE")
                home.performScrollToNode(hasText("Завершить подготовку"))
                home.performScrollToIndex(0)
                compose.onNodeWithText(upcoming.title).assertIsDisplayed()
                compose.onNode(primary).assertIsDisplayed().performClick()
                val upcomingDetail = hasText(upcoming.title) and hasAnyAncestor(isDialog())
                compose.waitUntil(10_000) { compose.onAllNodes(upcomingDetail).fetchSemanticsNodes().isNotEmpty() }
                compose.onNode(upcomingDetail).assertIsDisplayed()
            }
        } finally {
            runBlocking {
                repository.deletePlan(draft.id).getOrThrow()
                repository.deletePlan(upcoming.id).getOrThrow()
            }
        }
    }

    @Test fun primaryResumeOpensItsExactOutingWhenThereIsNoLinkedPlan() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dao = JournalDatabase.get(context).journalDao()
        val outing = OutingEntity(UUID.randomUUID().toString(), OutingKind.REST, "Текущий контрольный выезд", 1_700_000_000_000L)
        runBlocking { dao.insertOutings(listOf(outing)) }
        try {
            withFreshHome("RESUME") {
                val primary = hasTestTag("home-preparation-primary") and hasText("Продолжить выезд") and hasClickAction()
                compose.onNode(primary).assertIsDisplayed().performClick()
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithText("Добавить событие").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText(outing.title).assertIsDisplayed()
            }
        } finally {
            runBlocking { dao.deleteOuting(outing.id) }
        }
    }

    private fun withFreshHome(outingMode: String = "CREATE", test: () -> Unit) {
        val local = LocalStore(ApplicationProvider.getApplicationContext<Context>())
        val previous = local.hasCompletedWelcome
        local.hasCompletedWelcome = true
        try {
            compose.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) { DikoraApp() }
            }
            compose.waitUntil(15_000) { compose.onAllNodes(hasTestTag("home-journal-$outingMode")).fetchSemanticsNodes().isNotEmpty() }
            test()
        } finally {
            local.hasCompletedWelcome = previous
        }
    }
}

