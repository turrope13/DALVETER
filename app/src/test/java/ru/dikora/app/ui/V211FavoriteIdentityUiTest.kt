package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.screens.ReferenceFavoriteAction

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-w390dp-h844dp-mdpi")
class V211FavoriteIdentityUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun repository(storage: KnowledgePersonalStorage): KnowledgeRepository {
        val ctx = compose.activity.applicationContext
        return KnowledgeRepository(SharedPreferencesKnowledgeCatalogStorage(ctx), storage, AssetKnowledgeCatalogProvider(ctx))
    }

    private fun waitFor(label: String) {
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText(label).fetchSemanticsNodes().size == 1
        }
    }

    @Test fun failedReadCannotLeakWarningToAnotherArticle() {
        val reads = AtomicInteger()
        val storage = object : KnowledgePersonalStorage {
            override fun load(): KnowledgePersonalLoadResult {
                reads.incrementAndGet()
                return KnowledgePersonalLoadResult.Failure("fixture read failure")
            }
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult =
                error("Read must not write")
        }
        val repository = repository(storage)
        val article = mutableStateOf("article-a")
        compose.setContent { ReferenceFavoriteAction(repository, article.value) }
        assertEquals(0, reads.get())
        compose.onNodeWithTag("u002-favorite-action").performClick()
        val warning = "Не удалось подтвердить состояние избранного. Повторите проверку."
        waitFor(warning)
        assertEquals(1, reads.get())
        compose.runOnIdle { article.value = "article-b" }
        compose.waitForIdle()
        assertTrue("V211_WARNING_MUST_BE_IDENTITY_SCOPED", compose.onAllNodesWithText(warning).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText("Проверить в избранном").assertIsDisplayed()
        assertEquals("No implicit personal read for new article", 1, reads.get())
    }

    @Test fun pendingReadDoesNotLockAnotherArticle() {
        val firstStarted = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val reads = AtomicInteger()
        val storage = object : KnowledgePersonalStorage {
            override fun load(): KnowledgePersonalLoadResult {
                if (reads.incrementAndGet() == 1) {
                    firstStarted.countDown()
                    check(releaseFirst.await(25, TimeUnit.SECONDS)) { "fixture blocked read timeout" }
                }
                return KnowledgePersonalLoadResult.Success(emptyList())
            }
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult =
                error("Read must not write")
        }
        val repository = repository(storage)
        val article = mutableStateOf("article-a")
        compose.setContent { ReferenceFavoriteAction(repository, article.value) }
        try {
            compose.onNodeWithTag("u002-favorite-action").performClick()
            assertTrue(firstStarted.await(5, TimeUnit.SECONDS))
            waitFor("Проверка…")
            compose.runOnIdle { article.value = "article-b" }
            compose.waitForIdle()
            assertTrue("V211_BUSY_MUST_BE_IDENTITY_SCOPED",
                compose.onAllNodesWithText("Проверить в избранном").fetchSemanticsNodes().size == 1)
            compose.onNodeWithTag("u002-favorite-action").assertIsEnabled().performClick()
            waitFor("Добавить в избранное")
            assertEquals(2, reads.get())
        } finally {
            releaseFirst.countDown()
        }
        compose.waitForIdle()
        compose.onNodeWithText("Добавить в избранное").assertIsDisplayed()
    }
}
