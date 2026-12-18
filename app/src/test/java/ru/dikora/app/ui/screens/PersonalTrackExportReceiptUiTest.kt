package ru.dikora.app.ui.screens

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.PersonalTrackFix
import ru.dikora.app.data.map.PersonalTrackSnapshot
import ru.dikora.app.data.map.PersonalTrackStore
import ru.dikora.app.ui.theme.DikoraTheme
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PersonalTrackExportReceiptUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun successfulStreamCloseDoesNotClaimVerifiedDestination() {
        export(failOnClose = false,
            expected = "Данные GPX переданы в выбранное хранилище. Содержимое файла не проверялось.")
        compose.onNodeWithText("Файл GPX сохранён.").assertDoesNotExist()
    }

    @Test fun closeFailureIsNotReportedAsHandoffAndLeavesSourceUntouched() {
        export(failOnClose = true, expected = "Не удалось записать GPX")
        compose.onNodeWithText("Данные GPX переданы", substring = true).assertDoesNotExist()
    }

    @Test fun interruptedWriteReportsUncertaintyAfterRestoration() {
        val app = compose.activity.application
        val store = PersonalTrackStore(File(app.noBackupFilesDir, "personal-tracks"))
        val id = UUID.randomUUID().toString()
        val fix = PersonalTrackFix(PlaceCoordinates(0.01, 0.01), 1L, 5f)
        val original = store.save(id, PersonalTrackSnapshot(listOf(listOf(fix)), 1, 0.0, true, false), null)
        val registry = Picker()
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = registry }
        val uri = Uri.parse("content://synthetic-track-provider/receipt")
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val opened = AtomicInteger()
        shadowOf(compose.activity.contentResolver).registerOutputStream(uri, object : OutputStream() {
            override fun write(value: Int) = error("Expected bulk output")
            override fun write(bytes: ByteArray, off: Int, len: Int) {
                opened.incrementAndGet()
                started.countDown()
                check(release.await(20, TimeUnit.SECONDS))
            }
        })
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) { TrackRecordingPanel() }
                }
            }
        }
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodes(hasText("Сохранить GPX")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Сохранить GPX").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(registry.dispatchResult(registry.code, uri)) }
        try {
            assertTrue("Synthetic stream never started", started.await(10, TimeUnit.SECONDS))
            restoration.emulateSavedInstanceStateRestore()
        } finally {
            release.countDown()
        }
        val unknown = "Состояние файла GPX неизвестно"
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithText(unknown, substring = true).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(hasText("Сохранить GPX") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue("Missing restored GPX uncertainty",
            compose.onAllNodesWithText(unknown, substring = true).fetchSemanticsNodes().isNotEmpty())
        assertEquals(1, opened.get())
        assertEquals(original.revision, store.load(id)?.revision)
    }

    private fun export(failOnClose: Boolean, expected: String) {
        val app = compose.activity.application
        val store = PersonalTrackStore(File(app.noBackupFilesDir, "personal-tracks"))
        val id = UUID.randomUUID().toString()
        val fix = PersonalTrackFix(PlaceCoordinates(0.01, 0.01), 1L, 5f)
        val original = store.save(id, PersonalTrackSnapshot(listOf(listOf(fix)), 1, 0.0, true, false), null)
        val registry = Picker()
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = registry }
        val uri = Uri.parse("content://synthetic-track-provider/receipt")
        val received = AtomicInteger()
        shadowOf(compose.activity.contentResolver).registerOutputStream(uri, object : OutputStream() {
            override fun write(value: Int) { received.incrementAndGet() }
            override fun close() { if (failOnClose) throw IOException("Synthetic close failure") }
        })
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) { TrackRecordingPanel() }
                }
            }
        }
        compose.waitUntil(timeoutMillis = 15_000) { compose.onAllNodes(hasText("Сохранить GPX")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Сохранить GPX").performScrollTo().performClick()
        compose.runOnIdle {
            assertTrue(registry.code >= 0)
            assertTrue(registry.dispatchResult(registry.code, uri))
        }
        compose.waitUntil(timeoutMillis = 10_000) { received.get() > 0 }
        assertEquals(original.revision, store.load(id)?.revision)
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(expected, substring = true).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Файл GPX сохранён.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(expected, substring = true).assertExists()
    }

    private class Picker : ActivityResultRegistry() {
        var code = -1
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            check(contract is ActivityResultContracts.CreateDocument)
            code = requestCode
        }
    }
}
