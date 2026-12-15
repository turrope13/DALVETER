package ru.dikora.app
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.screens.KnowledgeScreen
import ru.dikora.app.ui.theme.DikoraTheme
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w392dp-h824dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VisualInspectionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun lynx()=render("mammal-eurasian-lynx",false)
    @Test fun mushroom()=render("fungi-funeral-bell",true)
    @Test fun gear()=render("gear-compass",true)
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
