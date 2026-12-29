package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.ReleaseV1PreparationStore
import ru.dikora.app.ui.screens.ReleaseV1PreparationScreen

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV1PreparationUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun addCheckReopenAndDeleteAreVisible() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("dikora_v1_preparation", Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val generation = mutableIntStateOf(0)
        fun waitText(text: String) = compose.waitUntil(20_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().size == 1 }
        try {
            compose.setContent { MaterialTheme { key(generation.intValue) { ReleaseV1PreparationScreen() } } }
            waitText("Взято 0 из 0")
            compose.onNodeWithText("Что взять?").performTextInput("Фонарь")
            compose.onNodeWithText("Добавить").performClick()
            waitText("Взято 0 из 1")
            compose.onNodeWithText("Фонарь").assertIsOff().performClick()
            waitText("Взято 1 из 1")
            compose.onNodeWithText("Фонарь").assertIsOn()
            assertTrue(ReleaseV1PreparationStore(app).load().getOrThrow().single().taken)
            compose.runOnIdle { generation.intValue++ }
            waitText("Взято 1 из 1")
            compose.onNodeWithText("Фонарь").assertIsOn()
            compose.onNodeWithContentDescription("Удалить Фонарь").performClick()
            waitText("Взято 0 из 0")
            assertTrue(ReleaseV1PreparationStore(app).load().getOrThrow().isEmpty())
        } finally { assertTrue(prefs.edit().clear().commit()) }
    }
}
