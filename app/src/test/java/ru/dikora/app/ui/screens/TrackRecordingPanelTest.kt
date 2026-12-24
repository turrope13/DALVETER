package ru.dikora.app.ui.screens

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.location.Location
import android.content.pm.PackageManager
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.core.content.ContextCompat
import java.io.File
import java.util.UUID
import ru.dikora.app.data.PlaceCoordinates
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dikora.app.data.map.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class TrackRecordingPanelTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val folder get() = File(compose.activity.noBackupFilesDir, "personal-tracks")
    private fun files() = folder.listFiles().orEmpty().filter { it.extension == "dvt" }
    private fun render(
        inventoryIo: CoroutineDispatcher = Dispatchers.IO,
        loadStoredTrack: suspend (File, String) -> StoredPersonalTrack? = { dir, id -> PersonalTrackStore(dir).load(id) },
        fix: suspend () -> Location,
    ) {
        compose.setContent {
            ru.dikora.app.ui.theme.DikoraTheme(darkTheme = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) { TrackRecordingPanel(fix, inventoryIo, loadStoredTrack) }
            }
        }
        compose.waitForIdle()
        compose.waitUntil(15000) { compose.onAllNodes(hasText("Начать запись GPS") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Начать запись GPS").assertHasClickAction()
    }
    private fun tap(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }
    private fun waitForText(text: String) {
        compose.waitUntil(15000) {
            compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }
    private fun fix(accuracyMeters: Float) = Location("gps").apply {
        latitude = 55.0
        longitude = 37.0
        accuracy = accuracyMeters
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
    }

    @Test fun oneFixSurvivesStopAndOffersExport() {
        shadowOf(compose.activity.application).grantPermissions(ACCESS_FINE_LOCATION)
        var calls = 0
        render { if (++calls > 1) awaitCancellation() else fix(5f) }
        assertTrue(files().isEmpty())
        assertEquals(0, calls)
        tap("Начать запись GPS")
        waitForText("Сохранено точек: 1")
        tap("Остановить запись")
        waitForText("Сохранить GPX")
        compose.onNodeWithText("Продолжить в новой копии").assertExists()
        val stored = requireNotNull(PersonalTrackStore(folder).load(files().single().nameWithoutExtension))
        assertTrue(stored.snapshot.paused)
        assertEquals(1, stored.snapshot.pointCount)
        assertTrue(encodePersonalTrackGpx(stored.snapshot).decodeToString().contains("<trkpt"))
    }

    @Test fun inaccurateFixDoesNotCreateAFile() {
        shadowOf(compose.activity.application).grantPermissions(ACCESS_FINE_LOCATION)
        render { fix(80f) }
        tap("Начать запись GPS")
        waitForText("Низкая точность GPS")
        tap("Остановить запись")
        waitForText("Запись остановлена")
        assertTrue(files().isEmpty())
    }

    @Test fun pauseCancelsPendingGpsAndResumeRequiresNewClick() {
        shadowOf(compose.activity.application).grantPermissions(ACCESS_FINE_LOCATION)
        var starts = 0
        var cancelled = false
        render {
            starts++
            try { awaitCancellation() } finally { cancelled = true }
        }
        tap("Начать запись GPS")
        waitForText("Ожидаем сигнал")
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitForText("Начать запись GPS")
        assertTrue(cancelled)
        assertEquals(1, starts)
        assertTrue(files().isEmpty())
    }

    @Test fun cachedFirstFixDoesNotCreateFile() {
        shadowOf(compose.activity.application).grantPermissions(ACCESS_FINE_LOCATION)
        render { fix(5f).apply { elapsedRealtimeNanos -= 11_000_000_000L } }
        tap("Начать запись GPS")
        waitForText("GPS-фикс устарел")
        tap("Остановить запись")
        waitForText("Запись остановлена")
        assertTrue(files().isEmpty())
    }

    @Test fun permissionRevokedWhileFixPendingDoesNotCreateFile() {
        val activity = compose.activity
        val app = shadowOf(activity.application)
        val context = activity.applicationContext
        compose.runOnUiThread {
            app.grantPermissions(ACCESS_FINE_LOCATION)
            assertEquals(PackageManager.PERMISSION_GRANTED,
                ContextCompat.checkSelfPermission(context, ACCESS_FINE_LOCATION))
        }
        val pending = CompletableDeferred<Unit>()
        val entered = CompletableDeferred<Unit>()
        fun assertRecorderMain(stage: String) {
            val main = Looper.getMainLooper()
            val correctThread = Thread.currentThread() === main.thread && Looper.myLooper() == main
            println("TRACK-RECORDER-DIAG $stage main=$correctThread")
            assertTrue("Recorder $stage must run on the Android main thread", correctThread)
        }
        try {
            render {
                assertRecorderMain("request-entry")
                entered.complete(Unit)
                pending.await()
                assertRecorderMain("resumed-pending-fix")
                fix(5f)
            }
            tap("Начать запись GPS")
            compose.waitUntil(15000) { entered.isCompleted }
            compose.runOnUiThread {
                app.denyPermissions(ACCESS_FINE_LOCATION)
                assertEquals(PackageManager.PERMISSION_DENIED,
                    ContextCompat.checkSelfPermission(context, ACCESS_FINE_LOCATION))
            }
            assertTrue("Fixture releases exactly one pending fix", pending.complete(Unit))
            waitForText("Проверьте разрешение геолокации")
            compose.waitUntil(15000) {
                compose.onAllNodes(hasText("Начать запись GPS") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Начать запись GPS").assertIsEnabled()
            assertTrue(files().isEmpty())
        } finally {
            if (!pending.isCompleted) pending.cancel()
        }
    }
    @Test fun refreshKeepsSelectedIdentityAndDeleteRequiresConfirmation() =
        verifyDeleteFeedback(Dispatchers.IO)

    @Test fun refreshThatCompletesBeforeTheSiblingReadKeepsDeleteFeedback() =
        verifyDeleteFeedback(Dispatchers.Unconfined)

    @Test fun fileDisappearanceInTheCurrentInventoryStillShowsMissingMessage() {
        val id = UUID.randomUUID().toString()
        val store = PersonalTrackStore(folder)
        val fix = PersonalTrackFix(PlaceCoordinates(55.0, 37.0), 1L, 5f)
        store.save(id, PersonalTrackSnapshot(listOf(listOf(fix)), 1, 0.0, false, false), null)
        render(Dispatchers.Unconfined, loadStoredTrack = { dir, selectedId ->
            val file = File(dir, "$selectedId.dvt")
            if (file.exists()) assertTrue(file.delete())
            PersonalTrackStore(dir).load(selectedId)
        }) { awaitCancellation() }
        waitForText("Файл трека не найден")
        assertNull(store.load(id))
        compose.onNodeWithText("Удалить локальный трек").assertDoesNotExist()
    }

    @Test fun obsoleteReadCanFinishAfterNewSelectionWithoutAStaleMissingMessage() {
        val store = PersonalTrackStore(folder)
        val first = UUID.randomUUID().toString()
        val second = UUID.randomUUID().toString()
        val fix = PersonalTrackFix(PlaceCoordinates(55.0, 37.0), 1L, 5f)
        val single = PersonalTrackSnapshot(listOf(listOf(fix)), 1, 0.0, false, false)
        store.save(first, single, null)
        store.save(second, single.copy(segments = listOf(listOf(fix, fix.copy(elapsedNanos = 2L))), pointCount = 2), null)
        assertTrue(File(folder, "$first.dvt").setLastModified(2000L))
        assertTrue(File(folder, "$second.dvt").setLastModified(1000L))

        val release = CompletableDeferred<Unit>()
        val started = AtomicBoolean()
        val returned = AtomicBoolean()
        try {
            render(loadStoredTrack = { dir, selected ->
                if (selected == first) withContext(NonCancellable) {
                    started.set(true)
                    release.await()
                    returned.set(true)
                    null
                } else PersonalTrackStore(dir).load(selected)
            }) { awaitCancellation() }
            compose.waitUntil(15000) { started.get() }
            tap("Старее")
            waitForText("Точек: 2")
            release.complete(Unit)
            compose.waitUntil(15000) { returned.get() }
            compose.waitForIdle()
            compose.onNodeWithText("Файл трека не найден", substring = true).assertDoesNotExist()
            compose.onNodeWithText("Точек: 2", substring = true).assertExists()
            assertNotNull(store.load(first))
            assertNotNull(store.load(second))
        } finally {
            release.complete(Unit)
        }
    }

    private fun verifyDeleteFeedback(inventoryIo: CoroutineDispatcher) {
        val store = PersonalTrackStore(folder)
        val first = UUID.randomUUID().toString()
        val second = UUID.randomUUID().toString()
        val fix = PersonalTrackFix(PlaceCoordinates(55.0, 37.0), 1L, 5f)
        val single = PersonalTrackSnapshot(listOf(listOf(fix)), 1, 0.0, false, false)
        store.save(first, single, null)
        assertTrue(File(folder, "$first.dvt").setLastModified(1000L))
        render(inventoryIo) { awaitCancellation() }
        waitForText("Точек: 1")
        store.save(second, single.copy(segments=listOf(listOf(fix, fix.copy(elapsedNanos=2L))), pointCount=2), null)
        tap("Обновить список треков")
        waitForText("Трек 2 из 2")
        waitForText("Точек: 1")
        tap("Удалить локальный трек")
        waitForText("Действие необратимо")
        compose.onNodeWithText("Отмена").performClick()
        assertNotNull(store.load(first))
        tap("Удалить локальный трек")
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Удалить", substring = false).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Удалить", substring = false).performClick()
        compose.waitUntil(15000) { store.load(first) == null }
        assertNull(store.load(first))
        assertNotNull(store.load(second))
        waitForText("Точек: 2")
        val success = compose.onAllNodesWithText("Локальный трек удалён", substring = true).fetchSemanticsNodes().isNotEmpty()
        val stale = compose.onAllNodesWithText("Файл трека не найден", substring = true).fetchSemanticsNodes().isNotEmpty()
        assertTrue("Selected file deleted and second file preserved; success=$success staleMissing=$stale", success && !stale)
    }
}
