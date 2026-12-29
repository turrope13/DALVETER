package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.BundledKnowledgePhotoCredits
import ru.dikora.app.data.knowledge.KnowledgePhoto
import ru.dikora.app.data.knowledge.KnowledgePhotoGallery
import ru.dikora.app.ui.screens.KnowledgeGalleryBody

/** Synthetic association of three independently verified bundled assets; never a production species gallery. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV107SpeciesGalleryUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun fixture(): List<KnowledgePhoto> {
        val ctx = compose.activity.applicationContext
        val articles = AssetKnowledgeCatalogProvider(ctx).load().getOrThrow().articles
        return listOf("fish-perch-eu", "bird-mallard", "mammal-moose").map { id ->
            val article = articles.single { it.id == id }
            val path = requireNotNull(article.imageAssetPath)
            BundledKnowledgePhotoCredits.gallery(ctx, id, path).photos.first().also {
                assertEquals(path, it.path)
            }
        }.also { assertEquals(3, it.map { photo -> photo.path }.distinct().size) }
    }

    private fun display(photos: List<KnowledgePhoto>) {
        compose.setContent {
            MaterialTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    KnowledgeGalleryBody("fixture", "Тестовая галерея", photos.first().path,
                        KnowledgePhotoGallery(photos), inlineSwipe = true)
                }
            }
        }
    }

    @Test fun threeVerifiedAssetsSwipeGeometryAndCurrentAttributionAtLargeFont() {
        val photos = fixture()
        display(photos)
        val panel = compose.onNodeWithTag("v107-photo-panel")
        panel.assertIsDisplayed()
        val bounds = panel.getUnclippedBoundsInRoot()
        val width = (bounds.right - bounds.left).value
        val height = (bounds.bottom - bounds.top).value
        assertEquals(4f / 3f, width / height, 0.02f)
        compose.onNodeWithTag("v107-photo-indicator").assertTextEquals("1 / 3")
        compose.onNodeWithTag("v107-photo-prev").assertIsNotEnabled().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("v107-photo-next").assertIsEnabled().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("v107-photo-credit").assertDoesNotExist()
        panel.performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithTag("v107-photo-indicator").assertTextEquals("2 / 3")
        compose.onNodeWithTag("v107-photo-info").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("v107-photo-credit").assertExists()
        compose.onNodeWithText("Фото: ${photos[1].author} · ${photos[1].license}").assertExists()
        val after = panel.getUnclippedBoundsInRoot()
        assertEquals(width, (after.right - after.left).value, 1f)
        assertEquals(height, (after.bottom - after.top).value, 1f)
        compose.onNodeWithTag("v107-photo-next").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("v107-photo-indicator").assertTextEquals("3 / 3")
        compose.onNodeWithTag("v107-photo-next").assertIsNotEnabled()
        compose.onNodeWithText("Фото: ${photos[2].author} · ${photos[2].license}").assertExists()
        panel.performScrollTo().performTouchInput { swipeRight() }
        compose.waitForIdle()
        compose.onNodeWithTag("v107-photo-indicator").assertTextEquals("2 / 3")
        compose.onNodeWithTag("v107-photo-prev").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("v107-photo-indicator").assertTextEquals("1 / 3")
    }

    @Test fun singleVerifiedAssetHidesPaginationButRetainsAttribution() {
        val photo = fixture().first()
        display(listOf(photo))
        compose.onNodeWithTag("v107-photo-panel").assertIsDisplayed()
        compose.onNodeWithTag("v107-photo-prev").assertDoesNotExist()
        compose.onNodeWithTag("v107-photo-next").assertDoesNotExist()
        compose.onNodeWithTag("v107-photo-indicator").assertDoesNotExist()
        compose.onNodeWithTag("v107-photo-info").performScrollTo().performClick()
        compose.onNodeWithText("Фото: ${photo.author} · ${photo.license}").assertExists()
    }
}
