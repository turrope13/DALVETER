package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.journal.JournalDatabase

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V386OrdinaryDiaryRootRestoreUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun restoredUnsavedDiaryKeepsTextAndLocksDockWithoutDatabaseWrite() {
        val app=compose.activity.applicationContext
        val db=JournalDatabase.get(app)
        val before=runBlocking(Dispatchers.IO){db.journalDao().getAllOutingsForBackup()}
        assertTrue("isolated Robolectric fixture must have no outings",before.isEmpty())
        val local=LocalStore(app)
        val restore=StateRestorationTester(compose)
        restore.setContent { ReleaseV102App(app,local) }
        fun await(tag:String) { compose.waitUntil(20_000){compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()} }
        compose.onNodeWithTag("release-v102-tab-MAP").performClick()
        await("map-tools-open")
        compose.onNodeWithTag("map-tools-open").performScrollTo().performClick()
        compose.onNodeWithTag("v102-open-preparation").performScrollTo().performClick()
        await("v111-journal-open")
        compose.onNodeWithTag("v111-journal-open").performScrollTo().assertIsEnabled().performClick()
        await("v111-journal-add")
        compose.onNodeWithTag("v111-journal-add").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithTag("v111-journal-title").performTextReplacement("Прогулка")
        compose.onNodeWithTag("v111-journal-new-note").performTextReplacement("Запись до поворота")
        compose.onNodeWithTag("release-v102-tab-HOME").assertIsNotEnabled()
        assertEquals(before,runBlocking(Dispatchers.IO){db.journalDao().getAllOutingsForBackup()})
        restore.emulateSavedInstanceStateRestore()
        compose.waitUntil(20_000){compose.onAllNodesWithTag("v111-journal-editor").fetchSemanticsNodes().isNotEmpty() || compose.onAllNodesWithTag("v111-journal-list").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("release-v102-tab-MAP").assertIsSelected()
        compose.onNodeWithTag("v111-journal-editor").assertExists()
        compose.onNodeWithTag("v111-journal-title").assertTextContains("Прогулка")
        compose.onNodeWithTag("v111-journal-new-note").assertTextContains("Запись до поворота")
        compose.onNodeWithTag("release-v102-tab-HOME").assertIsNotEnabled()
        assertEquals(before,runBlocking(Dispatchers.IO){db.journalDao().getAllOutingsForBackup()})
    }
}
