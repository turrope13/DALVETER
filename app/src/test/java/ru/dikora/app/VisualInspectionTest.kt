package ru.dikora.app
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.withContext
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.screens.KnowledgeScreen
import ru.dikora.app.ui.theme.DikoraTheme
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w392dp-h824dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VisualInspectionTest {
    // Queue continuations resumed by real IO until the Compose/Robolectric main-thread pump.
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>(
        effectContext = StandardTestDispatcher()
    )
    @Test fun lynx()=render("mammal-eurasian-lynx",false)
    @Test fun mushroom()=render("fungi-funeral-bell",true)
    @Test fun gear()=render("gear-compass",true)
    @Test fun ioCompletionResumesCompositionOnUiThread() {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val complete = mutableStateOf(false)
        compose.setContent {
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    started.complete(Unit)
                    release.await()
                }
                assertSame(Looper.getMainLooper().thread, Thread.currentThread())
                complete.value = true
            }
            if (complete.value) Text("Загрузка завершена")
        }
        try {
            compose.waitUntil(5_000) { started.isCompleted }
            release.complete(Unit)
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("Загрузка завершена").fetchSemanticsNodes().isNotEmpty()
            }
        } finally {
            release.cancel()
        }
    }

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
            throw AssertionError("GALLERY_SELECTED_TIMEOUT page=$pageCount description=$descriptionCount dialogs=$dialogCount dialogDescription=$selectedDescriptionInDialog bitmap=$bitmapReady", timeout)
        }
        compose.onNodeWithText("2 из 2", substring = false).assertExists()
        compose.onNodeWithContentDescription(photos[1].description).assertExists()
        compose.onNode(hasContentDescription(photos[1].description) and hasAnyAncestor(isDialog()), useUnmergedTree = true).assertExists()
        check(cache.get(selectedKey) != null) { "GALLERY_SELECTED_BITMAP_NOT_READY" }
    }

    private fun render(id:String,dark:Boolean){
        val context=compose.activity.applicationContext
        val repository=KnowledgeRepository(SharedPreferencesKnowledgeCatalogStorage(context),SharedPreferencesKnowledgePersonalStorage(context),AssetKnowledgeCatalogProvider(context))
        val collections=KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context))
        compose.setContent { DikoraTheme(dark) { androidx.compose.material3.Surface {
            KnowledgeScreen(repository,collections,onBack={},initialArticleId=id)
        } } }
        compose.waitUntil(25000) { compose.onAllNodesWithText(if(id=="gear-compass") "Компас" else "Фотогалерея",substring=true).fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(800)
        compose.waitForIdle()
        val dir = System.getProperty("dalveter.previewDir") ?: return
        compose.runOnIdle {
            val root=compose.activity.window.decorView
            val bitmap=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            File(dir,"$id.png").outputStream().use{check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
            bitmap.recycle()
        }
    }
}
