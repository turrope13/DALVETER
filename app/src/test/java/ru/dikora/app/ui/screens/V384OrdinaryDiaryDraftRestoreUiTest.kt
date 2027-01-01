package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.ui.theme.DikoraTheme
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V384OrdinaryDiaryDraftRestoreUiTest {
    @get:Rule val compose=createComposeRule()
    @Test fun unsavedOrdinaryDiaryDraftSurvivesSavedInstanceStateWithoutDatabaseWrite() {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),JournalDatabase::class.java).build()
        try {
            val repo=JournalRepository(db,NoDiaryPhotoAccess)
            val writer=LocalJournalWriter()
            val lock=mutableStateOf(false)
            val dirty=AtomicBoolean(false)
            val restoration=StateRestorationTester(compose)
            restoration.setContent {
                DikoraTheme(darkTheme=false) {
                    ReleaseV111LocalJournalScreen(repo,writer,lock,onDraftDirtyChanged={dirty.set(it)},onBack={})
                }
            }
            compose.waitUntil(20_000){compose.onAllNodesWithTag("v111-journal-add").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("v111-journal-add").performScrollTo().assertIsEnabled().performClick()
            compose.onNodeWithTag("v111-journal-title").performTextReplacement("Прогулка")
            compose.onNodeWithTag("v111-journal-new-note").performTextReplacement("Запись до поворота")
            compose.runOnIdle { assertTrue(dirty.get()) }
            assertTrue(runBlocking { RoomOrdinaryDiaryStore(repo).load() }.isEmpty())
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("v111-journal-editor").assertExists()
            compose.onNodeWithTag("v111-journal-title").assertTextContains("Прогулка")
            compose.onNodeWithTag("v111-journal-new-note").assertTextContains("Запись до поворота")
            compose.runOnIdle { assertTrue(dirty.get()) }
            assertTrue(runBlocking { RoomOrdinaryDiaryStore(repo).load() }.isEmpty())
        } finally { db.close() }
    }
}
