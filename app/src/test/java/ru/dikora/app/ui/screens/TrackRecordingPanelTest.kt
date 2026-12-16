package ru.dikora.app.ui.screens

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.location.Location
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import java.io.File
import java.util.UUID
import ru.dikora.app.data.PlaceCoordinates
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.CompletableDeferred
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
    private fun render(fix: suspend () -> Location) {
        compose.setContent {
            ru.dikora.app.ui.theme.DikoraTheme(darkTheme = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) { TrackRecordingPanel(fix) }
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
        val app = shadowOf(compose.activity.application)
        app.grantPermissions(ACCESS_FINE_LOCATION)
        val pending = CompletableDeferred<Unit>()
        val entered = CompletableDeferred<Unit>()
        render { entered.complete(Unit); pending.await(); fix(5f) }
        tap("Начать запись GPS")
        compose.waitUntil(15000) { entered.isCompleted }
        app.denyPermissions(ACCESS_FINE_LOCATION)
        pending.complete(Unit)
        waitForText("Проверьте разрешение геолокации")
        assertTrue(files().isEmpty())
    }
    @Test fun refreshKeepsSelectedIdentityAndDeleteRequiresConfirmation() {
        val store = PersonalTrackStore(folder)
        val first = UUID.randomUUID().toString()
        val second = UUID.randomUUID().toString()
        val fix = PersonalTrackFix(PlaceCoordinates(55.0, 37.0), 1L, 5f)
        val single = PersonalTrackSnapshot(listOf(listOf(fix)), 1, 0.0, false, false)
        store.save(first, single, null)
        assertTrue(File(folder, "$first.dvt").setLastModified(1000L))
        render { awaitCancellation() }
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
        compose.onNodeWithText("Удалить", substring=false).performClick()
        try {
            waitForText("Локальный трек удалён")
        } catch (timeout: ComposeTimeoutException) {
            // Only on failure; don't change how the original scenario schedules actions.
            val sourceExists = File(folder, "$first.dvt").isFile
            val otherExists = File(folder, "$second.dvt").isFile
            val visibleStates = runCatching {
                listOf(
                    "Удалить локальный трек?",
                    "Локальный трек удалён",
                    "Не удалось удалить проверенную версию",
                    "Загрузка списка треков",
                    "Не удалось прочитать список треков",
                    "Файл трека не найден",
                ).filter {
                    compose.onAllNodesWithText(it, substring = true, useUnmergedTree = true)
                        .fetchSemanticsNodes().isNotEmpty()
                }
            }.getOrElse { listOf(it.javaClass.simpleName) }
            throw AssertionError("Track timeout: sourceExists=$sourceExists otherExists=$otherExists visibleStates=$visibleStates", timeout)
        }
        assertNull(store.load(first))
        assertNotNull(store.load(second))
    }
}
