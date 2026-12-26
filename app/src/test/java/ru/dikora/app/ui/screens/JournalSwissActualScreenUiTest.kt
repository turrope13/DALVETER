package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.journal.*
import ru.dikora.app.data.planner.*
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.*

/** Actual JournalScreen with fresh empty in-memory Room and read-only synthetic
 * ancillary repositories. No personal data, location, user image, save or export. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalSwissActualScreenUiTest {
    private val compose=createComposeRule()
    private var nativeRoot: android.view.View? = null
    private var ownedDb: JournalDatabase? = null
    private var ownedCacheKey: String? = null
    @get:Rule val rules: RuleChain = RuleChain.outerRule(TestRule { statement, _ ->
        object : Statement() {
            override fun evaluate() {
                var primary: Throwable? = null
                try {
                    statement.evaluate()
                } catch (failure: Throwable) {
                    primary = failure
                    throw failure
                } finally {
                    try {
                        // Inner Compose/ActivityScenario disposal precedes closing our database.
                        try { ownedDb?.close() } finally { ownedCacheKey?.let { DikoraAssetBitmapCache.drop(it) } }
                    } catch (cleanupFailure: Throwable) {
                        val first = primary
                        if (first == null) throw cleanupFailure
                        if (first !== cleanupFailure) first.addSuppressed(cleanupFailure)
                    }
                }
            }
        }
    }).around(compose)

    @Test fun canonicalSwissOffUsesExactWoodReferenceAndRealActionCallback() =
        verify("canonical-off",AppearanceBasePalette.SWISS,"wood",true,AppearanceGlassMode.OFF,0)
    @Test fun canonicalSwissClearStillUsesExactWoodReference() =
        verify("canonical-clear",AppearanceBasePalette.SWISS,"wood",true,AppearanceGlassMode.CLEAR,65)
    @Test fun taigaUsesOwnThemePhoto() = verify("taiga",AppearanceBasePalette.TAIGA_V2,"taiga",true)
    @Test fun marbleUsesOwnThemePhoto() = verify("marble",AppearanceBasePalette.MARBLE_V2,"marble",true)
    @Test fun auroraUsesOwnThemePhoto() = verify("aurora",AppearanceBasePalette.AURORA_V2,"aurora",true)
    @Test fun graphiteUsesOwnThemePhoto() = verify("graphite",AppearanceBasePalette.GRAPHITE_V2,"graphite",true)
    @Test fun woodUsesOwnThemePhoto() = verify("wood",AppearanceBasePalette.WOOD_V2,"wood",true)
    @Test fun lakeUsesOwnThemePhoto() = verify("lake",AppearanceBasePalette.LAKE_V2,"lake",true)
    @Test fun stoneUsesOwnThemePhoto() = verify("stone",AppearanceBasePalette.STONE_V2,"stone",true)
    @Test fun oldGrammarDoesNotGainSwissArt() = verify("old-grammar",AppearanceBasePalette.WOOD_V2,"wood",false,grammar=DalveterVisualGrammar.LEGACY)
    @Test fun legacyPaletteDoesNotGainSwissArt() = verify("legacy-palette",AppearanceBasePalette.PEARL,"wood",false)
    @Test fun olderV2OffDoesNotGainSwissArt() = verify("v2-off",AppearanceBasePalette.WOOD_V2,"wood",false,AppearanceGlassMode.OFF)
    @Test fun olderV2ZeroDoesNotGainSwissArt() = verify("v2-zero",AppearanceBasePalette.WOOD_V2,"wood",false,intensity=0)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedCanonicalUsesOldLayoutWithoutDecor() = verify("large",AppearanceBasePalette.SWISS,"wood",false,AppearanceGlassMode.OFF,0,font=2f,width=320,height=760)
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-land-mdpi",fontScale=1f)
    fun landscapeCanonicalUsesOldLayoutWithoutDecor() = verify("landscape",AppearanceBasePalette.SWISS,"wood",false,AppearanceGlassMode.OFF,0,width=844,height=390)

    private fun verify(scope:String,palette:AppearanceBasePalette,name:String,positive:Boolean,
        glass:AppearanceGlassMode=AppearanceGlassMode.FROST,intensity:Int=65,grammar:DalveterVisualGrammar=DalveterVisualGrammar.SWISS,
        font:Float=1f,width:Int=390,height:Int=844) {
        // Proven prior JournalVisualMatrixTest uses the real JournalScreen with
        // a fresh in-memory Room database and read-only synthetic repositories.
        // No root singleton, saved user records, contacts, locations or export.
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(ctx.javaClass==Application::class.java)
        val local=ctx.getSharedPreferences("dikora_local",Context.MODE_PRIVATE)
        val legacy=local.getString("journal_entries",null)
        val placesRaw=local.getString("saved_places",null)
        val legacyPresent=local.contains("journal_entries");val placesPresent=local.contains("saved_places")
        fun rawGuard() {
            assertTrue(legacy==null || legacy=="[]")
            assertTrue(placesRaw==null || placesRaw=="[]")
            assertTrue(local.getString("journal_entries",null)==legacy && local.contains("journal_entries")==legacyPresent)
            assertTrue(local.getString("saved_places",null)==placesRaw && local.contains("saved_places")==placesPresent)
            assertTrue(!local.contains("home_region_id_v1"))
            assertTrue(!ctx.getSharedPreferences("map_network",Context.MODE_PRIVATE).getBoolean("enabled",false))
            for(n in listOf("dikora_journal_preferences","dikora_place_visits")) assertTrue(ctx.getSharedPreferences(n,Context.MODE_PRIVATE).all.isEmpty())
        }
        rawGuard()
        val db=Room.inMemoryDatabaseBuilder(ctx,JournalDatabase::class.java).build().also{ownedDb=it}
        val places=LocalPlaceRepository(LocalStore(ctx),InternalPlacePhotoStorage(ctx))
        val visits=PlaceVisitStore(ctx)
        val journal=JournalRepository(db,InternalJournalPhotoStore(ctx),visits)
        val gear=GearRepository(object:GearStorage {
            override fun load()=GearLoadResult.Success(GearSnapshot(emptyList(),emptyList()))
            override fun update(transform:(GearSnapshot)->GearSnapshot):GearUpdateResult=error("Unexpected Gear write")
        },InternalGearPhotoStorage(ctx))
        val journalGear=JournalGearRepository(object:JournalGearStorage {
            override fun load()=JournalGearListResult.Success(emptyMap())
            override fun update(transform:(Map<String,JournalGearSelection>)->Map<String,JournalGearSelection>):JournalGearUpdateResult=error("Unexpected Journal gear write")
        })
        val planner=PlannerRepository(object:PlannerStorage {
            override fun load()=PlannerLoadResult.Success(emptyList())
            override fun update(transform:(List<PlannerPlan>)->List<PlannerPlan>):PlannerUpdateResult=error("Unexpected Planner write")
        })
        val favorites=JournalFavoriteStore(ctx)
        val path="images/dalveter/themes-v2/$name.webp";val cacheKey=DikoraAssetBitmapCache.key(path,384)
        ownedCacheKey=cacheKey
        DikoraAssetBitmapCache.drop(cacheKey)
        val settings=AppearanceSettings(basePalette=palette,glassMode=glass,glassIntensity=intensity,motion=AppearanceMotion.OFF)
        fun assertDataEmpty()=runBlocking { withContext(Dispatchers.IO) {
            for(table in listOf("journal_outings","journal_events","journal_photos"))
                db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use { c ->
                    assertTrue(c.moveToFirst() && c.getLong(0)==0L && !c.moveToNext())
                }
        } }
        run {
            val ref=if(positive)requireNotNull(runBlocking{withContext(Dispatchers.IO){
                DikoraAssetBitmapCache.prefetch(ctx,path,384)
            }}).also { assertEquals(384,it.width);assertEquals(384,it.height) } else null
            assertDataEmpty()
            var fill=0;var canvas=0
            var actualWidth=0;var actualHeight=0;var actualFont=0f
            compose.setContent {
                val config=LocalConfiguration.current;val density=LocalDensity.current
                val view=LocalView.current
                SideEffect { nativeRoot=view.rootView }
                DikoraAppearanceTheme(darkTheme=false,appearance=settings) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides grammar) {
                        val tokens=resolveDalveterSwissPresentation(MaterialTheme.colorScheme,settings)
                        SideEffect { fill=tokens.actionFill.toArgb();canvas=tokens.canvas.toArgb()
                            actualWidth=config.screenWidthDp;actualHeight=config.screenHeightDp;actualFont=density.fontScale }
                        JournalScreen(journal,gear,journalGear,places,visits,favorites,planner,
                            onOpenPlan={error("No plan action")},onOpenGearCatalog={error("No gear action")})
                    }
                }
            }
            compose.runOnIdle { assertEquals(width,actualWidth);assertEquals(height,actualHeight);assertEquals(font,actualFont,0f) }
            val list=compose.onNode(hasScrollToIndexAction())
            compose.waitUntil(20_000){runCatching{list.performScrollToNode(hasText("Записей выездов пока нет"))}.isSuccess}
            compose.onNodeWithText("Записей выездов пока нет").performScrollTo().assertIsDisplayed()
            val favoriteMatcher=hasText("Избранное") and hasClickAction() and isEnabled()
            compose.waitUntil(15_000){runCatching{list.performScrollToNode(favoriteMatcher)}.isSuccess}
            compose.waitUntil(15_000){compose.onAllNodes(favoriteMatcher).fetchSemanticsNodes().size==1}
            compose.onNode(favoriteMatcher).assertIsEnabled().assertIsNotSelected()
            list.performScrollToIndex(0)
            compose.onNodeWithText("Дневник",useUnmergedTree=true).assertIsDisplayed()
            compose.onNodeWithText("Выезды, наблюдения и воспоминания").assertIsDisplayed()
            val mode=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Tab)
            compose.onNode(mode and hasText("История")).assertIsSelected()
            compose.onNode(mode and hasText("Аналитика")).assertHasClickAction()
            val start=hasText("Начать выезд") and hasClickAction()
            list.performScrollToNode(start)
            val button=compose.onNode(start).assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            button.performTouchInput{click(center)}
            val dialog=hasText("Начать выезд") and hasAnyAncestor(isDialog())
            compose.onNode(dialog).assertIsDisplayed()
            dismissActualDialog()
            assertDataEmpty();rawGuard()
            list.performScrollToIndex(0)
            println("JOURNAL_SWISS_ACTUAL_CONTROLS_OK scope=$scope")
            if(!positive) {
                compose.onNodeWithTag("journal-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
                compose.onNodeWithTag("journal-swiss-start").assertDoesNotExist()
                assertNull(DikoraAssetBitmapCache.get(cacheKey))
                println("JOURNAL_SWISS_ACTUAL_FALLBACK_OK scope=$scope")
                return
            }
            val count=compose.onAllNodesWithTag("journal-swiss-editorial-heading",useUnmergedTree=true).fetchSemanticsNodes().size
            assertEquals("JOURNAL_SWISS_ACTUAL_REQUIRED scope=$scope actual=$count",1,count)
            val heading=compose.onNodeWithTag("journal-swiss-editorial-heading",useUnmergedTree=true).assertIsDisplayed()
            val title=compose.onNodeWithText("Дневник",useUnmergedTree=true).assertIsDisplayed()
            val layouts=mutableListOf<TextLayoutResult>()
            title.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
            val l=layouts.single();assertEquals(32.sp,l.layoutInput.style.fontSize);assertEquals(FontWeight.Black,l.layoutInput.style.fontWeight)
            assertFalse(l.didOverflowHeight);assertEquals("Дневник".length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
            val photo=compose.onNodeWithTag("journal-swiss-photo",useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
                .assertWidthIsAtLeast(300.dp).assertHeightIsEqualTo(187.dp)
            val label=compose.onNodeWithText("Иллюстрация · не личная запись",useUnmergedTree=true).assertIsDisplayed()
            assertTrue(title.getUnclippedBoundsInRoot().bottom<=photo.getUnclippedBoundsInRoot().top)
            assertTrue(photo.getUnclippedBoundsInRoot().bottom<=label.getUnclippedBoundsInRoot().top)
            assertPhoto(photo,requireNotNull(ref),name)
            list.performScrollToNode(hasTestTag("journal-swiss-start"))
            val action=compose.onNodeWithTag("journal-swiss-start").assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                .assertTextEquals("Начать выезд").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            val cut=crop(action)
            assertTrue(cut.w>=300 && cut.h>=54)
            assertTrue(distance(cut[cut.w-6,5],fill)<=4)
            assertTrue(distance(cut[cut.w-6,cut.h-6],canvas)<=4)
            assertTrue(distance(cut[5,cut.h-6],fill)<=4)
            action.performTouchInput{click(center)}
            compose.onNode(dialog).assertIsDisplayed()
            dismissActualDialog()
            assertDataEmpty();rawGuard()
            println("JOURNAL_SWISS_ACTUAL_NATIVE_OK scope=$scope photoHeight=187 diagonalNative=true actualDialog=1")
        }
    }

    private fun dismissActualDialog() {
        val cancel=hasText("Отмена") and hasAnyAncestor(isDialog()) and hasClickAction()
        compose.onAllNodes(cancel).assertCountEquals(1)
        compose.onNode(cancel).assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    private data class Crop(val w:Int,val h:Int,val pixels:IntArray) { operator fun get(x:Int,y:Int)=pixels[y*w+x] }
    private fun distance(a:Int,b:Int)=maxOf(abs(Color.red(a)-Color.red(b)),abs(Color.green(a)-Color.green(b)),abs(Color.blue(a)-Color.blue(b)))
    private fun crop(node:SemanticsNodeInteraction):Crop {
        compose.waitForIdle()
        val bounds=node.fetchSemanticsNode().boundsInWindow
        val full=node.getUnclippedBoundsInRoot();val visible=node.getBoundsInRoot()
        assertEquals((full.right-full.left).value,(visible.right-visible.left).value,1f);assertEquals((full.bottom-full.top).value,(visible.bottom-visible.top).value,1f)
        return compose.runOnIdle {
            val view=requireNotNull(nativeRoot)
            assertTrue(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val left=(bounds.left-origin[0]).roundToInt();val top=(bounds.top-origin[1]).roundToInt()
            val w=bounds.width.roundToInt();val h=bounds.height.roundToInt()
            assertTrue(left>=0 && top>=0 && left+w<=view.width && top+h<=view.height)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));val pixels=IntArray(w*h)
                frame.getPixels(pixels,0,w,left,top,w,h)
                assertTrue(pixels.all{Color.alpha(it)==255});Crop(w,h,pixels)
            } finally { frame.recycle() }
        }
    }

    private fun assertPhoto(node:SemanticsNodeInteraction,ref:Bitmap,name:String) {
        val actual=crop(node);assertTrue(actual.w>=300 && actual.h==187)
        val scale=maxOf(actual.w/384f,actual.h/384f)
        val dx=(actual.w-384*scale)/2f;val dy=(actual.h-384*scale)/2f
        val samples=mutableListOf<Triple<Int,Int,Int>>();val bins=mutableSetOf<Int>()
        fun bin(q:Int)=(Color.red(q)/32)*64+(Color.green(q)/32)*8+Color.blue(q)/32
        for(y in 10 until actual.h-10 step 4) for(x in 10 until actual.w-10 step 4) {
            val sx=((x+0.5f-dx)/scale-0.5f).roundToInt();val sy=((y+0.5f-dy)/scale-0.5f).roundToInt()
            if(sx !in 2..381 || sy !in 2..381)continue
            val q=ref.getPixel(sx,sy)
            if(Color.alpha(q)!=255 || (-2..2).any{yy->(-2..2).any{xx->distance(q,ref.getPixel(sx+xx,sy+yy))>25}})continue
            samples.add(Triple(x,y,q));bins.add(bin(q))
        }
        var best=0;var actualBins=0
        for(oy in -1..1)for(ox in -1..1) {
            val matches=samples.mapNotNull{(x,y,p)->actual[x+ox,y+oy].takeIf{distance(it,p)<=30}}
            if(matches.size>best){best=matches.size;actualBins=matches.map(::bin).toSet().size}
        }
        assertTrue("JOURNAL_SWISS_NATIVE_PHOTO samples=${samples.size} bins=${bins.size} matched=$best actualBins=$actualBins",
            samples.size>=100 && bins.size>=10 && best*100>=samples.size*75 && actualBins>=8)
        println("JOURNAL_SWISS_NATIVE_PHOTO_OK theme=$name samples=${samples.size} bins=${bins.size} matched=$best actualBins=$actualBins")
    }
}
