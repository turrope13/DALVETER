package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.gear.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV110OrdinaryGearGuardUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun withFixture(block: (Context, SharedPreferencesGearStorage) -> Unit) {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val before = prefs.getString("snapshot_v1", null)
        assertTrue(prefs.edit().remove("snapshot_v1").commit())
        try { block(app, SharedPreferencesGearStorage(app)) }
        finally { assertTrue(prefs.edit().apply {
            if (before == null) remove("snapshot_v1") else putString("snapshot_v1", before)
        }.commit()) }
    }

    private fun open(app: Context, storage: GearStorage) {
        val repository = GearRepository(storage, InternalGearPhotoStorage(app))
        compose.setContent { ReleaseV102App(app, LocalStore(app), gearRepositoryOverride = repository) }
        compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
        compose.onNodeWithTag("map-tools-open").performScrollTo().assertHasClickAction().performClick()
        compose.onNodeWithTag("v102-open-preparation").performScrollTo().performClick()
        compose.onNodeWithTag("v1-preparation-scroll").performScrollToNode(hasTestTag("v110-gear-open"))
        compose.onNodeWithTag("v110-gear-open").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("v110-gear-add").fetchSemanticsNodes().size == 1 }
    }

    private fun draft(name: String) {
        compose.onNodeWithTag("v110-gear-list").performScrollToNode(hasTestTag("v110-gear-add"))
        compose.onNodeWithTag("v110-gear-add").performClick()
        compose.onNodeWithTag("v110-gear-name").performScrollTo().performTextReplacement(name)
        compose.onNodeWithTag("v110-gear-save").performScrollTo().performClick()
    }
    private fun size(storage: GearStorage) = (storage.load() as GearLoadResult.Success).snapshot.items.size
    private fun awaitNotice() {
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("v110-gear-notice").fetchSemanticsNodes().size == 1
        }
    }

    @Test fun tabsAndBackStayLockedUntilRealWriteReadback() = withFixture { app, actual ->
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        val decorated = object : GearStorage {
            override fun load() = actual.load()
            override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult {
                calls.incrementAndGet()
                entered.countDown()
                check(release.await(15, TimeUnit.SECONDS)) { "Fixture write gate not released" }
                return actual.update(transform)
            }
        }
        try {
            open(app, decorated)
            draft("Синтетический рюкзак")
            compose.waitUntil(5_000) { entered.count == 0L }
            for (tab in listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS")) {
                compose.onNodeWithTag("release-v102-tab-$tab").assertIsNotEnabled()
            }
            compose.onNodeWithTag("v110-gear-back").assertIsNotEnabled()
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithTag("v110-gear-list").assertExists()
            assertEquals(0, size(actual))
            release.countDown()
            awaitNotice()
            compose.onNodeWithTag("v110-gear-notice").assertTextContains("Сохранено.")
            assertEquals(1, size(actual))
            assertEquals(1, calls.get())
            compose.onNodeWithTag("release-v102-tab-MAP").assertIsEnabled()
        } finally { release.countDown() }
    }

    @Test fun exclusiveRestoreDenialDoesNotReplayOrChangeActualBytes() = withFixture { app, actual ->
        val prefs = app.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(actual.update { it } is GearUpdateResult.Updated)
        val raw = prefs.getString("snapshot_v1", null)
        open(app, actual)
        val lease = requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive())
        try {
            draft("Синтетический фонарь")
            awaitNotice()
            compose.onNodeWithTag("v110-gear-notice").assertTextContains("Сохранение не подтверждено", substring = true)
            assertEquals(raw, prefs.getString("snapshot_v1", null))
            assertEquals(0, size(actual))
        } finally { lease.close() }
        draft("Синтетический фонарь")
        compose.waitUntil(20_000) { size(actual) == 1 }
        awaitNotice()
        compose.onNodeWithTag("v110-gear-notice").assertTextContains("Сохранено.")
        assertEquals(1, size(actual))
    }

    @Test fun uncertainAfterActualCommitShowsRecordAndNeverRepeatsWrite() = withFixture { app, actual ->
        val calls = AtomicInteger()
        val decorated = object : GearStorage {
            override fun load() = actual.load()
            override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult {
                calls.incrementAndGet()
                val persisted = actual.update(transform)
                check(persisted is GearUpdateResult.Updated)
                return GearUpdateResult.WriteFailed("Синтетически неподтверждённая квитанция после записи")
            }
        }
        open(app, decorated)
        draft("Синтетическая куртка")
        awaitNotice()
        compose.onNodeWithTag("v110-gear-notice").assertTextContains("Сохранение не подтверждено", substring = true)
        val id = (actual.load() as GearLoadResult.Success).snapshot.items.single().id
        compose.onNodeWithTag("v110-gear-list").performScrollToNode(hasTestTag("v110-gear-item-$id"))
        compose.onNodeWithTag("v110-gear-item-$id").assertExists()
        assertEquals(1, calls.get())
        assertEquals(1, size(actual))
    }
}
