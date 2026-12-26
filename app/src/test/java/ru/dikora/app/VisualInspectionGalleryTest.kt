package ru.dikora.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DikoraTheme

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w392dp-h824dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VisualInspectionGalleryTest {
    // Native dialog/touch fixture uses the default Compose dispatcher. The IO regression
    // remains in VisualInspectionTest with its original StandardTestDispatcher rule.
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun galleryThumbnailsExposeDistinctActionsAndOpenSelectedPhoto() {
        // The shipping catalogue has one photo per card. Exercise the multi-photo reader
        // with two real, independently validated assets, without editing the bundled credits.
        val context = compose.activity.applicationContext
        val catalog = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        val photos = catalog.articles.filter { it.category == KnowledgeCategory.FISH && it.imageAssetPath != null }
            .take(2).map { article ->
                BundledKnowledgePhotoCredits.gallery(context, article.id, requireNotNull(article.imageAssetPath)).photos.first()
            }
        check(photos.size == 2 && photos[0].path != photos[1].path)
        val cache = ru.dikora.app.ui.theme.DikoraAssetBitmapCache
        val selectedKey = cache.key(photos[1].path, 1600)
        cache.drop(selectedKey)
        compose.setContent {
            DikoraTheme(false) {
                // The actual article reader puts these sibling nodes in a scrolling Column.
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ru.dikora.app.ui.screens.KnowledgeGalleryBody(
                        "fixture-fish", "Сравнение фотографий", photos.first().path, KnowledgePhotoGallery(photos)
                    )
                }
            }
        }
        val first = compose.onNodeWithContentDescription("Открыть фотографию 1 из 2")
        val second = compose.onNodeWithContentDescription("Открыть фотографию 2 из 2")
        first.assertHasClickAction().assertIsDisplayed()
        second.assertHasClickAction().assertIsDisplayed()
        val hero = compose.onNodeWithContentDescription("Сравнение фотографий").getUnclippedBoundsInRoot()
        val firstBounds = first.getUnclippedBoundsInRoot()
        val secondBounds = second.getUnclippedBoundsInRoot()
        check(firstBounds.top >= hero.bottom && secondBounds.top >= hero.bottom && firstBounds.right <= secondBounds.left) {
            "GALLERY_FIXTURE_OVERLAP"
        }
        second.performScrollTo().performTouchInput { click(center) }
        // Preserve the original deadline and predicates; distinguish selection from asynchronous image readiness.
        var pageCount = -1
        var descriptionCount = -1
        try {
            compose.waitUntil(10_000) {
                pageCount = compose.onAllNodesWithText("2 из 2", substring = false).fetchSemanticsNodes().size
                descriptionCount = compose.onAllNodesWithContentDescription(photos[1].description).fetchSemanticsNodes().size
                pageCount == 1 && descriptionCount == 1 && cache.get(selectedKey) != null
            }
        } catch (timeout: ComposeTimeoutException) {
            val dialogCount = runCatching { compose.onAllNodes(isDialog(), useUnmergedTree = true).fetchSemanticsNodes().size }.getOrDefault(-1)
            val selectedDescriptionInDialog = runCatching {
                compose.onAllNodes(hasContentDescription(photos[1].description) and hasAnyAncestor(isDialog()), useUnmergedTree = true).fetchSemanticsNodes().size
            }.getOrDefault(-1)
            val bitmapReady = cache.get(selectedKey) != null
            val nativeDialogShowing = runCatching { org.robolectric.shadows.ShadowDialog.getLatestDialog()?.isShowing == true }.getOrNull()
            throw AssertionError("GALLERY_SELECTED_TIMEOUT page=$pageCount description=$descriptionCount dialogs=$dialogCount dialogDescription=$selectedDescriptionInDialog bitmap=$bitmapReady nativeShowing=$nativeDialogShowing", timeout)
        }
        compose.onNodeWithText("2 из 2", substring = false).assertExists()
        compose.onNodeWithContentDescription(photos[1].description).assertExists()
        compose.onNode(hasContentDescription(photos[1].description) and hasAnyAncestor(isDialog()), useUnmergedTree = true).assertExists()
        check(cache.get(selectedKey) != null) { "GALLERY_SELECTED_BITMAP_NOT_READY" }
    }

}
