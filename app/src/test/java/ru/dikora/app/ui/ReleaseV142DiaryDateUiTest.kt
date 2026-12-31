package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import java.util.Locale
import java.util.TimeZone

/** Actual diary route: the Russian UI must not display an English date in a 12-hour clock. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-rUS-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV142DiaryDateUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun russianDateAnd24HourTimeRespectDeviceZoneWithoutWriting() {
        assertTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val previousLocale = Locale.getDefault()
        val previousZone = TimeZone.getDefault()
        try {
            Locale.setDefault(Locale.US)
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Vladivostok"))
            val dao = JournalDatabase.get(compose.activity.applicationContext).journalDao()
            val old = OutingEntity(id = "v142-date-fixture", kind = OutingKind.REST,
                title = "Тестовая прогулка V142", startedAt = 1_700_000_000_000L,
                note = "Синтетическая запись", status = OutingStatus.COMPLETED,
                completedAt = 1_700_000_000_100L, updatedAt = 1_700_000_000_100L, openSlot = null)
            val initial = runBlocking {
                assertNull(dao.getOpenOuting())
                dao.insertOuting(old)
                dao.getAllOutingsForBackup()
            }
            compose.setContent { DikoraApp() }
            compose.onNodeWithTag("v102-open-preparation").assertDoesNotExist()
            compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
            compose.onNodeWithTag("map-tools-open").performScrollTo().assertHasClickAction().performClick()
            compose.onNodeWithTag("v102-open-preparation").performScrollTo().performClick()
            compose.onNodeWithTag("v1-preparation-scroll").performScrollToNode(hasTestTag("v111-journal-open"))
            compose.waitUntil(20_000) {
                compose.onAllNodes(hasTestTag("v111-journal-open") and isEnabled()).fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithTag("v111-journal-open").performClick()
            val itemTag = "v111-journal-item-${old.id}"
            compose.waitUntil(20_000) {
                compose.onAllNodes(hasTestTag("v111-journal-add") and isEnabled()).fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithTag("v111-journal-list").performScrollToNode(hasTestTag(itemTag))
            compose.onNodeWithTag(itemTag).assertIsEnabled().performClick()
            compose.onNodeWithTag("v111-journal-detail").assertExists()
            compose.onNodeWithTag("v111-journal-note").performScrollTo().assertTextContains(old.note.orEmpty())
            // 2023-11-14 22:13:20 UTC = 2023-11-15 08:13:20 Vladivostok.
            val start = compose.onNodeWithText("Начало:", substring = true).performScrollTo().assertIsDisplayed()
            val label = start.fetchSemanticsNode().config[SemanticsProperties.Text].single().text
            assertEquals(initial.associateBy { it.id }, runBlocking { dao.getAllOutingsForBackup() }.associateBy { it.id })
            assertEquals("V142 diary date must use Russian numeric 24-hour format in device zone",
                "Начало: 15.11.2023, 08:13", label)
        } finally {
            Locale.setDefault(previousLocale)
            TimeZone.setDefault(previousZone)
        }
    }
}
