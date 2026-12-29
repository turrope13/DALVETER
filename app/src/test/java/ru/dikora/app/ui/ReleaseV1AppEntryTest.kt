package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.ReleaseV1App
import ru.dikora.app.data.LocalStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV1AppEntryTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun realModuleEntryShowsOnlyFiveDestinations() {
        assertEquals(if (BuildConfig.DALVETER_RELEASE_V1) "ru.dikora.app.v1pilot" else "ru.dikora.app.acceptancepilot", BuildConfig.APPLICATION_ID)
        val ctx = compose.activity.applicationContext
        compose.setContent {
            if (BuildConfig.DALVETER_RELEASE_V1) DikoraApp()
            else ReleaseV1App(ctx, remember(ctx) { LocalStore(ctx) })
        }
        compose.onNodeWithTag("release-v1-shell").assertExists()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-species-list").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("release-v1-tab-FISH").performClick().assertIsSelected()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-species-list").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("release-v1-tab-MAP").performClick()
        compose.onNodeWithText("Офлайн-обзор · Natural Earth · не для навигации").assertExists()
        compose.onNodeWithText("Выбрать хозяйство или угодье").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("v1-grounds-search").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText("Угодья и хозяйства").assertExists()
        compose.onNodeWithTag("release-v1-tab-PREPARATION").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Что взять?").fetchSemanticsNodes().size == 1 }
        listOf("Главная", "Выезд", "Инструменты", "Ещё", "Дневник", "Профиль", "Помощник").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
        println("RELEASE_V1_REAL_ENTRY_OK offlineOverview=1 grounds=1 preparation=1 tabs=5")
    }
}
