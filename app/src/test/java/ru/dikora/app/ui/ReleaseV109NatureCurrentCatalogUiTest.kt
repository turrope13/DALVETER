package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.knowledge.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV109NatureCurrentCatalogUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun actualNatureRouteDoesNotExposeOutdatedReviewedRowAfterCatalogueUpgrade() {
        assertTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val context = compose.activity.applicationContext
        val bundled = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        val synthetic = KnowledgeCatalog(62, bundled.articles.map {
            if (it.id == "fungi-porcini") it.copy(catalogRevision = 62, body = "SYNTHETIC_UNREVIEWED_TEST") else it
        })
        val preferences = context.getSharedPreferences(SharedPreferencesKnowledgeCatalogStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(preferences.edit().clear().commit())
        try {
            assertEquals(KnowledgeWriteResult.Updated, SharedPreferencesKnowledgeCatalogStorage(context).replace(synthetic))
            compose.setContent { DikoraApp() }
            compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick()
            compose.onNodeWithTag("release-v102-reference-NATURE").performScrollTo().performClick()
            compose.waitUntil(60_000) {
                compose.onAllNodesWithTag("nature-FUNGI").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Подборка с редакционной проверкой · 24 материала. Остальная часть каталога уточняется.")
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("nature-FUNGI").performScrollTo().assertTextEquals("Грибы · 5").performClick()
            compose.onNodeWithTag("nature-search").performTextReplacement("белый гриб")
            compose.waitUntil(60_000) {
                compose.onAllNodesWithText("Ничего не найдено").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("nature-list").performScrollToNode(hasText("Ничего не найдено"))
            compose.onNodeWithText("Ничего не найдено").assertIsDisplayed()
            compose.onNodeWithTag("nature-item-fungi-porcini").assertDoesNotExist()
        } finally {
            assertTrue(preferences.edit().clear().commit())
        }
    }
}
