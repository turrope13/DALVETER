package ru.dikora.app.ui

import android.content.Context
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w840dp-h1200dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeCurrentOutingNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun currentOutingCardOpensItsDetailNotTheJournalList() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val local = LocalStore(context)
        val originalWelcome = local.hasCompletedWelcome
        val dao = JournalDatabase.get(context).journalDao()
        val outing = OutingEntity(UUID.randomUUID().toString(), OutingKind.REST, "Контрольный выезд", 1_700_000_000_000L)
        local.hasCompletedWelcome = true
        runBlocking { dao.insertOutings(listOf(outing)) }
        try {
            compose.setContent { DikoraApp() }
            compose.waitUntil(15_000) {
                compose.onAllNodes(androidx.compose.ui.test.hasTestTag("home-journal-RESUME")).fetchSemanticsNodes().isNotEmpty()
            }
            // The redesigned default Home has the primary Resume action. The prior
            // "Текущий выезд" shortcut is preserved in the detailed overview.
            compose.onNode(hasContentDescription("Уведомления и обзор") and hasClickAction()).performClick()
            val detailed = hasTestTag("home-detailed-overview") and hasScrollToIndexAction()
            compose.waitUntil(15_000) { compose.onAllNodes(detailed).fetchSemanticsNodes().size == 1 }
            compose.onNode(detailed).performScrollToNode(hasText("Текущий выезд"))
            compose.onNodeWithText("Текущий выезд").performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Добавить событие").fetchSemanticsNodes().isNotEmpty() ||
                    compose.onAllNodesWithText("Подробнее").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(
                "Home sent the user to the generic journal (Подробнее) instead of the selected outing",
                compose.onAllNodesWithText("Добавить событие").fetchSemanticsNodes().isNotEmpty()
            )
            compose.onNodeWithText(outing.title).assertExists()
        } finally {
            runBlocking { dao.deleteOuting(outing.id) }
            local.hasCompletedWelcome = originalWelcome
        }
    }
}
