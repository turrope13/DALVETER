package ru.dikora.app.ui.screens

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.PlaceDeleteOutcome
import ru.dikora.app.data.PlaceDraft
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceSaveOutcome
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.*

/**
 * Test-only visual RED: actual DirectFieldToolScreen from accepted Tools source 2d0987d4d74dd6bb97d65996cd7eacd358393028.
 * Root route integration remains covered by the untouched SwissToolsDirectRootUiTest.
 * These are real production panels, not replacement composables or screenshot mockups.
 * No sensor event, coordinate, place, measurement, network, or provider data is supplied.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissDirectToolsVisualReferenceUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private data class Art(val file:String,val sha:String)
    private data class Route(val tool:DalveterDirectFieldTool,val slug:String,val title:String,val art:Art)
    private val taiga=Art("taiga.webp","6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17")
    private val stone=Art("stone.webp","a0c3298529584aa557602aad968bd24826fb745604a7b88420ea7a8a2804afe4")
    private val lake=Art("lake.webp","0b235bbae5ae121d1d3f9fe46384a7b4524a961fc14d6b77c4ab68242c02c965")
    private val aurora=Art("aurora.webp","f2b6d488f39185143018a19c4fe7fe83f630f4ecbb24cdab572cb42660202925")
    private val routes=listOf(
        Route(DalveterDirectFieldTool.COMPASS,"compass","Компас",taiga),
        Route(DalveterDirectFieldTool.ALTITUDE,"altitude","Высота",stone),
        Route(DalveterDirectFieldTool.DISTANCE,"distance","Расстояние",lake),
        Route(DalveterDirectFieldTool.SUN,"sun","Солнце",lake),
        Route(DalveterDirectFieldTool.MOON,"moon","Луна",aurora),
    )
    private val artPrefix="images/dalveter/themes-v2/"
    private val caption="Иллюстрация · не текущие условия"
    private val permissions=arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.INTERNET,Manifest.permission.POST_NOTIFICATIONS)
    private val reads=AtomicInteger(0)
    private val writes=AtomicInteger(0)
    private val backClicks=AtomicInteger(0)
    // Only the real direct screen receives this bounded empty fixture. All repository mutation paths fail.
    private val places=object:PlaceRepository {
        override fun loadPlaces():PlaceLoadResult { reads.incrementAndGet();return PlaceLoadResult.Success(emptyList()) }
        override suspend fun savePlace(draft:PlaceDraft,newPhotoUris:List<Uri>):Result<PlaceSaveOutcome> = forbidden()
        override suspend fun deletePlace(id:String):Result<PlaceDeleteOutcome> = forbidden()
        override suspend fun setFavorite(id:String,favorite:Boolean):Result<Unit> = forbidden()
        override fun photoFile(fileName:String):File = forbidden()
        private fun forbidden():Nothing { writes.incrementAndGet();error("Mutations/media must not be used by these empty direct tools") }
    }

    @Test fun swissDirectToolsNormalVisualReference()=verify(390,844,1f)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi")
    fun swissDirectToolsLargeTextFallback()=verify(320,760,2f)

    private fun verify(width:Int,height:Int,font:Float) {
        val scope=if(font==1f)"normal" else "large"
        val appearance=AppearanceCodec.decode("4|swiss|default|outline|off|50|normal|comfortable|inherit|system|flat")
        assertEquals(AppearanceBasePalette.SWISS,appearance.basePalette)
        val context=compose.activity.applicationContext
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(*permissions)
        fun privacy() {
            permissions.forEach { assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(it)) }
            assertEquals(0,writes.get())
        }
        privacy()
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        val destination=mutableStateOf(routes.first().tool)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,font)) {
                DikoraAppearanceTheme(darkTheme=false,appearance=appearance) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                        val cfg=LocalConfiguration.current
                        check(cfg.screenWidthDp==width && cfg.screenHeightDp==height)
                        Box(Modifier.size(width.dp,height.dp)) {
                            key(destination.value) {
                                DirectFieldToolScreen(destination.value,places) {backClicks.incrementAndGet()}
                            }
                        }
                    }
                }
            }
        }
        // Verify exact existing user-commissioned decorative asset bytes, not a new unlicensed photo.
        // Manifest/README are pinned by CI; the native crop below is independently pixel-measured.
        for(art in routes.map{it.art}.distinct()) {
            val bytes=context.assets.open(artPrefix+art.file).use{it.readBytes()}
            val sha=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
            assertEquals(art.sha,sha)
            val bm=requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
            try { assertEquals(384,bm.width);assertEquals(384,bm.height) } finally { bm.recycle() }
        }
        println("SWISS_DIRECT_VISUAL_ASSETS_OK scope=$scope original=4 checksums=4 noThirdParty=1")
        var mastheads=0;var photos=0;var captions=0;var geometry=0;var controls=0
        for(route in routes) {
            compose.runOnIdle{destination.value=route.tool}
            compose.waitForIdle()
            val shell="swiss-direct-tool-"+route.slug
            compose.onNodeWithTag(shell).assertIsDisplayed()
            compose.onNodeWithText(route.title).assertExists()
            val back=compose.onNodeWithContentDescription("Назад").assertExists().assertHasClickAction()
            val beforeReads=reads.get()
            val truth=assertTruth(route)
            assertTrue(truth.isNotEmpty())
            controls++
            privacy()
            // These canonical reference tags/labels only earn credit with geometric and pixel evidence.
            val head=existsTag("$shell-swiss-masthead")
            val photo=existsTag("$shell-swiss-photo")
            val cap=compose.onAllNodesWithText(caption).fetchSemanticsNodes().size==1
            if(head) {
                val mast=compose.onNodeWithTag("$shell-swiss-masthead").assertIsDisplayed()
                val word=compose.onNodeWithTag("$shell-swiss-wordmark").assertIsDisplayed()
                word.assertTextEquals("DALVETER")
                val layout=completeLabel("DALVETER",shell)
                assertEquals(if(font==1f)31.sp else 26.sp,layout.layoutInput.style.fontSize)
                assertEquals(FontWeight.Black,layout.layoutInput.style.fontWeight)
                completeLabel("АУТДОР / ПУТЕШЕСТВИЯ",shell)
                val rule=compose.onNodeWithTag("$shell-swiss-masthead-rule").assertIsDisplayed()
                assertEquals(1f,rule.getUnclippedBoundsInRoot().let{it.bottom.value-it.top.value},.1f)
                assertTrue(mast.getUnclippedBoundsInRoot().let{it.right.value-it.left.value}>=width-36f)
                if(font==1f) {
                    compose.onNodeWithTag("$shell-swiss-mark").assertIsDisplayed().assertWidthIsEqualTo(37.dp).assertHeightIsEqualTo(27.dp)
                    compose.onNodeWithTag("$shell-swiss-dash").assertIsDisplayed().assertWidthIsEqualTo(27.dp).assertHeightIsEqualTo(4.dp)
                } else {
                    compose.onNodeWithTag("$shell-swiss-mark").assertDoesNotExist()
                    compose.onNodeWithTag("$shell-swiss-dash").assertDoesNotExist()
                }
                mastheads++
            }
            if(photo) {
                assertEquals("Decorative photograph must yield to 200% text at 320dp",1f,font)
                assertTrue("Visible caption is mandatory outside decorative art",cap)
                verifyPhoto(route,shell,width)
                photos++
            }
            if(cap) {
                assertTrue("Caption is only valid for an actual decorative image",photo)
                val label=compose.onNodeWithText(caption).performScrollTo().assertIsDisplayed()
                completeLabel(caption,shell)
                assertTrue(label.getUnclippedBoundsInRoot().top.value>=
                    compose.onNodeWithTag("$shell-swiss-photo").getUnclippedBoundsInRoot().bottom.value-1f)
                captions++
            }
            val geo=verifyControls(route,shell,font,width,back,truth)
            if(geo) geometry++
            if(route.tool!=DalveterDirectFieldTool.SUN) assertEquals(beforeReads,reads.get())
            else assertTrue(reads.get()>=1)
            privacy()
            println("SWISS_DIRECT_VISUAL_ROUTE scope=$scope route=${route.slug} masthead=${if(head)1 else 0} photo=${if(photo)1 else 0} caption=${if(cap)1 else 0} controls=1 geometry=${if(geo)1 else 0}")
        }
        assertEquals(1,reads.get());assertEquals(0,backClicks.get());privacy()
        println("SWISS_DIRECT_VISUAL_CONTROLS_OK scope=$scope real=5 empty=1 reads=1 writes=0 denied=4")
        val expectedArtwork=if(font==1f)5 else 0
        assertTrue("SWISS_DIRECT_VISUAL_REQUIRED scope=$scope mastheads=$mastheads/5 artwork=$photos/$expectedArtwork captions=$captions/$expectedArtwork controls=$controls/5 geometry=$geometry/5",
            mastheads==5&&photos==expectedArtwork&&captions==expectedArtwork&&controls==5&&geometry==5)
    }

    private fun existsTag(tag:String)=compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size==1

    /** Exact real contents must exist before RED can be credited. No synthetic values are supplied. */
    private fun assertTruth(route:Route):List<String> = when(route.tool) {
        DalveterDirectFieldTool.COMPASS -> {
            compose.onNodeWithTag("field-swiss-compass").assertExists()
            val warning="Датчик ориентации недоступен на этом устройстве — компас не показывается."
            compose.onNodeWithText(warning).assertExists()
            compose.onNodeWithText("Азимут",substring=true).assertDoesNotExist()
            listOf(warning)
        }
        DalveterDirectFieldTool.ALTITUDE -> {
            val labels=listOf("Получить показание барометра","Первое давление, гПа","Второе давление, гПа","Опорное давление на уровне моря, гПа")
            labels.forEach{compose.onNodeWithText(it).assertExists()}
            val warning="1013,25 гПа — стандартное, а не измеренное местное давление на уровне моря. Погода, температура и точность датчика влияют на результат. Это не фактическая высота местности и не средство определения безопасного пути."
            compose.onNodeWithText(warning).assertExists()
            compose.onNodeWithText("Барометрическая высота по первому замеру:",substring=true).assertDoesNotExist()
            compose.onNodeWithText("Последний замер:",substring=true).assertDoesNotExist()
            labels+warning
        }
        DalveterDirectFieldTool.DISTANCE -> {
            val labels=listOf("Широта точки A","Долгота точки A","Широта точки B","Долгота точки B")
            labels.forEach{compose.onNodeWithText(it).assertExists()}
            val explain="Введите обе пары координат в десятичных градусах."
            val warning="Приближённый расчёт по сферической модели Земли, без учёта рельефа. Азимут от истинного, а не магнитного севера. Обратный азимут рассчитывается отдельно."
            compose.onNodeWithText(explain).assertExists()
            compose.onNodeWithText(warning).assertExists()
            compose.onNodeWithText("По прямой:",substring=true).assertDoesNotExist()
            labels+listOf(explain,warning)
        }
        DalveterDirectFieldTool.SUN -> {
            compose.waitUntil(20_000){compose.onAllNodesWithText("Читаем сохранённые места…").fetchSemanticsNodes().isEmpty()}
            val warning="Для восхода и заката нужны координаты сохранённого места (широта до 89°)."
            compose.onNodeWithText(warning).assertExists()
            compose.onNodeWithText("Не удалось прочитать сохранённые места.").assertDoesNotExist()
            compose.onNodeWithText("Фаза Луны:",substring=true).assertDoesNotExist()
            compose.onNodeWithText("Восход:",substring=true).assertDoesNotExist()
            listOf("−1 день","Сегодня","+1 день",warning).also{labels->labels.forEach{compose.onNodeWithText(it).assertExists()}}
        }
        DalveterDirectFieldTool.MOON -> {
            val phase=compose.onNodeWithText("Фаза Луны:",substring=true).assertExists()
                .fetchSemanticsNode().config[SemanticsProperties.Text].map{it.text}.single{it.startsWith("Фаза Луны:")}
            compose.onNodeWithText("Для восхода и заката нужны координаты сохранённого места",substring=true).assertDoesNotExist()
            listOf("−1 день","Сегодня","+1 день",phase).also{labels->labels.forEach{compose.onNodeWithText(it).assertExists()}}
        }
    }

    // Only geometry assertions are collected for RED; real data/controls/permissions assertions above never get swallowed.
    private fun verifyControls(route:Route,shell:String,font:Float,width:Int,back:SemanticsNodeInteraction,labels:List<String>):Boolean {
        return try {
            back.assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            completeLabel(route.title,shell)
            for(label in labels) {
                compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
                completeLabel(label,shell)
            }
            if(route.tool==DalveterDirectFieldTool.ALTITUDE||route.tool==DalveterDirectFieldTool.DISTANCE) {
                val fieldLabels=if(route.tool==DalveterDirectFieldTool.ALTITUDE)
                    listOf("Первое давление, гПа","Второе давление, гПа","Опорное давление на уровне моря, гПа")
                    else listOf("Широта точки A","Долгота точки A","Широта точки B","Долгота точки B")
                val fields=fieldLabels.map { label ->
                    compose.onNode(hasText(label) and hasSetTextAction()).performScrollTo().assertIsDisplayed()
                        .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()
                }
                val first=fields.first().let{it.right.value-it.left.value}
                fields.forEach{b->assertEquals(first,b.right.value-b.left.value,1f);assertTrue(b.right.value<=width+1f)}
                assertEquals(width-36f,first,1f)
                if(font==1f) {
                    val h=fields.first().let{it.bottom.value-it.top.value}
                    fields.forEach{b->assertEquals(h,b.bottom.value-b.top.value,1f)}
                }
                if(route.tool==DalveterDirectFieldTool.ALTITUDE)
                    compose.onNodeWithText("Получить показание барометра").performScrollTo().assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
            }
            if(route.tool==DalveterDirectFieldTool.SUN||route.tool==DalveterDirectFieldTool.MOON) {
                val dateLabels=listOf("−1 день","Сегодня","+1 день")
                val buttons=dateLabels.map{compose.onNode(hasText(it) and hasClickAction())}
                buttons[1].performScrollTo().assertIsDisplayed()
                val bounds=buttons.map{it.assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).getUnclippedBoundsInRoot()}
                val w=bounds.first().let{it.right.value-it.left.value}
                bounds.forEach{b->assertEquals(w,b.right.value-b.left.value,1f);assertTrue(b.left.value>=-1f&&b.right.value<=width+1f)}
                if(font==1f) {
                    assertEquals(bounds[0].top.value,bounds[1].top.value,1f);assertEquals(bounds[1].top.value,bounds[2].top.value,1f)
                    assertTrue(bounds[0].right.value<=bounds[1].left.value+1f&&bounds[1].right.value<=bounds[2].left.value+1f)
                } else {
                    assertTrue(bounds[0].bottom.value<=bounds[1].top.value+1f&&bounds[1].bottom.value<=bounds[2].top.value+1f)
                    assertEquals(bounds[0].left.value,bounds[1].left.value,1f);assertEquals(bounds[1].left.value,bounds[2].left.value,1f)
                }
            }
            true
        } catch (_:AssertionError) { false }
    }

    private fun completeLabel(label:String,shell:String):TextLayoutResult {
        val text=compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(shell)) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .assertIsDisplayed()
        val results=mutableListOf<TextLayoutResult>()
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(results))}
        assertEquals(1,results.size)
        val layout=results.single()
        assertEquals(label,layout.layoutInput.text.text)
        assertTrue(layout.lineCount>0)
        assertEquals(label.length,layout.getLineEnd(layout.lineCount-1,visibleEnd=true))
        assertFalse(layout.didOverflowHeight||layout.multiParagraph.didExceedMaxLines||(0 until layout.lineCount).any(layout::isLineEllipsized))
        val bounds=text.fetchSemanticsNode().boundsInWindow
        for(line in 0 until layout.lineCount) assertTrue(layout.getLineLeft(line)>=-1f&&layout.getLineRight(line)<=bounds.width+1f&&layout.getLineBottom(line)<=bounds.height+1f)
        return layout
    }

    /** Native decorView crop; do not accept a tag, placeholder, scrim or pale overlay as artwork. */
    private fun verifyPhoto(route:Route,shell:String,width:Int) {
        val node=compose.onNodeWithTag("$shell-swiss-photo").performScrollTo().assertIsDisplayed()
        node.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
        node.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick).not())
        val box=node.getUnclippedBoundsInRoot()
        assertTrue(box.right.value-box.left.value>=width-36f)
        assertTrue(box.bottom.value-box.top.value in 128f..160f)
        val assetKey=DikoraAssetBitmapCache.key(artPrefix+route.art.file,384)
        compose.waitUntil(20_000){DikoraAssetBitmapCache.get(assetKey)?.let{!it.isRecycled&&it.width>0&&it.height>0}==true}
        compose.waitForIdle()
        val source=requireNotNull(DikoraAssetBitmapCache.get(assetKey))
        val b=node.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val screen=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(screen))
                val scale=maxOf(b.width/source.width,b.height/source.height)
                val cw=b.width/scale;val ch=b.height/scale
                val left=(source.width-cw)/2f;val top=(source.height-ch)/2f
                val palette=mutableSetOf<Int>();var matching=0
                val samples=listOf(.15f,.3f,.45f,.6f,.75f,.9f)
                fun delta(a:Int,z:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((z shr shift) and 255))}
                for(u in samples)for(v in samples) {
                    val x=(b.left+b.width*u-origin[0]).toInt();val y=(b.top+b.height*v-origin[1]).toInt()
                    assertTrue(x in 0 until screen.width&&y in 0 until screen.height)
                    val actual=screen.getPixel(x,y);assertEquals(255,android.graphics.Color.alpha(actual));palette.add(actual)
                    val expected=source.getPixel((left+cw*u).toInt().coerceIn(0,source.width-1),(top+ch*v).toInt().coerceIn(0,source.height-1))
                    if(delta(actual,expected)<=80)matching++
                }
                assertTrue("Visible original atlas photo, no scrim",matching>=29&&palette.size>=12)
                println("SWISS_DIRECT_VISUAL_NATIVE_PHOTO route=${route.slug} samples=36 matching=$matching colors=${palette.size}")
            } finally { screen.recycle() }
        }
    }
}
