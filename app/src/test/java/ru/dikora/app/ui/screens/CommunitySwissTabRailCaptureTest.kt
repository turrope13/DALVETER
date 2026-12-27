package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import kotlin.math.roundToInt
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.abs
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.community.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache

/** Actual local community UI with empty, immutable synthetic state. No identity,
 * materials, personal photos, network or write actions are provided. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CommunitySwissTabRailCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val initializes = AtomicInteger()
    private val otherWrites = AtomicInteger()

    @After fun noDomainWrites() {
        assertEquals(1, initializes.get())
        assertEquals(0, otherWrites.get())
    }

    @Test fun actualEditorialAndLocalActionNativeGuest() =
        positive(AppearanceBasePalette.SWISS,"forest",AppearanceGlassMode.OFF,0,routeActions=true)

    private var editorialDigest: ByteArray? = null
    private var actionColor=0;private var canvasColor=0;private var brandColor=0
    private fun positive(palette:AppearanceBasePalette,name:String,glass:AppearanceGlassMode=AppearanceGlassMode.FROST,
        intensity:Int=65,routeActions:Boolean=false) {
        val canonical=palette==AppearanceBasePalette.SWISS
        val path=if(canonical) "images/dalveter/swiss/community/forest.webp" else "images/dalveter/themes-v2/$name.webp"
        val edge=if(canonical) 640 else 384
        val key=DikoraAssetBitmapCache.key(path,edge)
        DikoraAssetBitmapCache.drop(key)
        try {
            val ctx=compose.activity.applicationContext
            if(canonical) {
                val digest=MessageDigest.getInstance("SHA-256")
                val bytes=ctx.assets.open(path).use{it.readBytes()}
                assertEquals(189028,bytes.size)
                assertEquals("4c36f3eba10d09757f846c70168e1111438ff7d667330dc9c6994fa68585de51",
                    digest.digest(bytes).joinToString(""){b->"%02x".format(b.toInt() and 255)})
            }
            val ref=runBlocking { withContext(Dispatchers.IO) { requireNotNull(DikoraAssetBitmapCache.prefetch(ctx,path,edge)) } }
            assertTrue(ref.width>0 && ref.height>0 && maxOf(ref.width,ref.height)<=edge)
            if(!canonical){assertEquals(384,ref.width);assertEquals(384,ref.height)}
            render(palette,false,glass,intensity)
            overviewControls()
            assertEquals(1,initializes.get());assertEquals(0,otherWrites.get())
            val title=compose.onNodeWithText("Мастерская материалов",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            val layouts=mutableListOf<TextLayoutResult>()
            title.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
            val l=layouts.single();assertEquals(26.sp,l.layoutInput.style.fontSize);assertEquals(FontWeight.Black,l.layoutInput.style.fontWeight)
            assertFalse(l.didOverflowHeight);assertEquals("Мастерская материалов".length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
            val art=compose.onNodeWithTag("community-swiss-photo",useUnmergedTree=true)
                .performScrollTo().assertIsDisplayed().assertHasNoClickAction().assertWidthIsAtLeast(300.dp).assertHeightIsEqualTo(187.dp)
            assertReferenceTop(art)
            assertActualPhoto(art,ref,name)
            val label=compose.onNodeWithText("Иллюстрация · не публикация",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            assertTrue(art.getUnclippedBoundsInRoot().bottom<=label.getUnclippedBoundsInRoot().top)
            if(canonical) compose.onNodeWithText("Фото: Andrey Efenstor Pivovarov · CC0",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            val action=compose.onNodeWithTag("community-create-draft").performScrollTo().assertIsDisplayed()
                .assertIsEnabled().assertHasClickAction().assertTextEquals("Создать черновик").assertHeightIsAtLeast(56.dp)
            val cut=crop(action,"local-actions")
            assertTrue(cut.w>=300 && cut.h>=56)
            assertTrue(distance(cut[cut.w-6,5],actionColor)<=4)
            assertTrue(distance(cut[cut.w-6,cut.h-6],canvasColor)<=4)
            assertTrue(distance(cut[5,cut.h-6],actionColor)<=4)
            if(canonical) captureRailEndAndRestore()
            if(routeActions) {
                action.performTouchInput{click(center)}
                await("Новая публикация · локально").assertIsDisplayed()
                await("По умолчанию это личный черновик. Создание или подготовка не отправляет его в сеть.").assertExists()
                await("Закрыть").assertHasClickAction().performTouchInput{click(center)}
                goOverview()
                for((id,truth) in listOf(
                    "drafts" to "Черновиков пока нет",
                    "publications" to "Подтверждённых публикаций нет",
                    "personal" to "Личных материалов пока нет"
                )) {
                    compose.onNodeWithTag("community-swiss-row-$id").performScrollTo().assertIsDisplayed()
                        .assertHasClickAction().assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
                    await(truth).performScrollTo().assertIsDisplayed()
                    if(id=="publications") await("Локальные черновики не считаются опубликованными.").assertExists()
                    goOverview()
                }
                println("COMMUNITY_SWISS_ACTUAL_LOCAL_ROUTES_OK")
            }
            publicationControls()
            println("COMMUNITY_SWISS_NATIVE_OK theme=$name photoHeight=187 diagonalNative=true")
            println("SWISS_COMMUNITY_CAPTURE_VERIFIED frames=2 sameFrame=true syntheticEmpty=true writes=0 networkClaims=false")
        } finally { DikoraAssetBitmapCache.drop(key) }
    }

    private fun assertReferenceTop(art:SemanticsNodeInteraction) {
        val p=art.getUnclippedBoundsInRoot()
        assertTrue(abs(p.left.value)<=1f && abs(p.right.value-390f)<=1f && abs((p.bottom-p.top).value-187f)<=1f && p.top.value in 95f..215f)
        val brand=hasTestTag("community-swiss-masthead")
        val masthead=compose.onNode(brand,useUnmergedTree=true).assertIsDisplayed()
        compose.onNode(hasText("DALVETER") and hasAnyAncestor(brand),useUnmergedTree=true).assertIsDisplayed()
        val title=compose.onNode(hasText("Сообщество") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>();title.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val l=layouts.single()
        assertEquals(31.sp,l.layoutInput.style.fontSize);assertEquals(FontWeight(780),l.layoutInput.style.fontWeight)
        assertFalse(l.didOverflowWidth||l.didOverflowHeight);assertEquals("Сообщество".length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        assertTrue(masthead.getUnclippedBoundsInRoot().bottom<=title.getUnclippedBoundsInRoot().top && title.getUnclippedBoundsInRoot().bottom<=p.top)
        compose.onNodeWithText("Локальная подготовка · сетевые функции не подключены",useUnmergedTree=true).assertIsDisplayed()
        val tab=compose.onNodeWithTag("community-section-OVERVIEW",useUnmergedTree=true).getUnclippedBoundsInRoot()
        val personal=compose.onNodeWithTag("community-swiss-row-personal").getUnclippedBoundsInRoot()
        assertTrue(tab.top>=personal.bottom)
        val control=compose.onNodeWithTag("community-swiss-tabs-scroll")
            .assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            .assertContentDescriptionEquals("Последние разделы")
        assertEndpoint(compose.onNodeWithTag("community-section-OVERVIEW"),control)
        println("COMMUNITY_TAB_CAPTURE_INITIAL_RAIL_OK")
        println("COMMUNITY_REFERENCE_CAPTURE_TOP_OK photoWidth=390 photoHeight=187 photoTop100=${(p.top.value*100).roundToInt()} tabTop100=${(tab.top.value*100).roundToInt()} personalBottom100=${(personal.bottom.value*100).roundToInt()}")
    }

    private fun assertEndpoint(node: SemanticsNodeInteraction, control: SemanticsNodeInteraction) {
        node.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val tab=node.getUnclippedBoundsInRoot()
        val edge=control.getUnclippedBoundsInRoot()
        assertTrue(tab.left.value>=17f && tab.right<=edge.left+1.dp)
        val visible=node.getBoundsInRoot()
        assertEquals((tab.right-tab.left).value,(visible.right-visible.left).value,1f)
        assertEquals((tab.bottom-tab.top).value,(visible.bottom-visible.top).value,1f)
    }

    /** The second picture is the same real synthetic screen after the actual
     * accessibility action, never a manually assembled illustration. */
    private fun captureRailEndAndRestore() {
        val control=compose.onNodeWithTag("community-swiss-tabs-scroll")
            .assertIsDisplayed().assertHasClickAction().assertContentDescriptionEquals("Последние разделы")
        control.performClick()
        compose.waitForIdle()
        control.assertContentDescriptionEquals("Первые разделы")
        assertEndpoint(compose.onNodeWithTag("community-section-PRIVACY"),control)
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertTrue(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val buffer=ByteBuffer.allocate(frame.byteCount)
                frame.copyPixelsToBuffer(buffer)
                val digest=MessageDigest.getInstance("SHA-256").digest(buffer.array())
                assertFalse("Actual endpoint frame must differ",requireNotNull(editorialDigest).contentEquals(digest))
                val directory=File(requireNotNull(System.getProperty("dalveter.previewDir")))
                check(directory.isDirectory && !Files.isSymbolicLink(directory.toPath()))
                Files.newOutputStream(File(directory,"swiss-community-rail-end.png").toPath(),
                    StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use {
                    check(frame.compress(Bitmap.CompressFormat.PNG,100,it))
                }
            } finally { frame.recycle() }
        }
        control.performClick()
        compose.waitForIdle()
        control.assertContentDescriptionEquals("Последние разделы")
        assertEndpoint(compose.onNodeWithTag("community-section-OVERVIEW"),control)
        assertEquals(1,initializes.get());assertEquals(0,otherWrites.get())
        println("COMMUNITY_TAB_CAPTURE_END_AND_RESTORE_OK")
    }

    private fun goOverview() {
        compose.onNodeWithTag("community-section-OVERVIEW").performScrollTo().assertIsDisplayed().performTouchInput{click(center)}
        await("Мастерская материалов").performScrollTo().assertIsDisplayed()
    }

    private fun fallback(palette:AppearanceBasePalette,glass:AppearanceGlassMode=AppearanceGlassMode.FROST,intensity:Int=65,
        grammar:DalveterVisualGrammar=DalveterVisualGrammar.SWISS) {
        val key=DikoraAssetBitmapCache.key("images/dalveter/swiss/community/forest.webp",640)
        val taiga=DikoraAssetBitmapCache.key("images/dalveter/themes-v2/taiga.webp",384)
        DikoraAssetBitmapCache.drop(key);DikoraAssetBitmapCache.drop(taiga)
        try {
            render(palette,false,glass,intensity,grammar)
            overviewControls()
            compose.onNodeWithTag("community-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("community-swiss-row-drafts").assertDoesNotExist()
            assertNull(DikoraAssetBitmapCache.get(key));assertNull(DikoraAssetBitmapCache.get(taiga))
            publicationControls()
            println("COMMUNITY_SWISS_FALLBACK_OK")
        } finally { DikoraAssetBitmapCache.drop(key);DikoraAssetBitmapCache.drop(taiga) }
    }

    private fun render(palette: AppearanceBasePalette, dark: Boolean, glass: AppearanceGlassMode = AppearanceGlassMode.FROST, intensity:Int=65, grammar:DalveterVisualGrammar=DalveterVisualGrammar.SWISS) {
        val ctx=compose.activity.applicationContext
        val initial=CommunitySnapshot()
        val store=object : CommunityStorage {
            override fun load() = CommunityLoadResult.Success(initial)
            override fun update(transform: (CommunitySnapshot) -> CommunitySnapshot): CommunityWriteResult {
                val candidate=transform(initial)
                if (candidate==initial && initializes.compareAndSet(0,1)) return CommunityWriteResult.Saved(initial)
                otherWrites.incrementAndGet()
                error("Unexpected update in synthetic community fixture")
            }
        }
        val repository=CommunityRepository(store,CommunityPhotoStore(ctx))
        val appearance=AppearanceSettings(basePalette=palette, iconStyle=AppearanceIconStyle.OUTLINE,
            glassMode=glass, glassIntensity=intensity, cardShape=AppearanceCardShape.ROUNDED,
            density=AppearanceDensity.COMPACT, motion=AppearanceMotion.OFF)
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=dark, appearance=appearance) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides grammar) {
                    val tokens=resolveDalveterSwissPresentation(MaterialTheme.colorScheme,LocalDalveterAppearanceSettings.current)
                    SideEffect { actionColor=tokens.actionFill.toArgb();canvasColor=tokens.canvas.toArgb();brandColor=tokens.accent.toArgb() }
                    CommunityScreen(repository, emptyList(), emptyList(), onBack={})
                }
            }
        }
        await("Мастерская материалов").assertExists()
    }

    private fun await(text: String, substring:Boolean=false): SemanticsNodeInteraction {
        val matcher=hasText(text,substring=substring)
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1}
        return compose.onNode(matcher)
    }

    private fun overviewControls() {
        await("Локальные материалы и подготовка · публикация в интернете не подключена").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("community-create-draft").performScrollTo().assertIsDisplayed()
            .assertHasClickAction().assertIsEnabled().assertHeightIsAtLeast(56.dp)
        for ((key,value) in listOf("drafts" to "0","prepared" to "0","unfinished" to "0","profile" to "0 из 5")) {
            val card=hasTestTag("community-metric-$key")
            compose.onNode(card,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            compose.onNode(hasText(value) and hasAnyAncestor(card),useUnmergedTree=true).assertExists()
        }
        await("Подписчики, просмотры и лайки не рассчитываются.",substring=true).performScrollTo().assertIsDisplayed()
        await("Материалов пока нет").performScrollTo().assertIsDisplayed()
        // Return to the top without invoking any data action.
        await("Мастерская материалов").performScrollTo().assertIsDisplayed()
    }

    private fun publicationControls() {
        compose.onNodeWithTag("community-section-PUBLICATIONS").performScrollTo().assertIsDisplayed()
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
        await("Сетевая функция пока не подключена. Лента, чужие профили, лайки, комментарии и счётчики активности не загружаются и не имитируются.")
            .performScrollTo().assertIsDisplayed()
        await("Подтверждённых публикаций нет").performScrollTo().assertIsDisplayed()
        await("Локальные черновики не считаются опубликованными.").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithTag("community-draft-preview").assertCountEquals(0)
    }

    private data class Crop(val w:Int,val h:Int,val pixels:IntArray) { operator fun get(x:Int,y:Int)=pixels[y*w+x] }
    private fun distance(a:Int,b:Int)=maxOf(abs(Color.red(a)-Color.red(b)),abs(Color.green(a)-Color.green(b)),abs(Color.blue(a)-Color.blue(b)))
    private fun crop(node:SemanticsNodeInteraction,captureName:String):Crop {
        compose.waitForIdle()
        val bounds=node.fetchSemanticsNode().boundsInWindow
        val accentBounds=if(captureName=="editorial")compose.onNodeWithTag("community-swiss-tab-accent-OVERVIEW",useUnmergedTree=true)
            .assertIsDisplayed().assertHasNoClickAction().fetchSemanticsNode().boundsInWindow else null
        val full=node.getUnclippedBoundsInRoot();val visible=node.getBoundsInRoot()
        assertEquals((full.right-full.left).value,(visible.right-visible.left).value,1f)
        assertEquals((full.bottom-full.top).value,(visible.bottom-visible.top).value,1f)
        return compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertTrue(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val left=(bounds.left-origin[0]).roundToInt();val top=(bounds.top-origin[1]).roundToInt()
            val w=bounds.width.roundToInt();val h=bounds.height.roundToInt()
            assertTrue(left>=0 && top>=0 && left+w<=view.width && top+h<=view.height)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));val pixels=IntArray(w*h)
                frame.getPixels(pixels,0,w,left,top,w,h)
                if(accentBounds!=null) {
                    val ax=(accentBounds.left-origin[0]).roundToInt();val ay=(accentBounds.top-origin[1]).roundToInt()
                    val aw=accentBounds.width.roundToInt();val ah=accentBounds.height.roundToInt()
                    assertTrue(aw>=24 && ah in 2..4 && ax>=0 && ay>=0 && ax+aw<=view.width && ay+ah<=view.height)
                    val accentPixels=IntArray(aw*ah);frame.getPixels(accentPixels,0,aw,ax,ay,aw,ah)
                    val matches=accentPixels.count{distance(it,brandColor)<=4}
                    assertTrue(matches*100>=accentPixels.size*90)
                    println("COMMUNITY_REFERENCE_CAPTURE_ACCENT_OK pixels=${accentPixels.size} matched=$matches")
                }
                assertTrue(pixels.all{Color.alpha(it)==255})
                check(captureName in setOf("editorial","local-actions"))
                val directory=File(requireNotNull(System.getProperty("dalveter.previewDir")))
                check(directory.isDirectory && !Files.isSymbolicLink(directory.toPath()))
                val buffer=ByteBuffer.allocate(frame.byteCount)
                frame.copyPixelsToBuffer(buffer)
                val frameDigest=MessageDigest.getInstance("SHA-256").digest(buffer.array())
                if(captureName=="editorial") {
                    check(editorialDigest==null)
                    editorialDigest=frameDigest
                    Files.newOutputStream(File(directory,"swiss-community-editorial.png").toPath(),
                        StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use {
                        check(frame.compress(Bitmap.CompressFormat.PNG,100,it))
                    }
                } else {
                    assertArrayEquals("Photo and action must be proven in the same full native frame",
                        requireNotNull(editorialDigest),frameDigest)
                }
                Crop(w,h,pixels)
            } finally { frame.recycle() }
        }
    }

    private fun assertActualPhoto(node:SemanticsNodeInteraction,ref:Bitmap,name:String) {
        val actual=crop(node,"editorial");assertTrue(actual.w>=300 && actual.h==187)
        val scale=maxOf(actual.w/ref.width.toFloat(),actual.h/ref.height.toFloat())
        val dx=(actual.w-ref.width*scale)/2f;val dy=(actual.h-ref.height*scale)/2f
        val samples=mutableListOf<Triple<Int,Int,Int>>();val bins=mutableSetOf<Int>()
        fun bin(q:Int)=(Color.red(q)/32)*64+(Color.green(q)/32)*8+Color.blue(q)/32
        for(y in 10 until actual.h-10 step 4) for(x in 10 until actual.w-10 step 4) {
            val sx=((x+0.5f-dx)/scale-0.5f).roundToInt();val sy=((y+0.5f-dy)/scale-0.5f).roundToInt()
            if(sx !in 2..ref.width-3 || sy !in 2..ref.height-3)continue
            val q=ref.getPixel(sx,sy)
            if(Color.alpha(q)!=255 || (-2..2).any{yy->(-2..2).any{xx->distance(q,ref.getPixel(sx+xx,sy+yy))>25}})continue
            samples.add(Triple(x,y,q));bins.add(bin(q))
        }
        var best=0;var actualBins=0
        for(oy in -1..1)for(ox in -1..1) {
            val matches=samples.mapNotNull{(x,y,p)->actual[x+ox,y+oy].takeIf{distance(it,p)<=30}}
            if(matches.size>best){best=matches.size;actualBins=matches.map(::bin).toSet().size}
        }
        assertTrue("COMMUNITY_SWISS_NATIVE_PHOTO samples=${samples.size} bins=${bins.size} matched=$best actualBins=$actualBins",
            samples.size>=100 && bins.size>=10 && best*100>=samples.size*75 && actualBins>=8)
        println("COMMUNITY_SWISS_NATIVE_PHOTO_OK theme=$name samples=${samples.size} bins=${bins.size} matched=$best actualBins=$actualBins")
    }
}
