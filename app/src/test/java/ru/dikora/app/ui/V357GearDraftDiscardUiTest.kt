package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.*
import ru.dikora.app.ui.screens.ReleaseV110OrdinaryGearScreen

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V357GearDraftDiscardUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private fun mount():GearRepository {
        val app=compose.activity.applicationContext
        assertTrue(app.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        val repo=GearRepository(SharedPreferencesGearStorage(app),InternalGearPhotoStorage(app))
        val busy=mutableStateOf(false); val notice=mutableStateOf<String?>(null)
        compose.setContent { MaterialTheme { ReleaseV110OrdinaryGearScreen(repo,busy,notice,onBack={}) } }
        compose.waitUntil(20_000){compose.onAllNodesWithTag("v110-gear-add").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("v110-gear-add").performClick()
        return repo
    }
    @Test fun cancelDirtyNewGearRequiresExplicitDiscardAndKeepsDraftOnContinue() {
        val repo=mount()
        compose.onNodeWithTag("v110-gear-name").performTextInput("Фонарь")
        compose.onNodeWithTag("v110-gear-quantity").performTextReplacement("3")
        compose.onNodeWithTag("v110-gear-cancel").performScrollTo().performClick()
        compose.onNodeWithTag("v110-gear-discard-dialog").assertExists()
        compose.onNodeWithTag("v110-gear-discard-continue").performClick()
        compose.onNodeWithTag("v110-gear-name").assertTextContains("Фонарь")
        compose.onNodeWithTag("v110-gear-quantity").assertTextContains("3")
        compose.onNodeWithTag("v110-gear-cancel").performScrollTo().performClick()
        compose.onNodeWithTag("v110-gear-discard-confirm").performClick()
        compose.onNodeWithTag("v110-gear-editor").assertDoesNotExist()
        assertTrue((repo.load() as GearLoadResult.Success).snapshot.items.isEmpty())
    }
    @Test fun unchangedDraftClosesWithoutConfirmationOrWriting() {
        val repo=mount()
        compose.onNodeWithTag("v110-gear-cancel").performScrollTo().performClick()
        compose.onNodeWithTag("v110-gear-discard-dialog").assertDoesNotExist()
        compose.onNodeWithTag("v110-gear-editor").assertDoesNotExist()
        assertTrue((repo.load() as GearLoadResult.Success).snapshot.items.isEmpty())
    }
}
