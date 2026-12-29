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
import ru.dikora.app.data.map.*
import ru.dikora.app.ui.screens.CommitProbe
import ru.dikora.app.ui.screens.LocalRouteWriter
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV111LocalRouteGuardUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun open(store: RouteStore) {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val app = RuntimeEnvironment.getApplication()
        val writer = LocalRouteWriter()
        val local = LocalStore(app)
        compose.setContent { ReleaseV102App(app, local, routeStoreOverride = store,
            routeWriterOverride = writer) }
        compose.onNodeWithTag("release-v102-tab-MAP").performClick()
        compose.onNodeWithTag("v111-route-open").performScrollTo().performClick()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("v111-route-add").fetchSemanticsNodes().size == 1
        }
    }

    private fun draft(title: String) {
        compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-add"))
        compose.onNodeWithTag("v111-route-add").performClick()
        compose.onNodeWithTag("v111-route-title").performScrollTo().performTextReplacement(title)
        compose.onNodeWithTag("v111-route-stop-name").performScrollTo().performTextReplacement("Точка")
        compose.onNodeWithTag("v111-route-add-stop").performScrollTo().performClick()
        compose.onNodeWithTag("v111-route-save").performScrollTo().performClick()
    }

    private fun awaitList() {
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("v111-route-add").fetchSemanticsNodes().size == 1 &&
                compose.onAllNodesWithTag("v111-route-title").fetchSemanticsNodes().isEmpty()
        }
    }

    private fun prefs() = RuntimeEnvironment.getApplication().getSharedPreferences(
        "v111-fixture-" + UUID.randomUUID(), Context.MODE_PRIVATE)

    @Test fun delayedRealCommitLocksEveryTabAndBackUntilReadback() {
        val raw = prefs()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        val store = RouteStore(CommitProbe(raw) {
            calls.incrementAndGet()
            entered.countDown()
            check(release.await(15, TimeUnit.SECONDS))
            it.commit()
        })
        try {
            open(store)
            draft("Синтетический маршрут")
            compose.waitUntil(5_000) { entered.count == 0L }
            for (tab in listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS")) {
                compose.onNodeWithTag("release-v102-tab-$tab").assertIsNotEnabled()
            }
            compose.onNodeWithTag("v111-route-save").assertIsNotEnabled()
            compose.onNodeWithTag("v111-route-editor-back").assertIsNotEnabled()
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithTag("v111-route-editor").assertExists()
            assertNull(raw.getString("routes", null))
            release.countDown()
            awaitList()
            compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-notice"))
            compose.onNodeWithTag("v111-route-notice").assertTextContains("Сохранено.")
            assertEquals(1, RouteStore(raw).load().getOrThrow().size)
            assertEquals(1, calls.get())
            compose.onNodeWithTag("release-v102-tab-MAP").assertIsEnabled()
        } finally { release.countDown() }
    }

    @Test fun blockedRestoreRequiresExplicitRetryAndDoesNotMutateBytes() {
        val raw = prefs()
        val actual = RouteStore(raw)
        val original = SavedRoute("old", "Исходный маршрут", emptyList())
        actual.save(original).getOrThrow()
        val before = raw.getString("routes", null)
        val calls = AtomicInteger()
        open(RouteStore(CommitProbe(raw) { calls.incrementAndGet(); it.commit() }))
        val lease = requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive())
        try {
            draft("После восстановления")
            awaitList()
            compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-notice"))
            compose.onNodeWithTag("v111-route-notice").assertTextContains("Запись не начата", substring = true)
            assertEquals(before, raw.getString("routes", null))
            assertEquals(0, calls.get())
        } finally { lease.close() }
        assertEquals(0, calls.get())
        draft("После восстановления")
        awaitList()
        compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-notice"))
        compose.onNodeWithTag("v111-route-notice").assertTextContains("Сохранено.")
        assertEquals(1, calls.get())
        assertEquals(2, actual.load().getOrThrow().size)
    }

    @Test fun falseCommitAfterActualWriteIsUnconfirmedAndNeverReplayed() {
        val raw = prefs()
        val calls = AtomicInteger()
        open(RouteStore(CommitProbe(raw) { calls.incrementAndGet(); check(it.commit()); false }))
        draft("Неподтверждённая запись")
        awaitList()
        compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-notice"))
        compose.onNodeWithTag("v111-route-notice").assertTextContains("Сохранение не подтверждено", substring = true)
        val stored = RouteStore(raw).load().getOrThrow().single()
        compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-item-${stored.id}"))
        assertEquals(1, calls.get())
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("v111-route-open").performScrollTo().performClick()
        awaitList()
        assertEquals(1, calls.get())
        assertEquals(listOf(stored), RouteStore(raw).load().getOrThrow())
        compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-notice"))
        compose.onNodeWithTag("v111-route-notice").assertTextContains("Сохранение не подтверждено", substring = true)
    }

    @Test fun readableUnknownFieldsCannotBeDiscardedByNewRoute() {
        val raw = prefs()
        val actual = RouteStore(raw)
        val original = SavedRoute("old", "Исходный маршрут", emptyList())
        actual.save(original).getOrThrow()
        val library = org.json.JSONObject(raw.getString("routes", null)!!)
        library.getJSONArray("routes").getJSONObject(0).put("future", "keep")
        val before = library.toString()
        assertTrue(raw.edit().putString("routes", before).commit())
        val calls = AtomicInteger()
        open(RouteStore(CommitProbe(raw) { calls.incrementAndGet(); it.commit() }))
        draft("Новая запись")
        awaitList()
        compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-notice"))
        compose.onNodeWithTag("v111-route-notice").assertTextContains("Запись не начата", substring = true)
        assertEquals(0, calls.get())
        assertEquals(before, raw.getString("routes", null))
        assertEquals(listOf(original), actual.load().getOrThrow())
    }

    @Test fun staleEditorDoesNotOverwriteConcurrentActualRoute() {
        val raw = prefs()
        val actual = RouteStore(raw)
        val original = SavedRoute("old", "Исходный маршрут", listOf(RouteStop("point", "Точка", null)))
        actual.save(original).getOrThrow()
        val calls = AtomicInteger()
        open(RouteStore(CommitProbe(raw) { calls.incrementAndGet(); it.commit() }))
        compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-item-old"))
        compose.onNodeWithTag("v111-route-item-old").performClick()
        val winner = original.copy(title = "Внешнее изменение")
        actual.saveIfUnchanged(winner, original).getOrThrow()
        compose.onNodeWithTag("v111-route-title").performScrollTo().performTextReplacement("Устаревшее редактирование")
        compose.onNodeWithTag("v111-route-save").performScrollTo().performClick()
        awaitList()
        compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-notice"))
        compose.onNodeWithTag("v111-route-notice").assertTextContains("Запись не начата", substring = true)
        assertEquals(0, calls.get())
        assertEquals(listOf(winner), actual.load().getOrThrow())
    }
}
