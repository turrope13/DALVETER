package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.PersonalTrackFix
import ru.dikora.app.data.map.PersonalTrackSnapshot
import ru.dikora.app.data.map.PersonalTrackStore
import ru.dikora.app.ui.theme.DikoraTheme
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrackContinuationClockUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val calls = AtomicInteger()

    @Test fun unavailableContinuationDoesNotInviteAnImpossibleGpsRequest() {
        val file = storeTrack(Long.MAX_VALUE / 2)
        val bytes = file.readBytes()
        open()
        compose.onNodeWithText("Время последней точки опережает текущий счётчик устройства.", substring = true).assertExists()
        compose.onNodeWithText("Продолжить в новой копии").assertDoesNotExist()
        compose.onNodeWithText("Сохранить GPX").assertIsEnabled()
        compose.onNodeWithText("Начать запись GPS").assertIsEnabled()
        assertEquals(0, calls.get())
        assertArrayEquals(bytes, file.readBytes())
        assertEquals(listOf(file.name), file.parentFile!!.listFiles().orEmpty().filter { it.extension == "dvt" }.map { it.name })
    }

    @Test fun aTrackWithinTheCurrentClockKeepsContinueAndExport() {
        storeTrack(0L)
        open()
        compose.onNodeWithText("Продолжить в новой копии").assertIsEnabled()
        compose.onNodeWithText("Сохранить GPX").assertIsEnabled()
        compose.onNodeWithText("Время последней точки опережает текущий счётчик устройства.", substring = true).assertDoesNotExist()
        assertEquals(0, calls.get())
    }

    private fun storeTrack(elapsedNanos: Long): File {
        val folder = File(compose.activity.noBackupFilesDir, "personal-tracks")
        val id = UUID.randomUUID().toString()
        val fix = PersonalTrackFix(PlaceCoordinates(55.75, 37.61), elapsedNanos, 5f)
        PersonalTrackStore(folder).save(id, PersonalTrackSnapshot(listOf(listOf(fix)), 1, 0.0, true, false), null)
        return File(folder, "$id.dvt")
    }

    private fun open() {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TrackRecordingPanel(nextFix = { calls.incrementAndGet(); error("GPS was not requested explicitly") })
                }
            }
        }
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodes(hasText("Сохранить GPX") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
