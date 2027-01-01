package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.gear.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V363GearDraftShellLockUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun dirtyGearDraftBlocksDockUntilExplicitDiscard() {
        assertTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val app=compose.activity.applicationContext
        val prefs=app.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME,Context.MODE_PRIVATE)
        val previous=prefs.all.toMap()
        assertTrue(prefs.edit().clear().commit())
        try {
            compose.setContent { DikoraApp() }
            compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
            compose.onNodeWithTag("map-tools-open").performScrollTo().performClick()
            compose.onNodeWithTag("v102-open-preparation").performScrollTo().performClick()
            compose.onNodeWithTag("v1-preparation-scroll").performScrollToNode(hasTestTag("v110-gear-open"))
            compose.onNodeWithTag("v110-gear-open").performClick()
            compose.waitUntil(20_000){compose.onAllNodesWithTag("v110-gear-add").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("v110-gear-list").performScrollToNode(hasTestTag("v110-gear-add"))
            compose.onNodeWithTag("v110-gear-add").performClick()
            compose.onNodeWithTag("v110-gear-name").performScrollTo().performTextReplacement("Фонарь")
            for(tab in listOf("HOME","MAP","COMMUNITY","REFERENCE","SETTINGS"))
                compose.onNodeWithTag("release-v102-tab-$tab").assertIsNotEnabled()
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithTag("v110-gear-discard-dialog").assertExists()
            compose.onNodeWithTag("v110-gear-discard-continue").performClick()
            compose.onNodeWithTag("v110-gear-name").assertTextContains("Фонарь")
            compose.onNodeWithTag("v110-gear-cancel").performScrollTo().performClick()
            compose.onNodeWithTag("v110-gear-discard-confirm").performClick()
            compose.onNodeWithTag("release-v102-tab-HOME").assertIsEnabled().performClick().assertIsSelected()
            val repo=GearRepository(SharedPreferencesGearStorage(app),InternalGearPhotoStorage(app))
            assertTrue((repo.load() as GearLoadResult.Success).snapshot.items.isEmpty())
        } finally {
            val editor=prefs.edit().clear()
            previous.forEach { (k,v) -> when(v) {
                is String -> editor.putString(k,v)
                is Int -> editor.putInt(k,v)
                is Long -> editor.putLong(k,v)
                is Boolean -> editor.putBoolean(k,v)
                is Float -> editor.putFloat(k,v)
                is Set<*> -> editor.putStringSet(k,v.filterIsInstance<String>().toSet())
                else -> Unit
            } }
            assertTrue(editor.commit())
        }
    }
}
