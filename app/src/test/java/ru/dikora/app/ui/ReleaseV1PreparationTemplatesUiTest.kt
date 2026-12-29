package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.ReleaseV1PreparationStore
import ru.dikora.app.data.gear.ReleaseV1PreparationTemplates
import ru.dikora.app.ui.screens.ReleaseV1PreparationScreen

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV1PreparationTemplatesUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun templatesAndResetAtLargeFontKeepExistingItemAndId() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("dikora_v1_preparation", Context.MODE_PRIVATE)
        val old = prefs.getString("items_v1", null)
        assertTrue(prefs.edit().remove("items_v1").commit())
        try {
            val store = ReleaseV1PreparationStore(app)
            val item = store.add("Мой термос").getOrThrow().single()
            store.setTaken(item.id, true).getOrThrow()
            compose.setContent { MaterialTheme { ReleaseV1PreparationScreen() } }
            compose.waitUntil(20_000) {
                compose.onAllNodesWithText("Взято 1 из 1").fetchSemanticsNodes().size == 1
            }
            val list = compose.onNodeWithTag("v1-preparation-scroll")
            list.performScrollToNode(hasTestTag("v1-preparation-templates"))
            compose.onNodeWithTag("v1-preparation-templates").assertHeightIsAtLeast(48.dp).performClick()
            list.performScrollToNode(hasTestTag("v1-preparation-template-base"))
            compose.onNodeWithTag("v1-preparation-template-base").assertHeightIsAtLeast(48.dp).performClick()
            val expectedCount = ReleaseV1PreparationTemplates.presets.first { it.id == "base" }.items.size + 1
            compose.waitUntil(20_000) { store.load().getOrThrow().size == expectedCount }
            assertEquals(item.copy(taken = true), store.load().getOrThrow().first())
            list.performScrollToNode(hasTestTag("v1-preparation-reset-taken"))
            compose.onNodeWithTag("v1-preparation-reset-taken").assertHeightIsAtLeast(48.dp).performClick()
            compose.waitUntil(20_000) { store.load().getOrThrow().none { it.taken } }
            assertEquals(expectedCount, store.load().getOrThrow().size)
            assertEquals(item, store.load().getOrThrow().first())
        } finally {
            assertTrue(prefs.edit().apply {
                if (old == null) remove("items_v1") else putString("items_v1", old)
            }.commit())
        }
    }
}
