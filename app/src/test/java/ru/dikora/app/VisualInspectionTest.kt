package ru.dikora.app
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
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
        compose.setContent {
            DikoraTheme(false) {
                ru.dikora.app.ui.screens.KnowledgeGalleryBody(
                    "fixture-fish", "Сравнение фотографий", photos.first().path, KnowledgePhotoGallery(photos)
                )
            }
        }
        val first = compose.onNodeWithContentDescription("Открыть фотографию 1 из 2")
        val second = compose.onNodeWithContentDescription("Открыть фотографию 2 из 2")
        first.assertHasClickAction()
        second.assertHasClickAction()
        second.performClick()
        // The dialog has its own composition and the selected bitmap is loaded on IO.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("2 из 2", substring = false).fetchSemanticsNodes().size == 1 &&
                compose.onAllNodesWithContentDescription(photos[1].description).fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText("2 из 2", substring = false).assertExists()
        compose.onNodeWithContentDescription(photos[1].description).assertExists()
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
