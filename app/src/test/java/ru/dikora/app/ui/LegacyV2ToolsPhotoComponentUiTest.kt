package ru.dikora.app.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.ToolsHubScreen
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Actual legacy Tools component, not a root/destination/physical-device test.
 * All callbacks are synthetic local counters; never opens map, location, weather or storage.
 * New decorative bands are independent artwork and are not readings or current conditions.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LegacyV2ToolsPhotoComponentUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val callbackLog = mutableListOf<String>()
    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    private val root = "dalveter-hub-tools"
    private val captionTag = "tools-legacy-photo-caption"
    private val caption = "Иллюстрации · не текущие условия"
    private val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.INTERNET,
        Manifest.permission.POST_NOTIFICATIONS)
    private data class Tile(val key:String,val title:String,val subtitle:String,val tag:String,
        val asset:String?=null,val sha:String?=null)
    private val mapTiles = listOf(
        Tile("map","Карта и места","Точки и маршруты","dalveter-hub-section-0-action-0"),
        Tile("offline","Офлайн-карты","Пакеты территорий и состояние данных","dalveter-hub-section-0-action-1"),
    )
    private val tiles = listOf(
        Tile("weather","Прогноз и небесные явления","Погода, наблюдения, восход и закат","dalveter-hub-section-1-action-0",
            "images/dalveter/themes-v2/lake.webp","0b235bbae5ae121d1d3f9fe46384a7b4524a961fc14d6b77c4ab68242c02c965"),
        Tile("field","Полевые расчёты","Измерения в полевом режиме","dalveter-hub-section-2-action-0",
            "images/dalveter/themes-v2/graphite.webp","a0ca4be099d627db259bab5e42acfc29337747c13897c11aac0a1283298736bb"),
        Tile("gear","Снаряжение","Комплекты и расчёт веса","dalveter-hub-section-2-action-1",
            "images/dalveter/themes-v2/wood.webp","55ee63d5daa167473af3a4ef430747b515569323321aff358409006e6822189a"),
        Tile("knowledge","Справочник","Виды, статьи и определители","dalveter-hub-section-3-action-0",
            "images/dalveter/themes-v2/taiga.webp","6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17"),
        Tile("ai","Локальный помощник","Ответы и анализ доступных материалов","dalveter-hub-section-3-action-1",
            "images/dalveter/themes-v2/aurora.webp","f2b6d488f39185143018a19c4fe7fe83f630f4ecbb24cdab572cb42660202925"),
        Tile("safety","План безопасности","Контрольное время и памятки","dalveter-hub-section-4-action-0",
            "images/dalveter/themes-v2/stone.webp","a0c3298529584aa557602aad968bd24826fb745604a7b88420ea7a8a2804afe4"),
        Tile("catalog","Каталог инструментов","Поиск по функциям приложения","dalveter-hub-section-5-action-0",
            "images/dalveter/themes-v2/marble.webp","de1abb785a1d197b89935d7e86d913cd3d66e2c5cd4ecf1eb6f7d1f9fc20c9e3"),
    )
    @Test fun taigaLegacyPhotoBands() = normal(AppearanceBasePalette.TAIGA_V2)
    @Test fun marbleLegacyPhotoBands() = normal(AppearanceBasePalette.MARBLE_V2)
    @Test fun auroraLegacyPhotoBands() = normal(AppearanceBasePalette.AURORA_V2)
    @Test fun graphiteLegacyPhotoBands() = normal(AppearanceBasePalette.GRAPHITE_V2)
    @Test fun woodLegacyPhotoBands() = normal(AppearanceBasePalette.WOOD_V2)
    @Test fun lakeLegacyPhotoBands() = normal(AppearanceBasePalette.LAKE_V2)
    @Test fun stoneLegacyPhotoBands() = normal(AppearanceBasePalette.STONE_V2)
    @Test fun legacyOffKeepsOriginalTilesWithoutPhotoBands() = fallback(false)
    @Test fun legacyEnlargedKeepsOriginalTilesWithoutPhotoBands() = fallback(true)

    private fun render(palette:AppearanceBasePalette,mode:AppearanceGlassMode,large:Boolean=false):AppearanceSettings {
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(*permissions)
        val settings=AppearanceSettings(basePalette=palette,cardShape=AppearanceCardShape.ROUNDED,
            density=AppearanceDensity.COMFORTABLE,glassMode=mode,glassIntensity=50,
            iconStyle=AppearanceIconStyle.OUTLINE,motion=AppearanceMotion.OFF)
        fun record(key:String):()->Unit = { callbackLog.add(key) }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,if(large)2f else 1f)) {
                DikoraAppearanceTheme(darkTheme=false,appearance=settings) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.LEGACY) {
                        Box(Modifier.size(if(large)320.dp else 390.dp,if(large)760.dp else 844.dp)) {
                            ToolsHubScreen(onOpenCatalog=record("catalog"),onOpenKnowledge=record("knowledge"),
                                onOpenAi=record("ai"),onOpenGear=record("gear"),onOpenSafety=record("safety"),
                                onOpenWeather=record("weather"),onOpenOfflineCenter={error("Map/offline route is outside fixture")},
                                onOpenFieldMode=record("field"),onOpenPlaces={error("Map route is outside fixture")},
                                onOpenDirectFieldTool={error("Legacy grammar must not select direct Swiss tools")})
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        return settings
    }

    private fun normal(palette:AppearanceBasePalette) {
        val settings=render(palette,AppearanceGlassMode.FROST)
        val scheme=resolveDalveterAppearanceScheme(settings,false)
        val context=compose.activity.applicationContext
        assertEquals(7,tiles.map{it.asset}.distinct().size)
        for(tile in tiles) {
            val bytes=context.assets.open(requireNotNull(tile.asset)).use{it.readBytes()}
            assertEquals(tile.sha,MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)})
        }
        val cap=compose.onAllNodesWithTag(captionTag,useUnmergedTree=true).fetchSemanticsNodes()
        assertTrue(cap.size<=1)
        if(cap.size==1) {
            val node=compose.onNodeWithTag(captionTag,useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertTextEquals(caption)
            completeText(node,caption)
        }
        // Existing map/offline tiles are checked but never clicked or decorated by this change.
        for(tile in mapTiles) {
            val card=card(tile).performScrollTo().assertIsDisplayed().assertHasClickAction()
            val mapBounds=card.getUnclippedBoundsInRoot()
            assertTrue((mapBounds.right-mapBounds.left).value>=48f)
            completeTile(tile)
            compose.onNodeWithTag(photoTag(tile.key),useUnmergedTree=true).assertDoesNotExist()
        }
        val seen=mutableListOf<String>()
        var pairFieldWidth:Float?=null;var pairFieldHeight:Float?=null
        var pairKnowledgeWidth:Float?=null;var pairKnowledgeHeight:Float?=null
        for(tile in tiles) {
            val card=card(tile).performScrollTo().assertIsDisplayed().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val cb=card.getUnclippedBoundsInRoot()
            val icon=compose.onNodeWithTag("${tile.tag}-icon",useUnmergedTree=true).assertIsDisplayed()
            val arrow=compose.onNodeWithTag("${tile.tag}-arrow",useUnmergedTree=true).assertIsDisplayed()
            assertUnclipped(icon,"icon");assertUnclipped(arrow,"arrow")
            val label=label(tile,tile.title);val detail=label(tile,tile.subtitle)
            completeText(label,tile.title);completeText(detail,tile.subtitle)
            if(tile.key=="field") {pairFieldWidth=(cb.right-cb.left).value;pairFieldHeight=(cb.bottom-cb.top).value}
            if(tile.key=="gear") {assertEquals(requireNotNull(pairFieldWidth),(cb.right-cb.left).value,1f);assertEquals(requireNotNull(pairFieldHeight),(cb.bottom-cb.top).value,1f)}
            if(tile.key=="knowledge") {pairKnowledgeWidth=(cb.right-cb.left).value;pairKnowledgeHeight=(cb.bottom-cb.top).value}
            if(tile.key=="ai") {assertEquals(requireNotNull(pairKnowledgeWidth),(cb.right-cb.left).value,1f);assertEquals(requireNotNull(pairKnowledgeHeight),(cb.bottom-cb.top).value,1f)}
            // Baseline ZERO is allowed to reach only the final expected RED assertion.
            val matches=compose.onAllNodesWithTag(photoTag(tile.key),useUnmergedTree=true).fetchSemanticsNodes()
            assertTrue(matches.size<=1)
            if(matches.size==1) {
                val photo=compose.onNode(hasTestTag(photoTag(tile.key)) and hasAnyAncestor(hasTestTag(tile.tag)),useUnmergedTree=true)
                    .assertIsDisplayed().assertHeightIsAtLeast(64.dp)
                assertUnclipped(photo,"band")
                photo.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick).not())
                photo.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
                val pb=photo.getBoundsInRoot()
                assertTrue("opaque band spans existing content width",(pb.right-pb.left).value in ((cb.right-cb.left).value-30f)..((cb.right-cb.left).value-22f))
                assertTrue((pb.bottom-pb.top).value<=80f)
                assertTrue(pb.top.value>=maxOf(icon.getBoundsInRoot().bottom.value,arrow.getBoundsInRoot().bottom.value)-1f)
                assertTrue(pb.bottom.value<=label.getBoundsInRoot().top.value+1f)
                assertTrue(pb.left.value>=cb.left.value&&pb.right.value<=cb.right.value)
                verifyPhoto(tile,photo)
                seen.add(tile.key)
            }
            verifyContrast(card,label,detail,scheme.onSurface,scheme.onSurfaceVariant)
        }
        // The photos must never replace actionable text or introduce another target.
        assertTrue(seen.isEmpty()||seen.size==7)
        assertEquals(if(seen.isEmpty())0 else 1,cap.size)
        verifyControlsAndCallbacks()
        verifyNoPermissions()
        println("LEGACY_V2_PHOTO_TERMINAL palette=${palette.name} labels=18 routes=7 mapsOpened=0 photos=${seen.size} caption=${cap.size} controls=3 syntheticComponent=1")
        assertEquals("LEGACY_V2_PHOTO_REQUIRED expected=7 caption=1",7 to 1,seen.size to cap.size)
    }

    private fun fallback(large:Boolean) {
        render(AppearanceBasePalette.TAIGA_V2,if(large)AppearanceGlassMode.FROST else AppearanceGlassMode.OFF,large)
        for(tile in mapTiles+tiles) {
            val c=card(tile).performScrollTo().assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            completeTile(tile)
            if(large){val bounds=c.getUnclippedBoundsInRoot();assertTrue((bounds.right-bounds.left).value>=280f)}
            compose.onNodeWithTag(photoTag(tile.key),useUnmergedTree=true).assertDoesNotExist()
        }
        compose.onNodeWithTag(captionTag,useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("$root-search").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("$root-edit-favorites").performScrollTo().assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("$root-only-favorites").performScrollTo().assertIsDisplayed().assertIsOff().assertHeightIsAtLeast(48.dp)
        verifyNoPermissions()
        compose.runOnIdle{assertTrue(callbackLog.isEmpty())}
        println("LEGACY_V2_PHOTO_FALLBACK mode=${if(large)"large" else "off"} originalRows=9 photos=0 caption=0 controls=3 syntheticComponent=1")
    }

    private fun photoTag(key:String)="tools-legacy-photo-$key"
    private fun card(tile:Tile)=compose.onNode(hasTestTag(tile.tag) and button and hasText(tile.title) and hasClickAction())
    private fun label(tile:Tile,value:String)=compose.onNode(hasText(value) and hasAnyAncestor(hasTestTag(tile.tag)) and
        SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).assertIsDisplayed()
    private fun completeTile(tile:Tile) { completeText(label(tile,tile.title),tile.title);completeText(label(tile,tile.subtitle),tile.subtitle) }
    private fun assertUnclipped(node:SemanticsNodeInteraction,label:String) {
        val visible=node.getBoundsInRoot(); val full=node.getUnclippedBoundsInRoot()
        assertEquals("$label width",(full.right-full.left).value,(visible.right-visible.left).value,1f)
        assertEquals("$label height",(full.bottom-full.top).value,(visible.bottom-visible.top).value,1f)
    }
    private fun completeText(node:SemanticsNodeInteraction,value:String) {
        assertUnclipped(node,value)
        val results=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(results))}
        val l=results.single();val b=node.fetchSemanticsNode().boundsInWindow
        assertEquals(value,l.layoutInput.text.text)
        assertEquals(value.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        assertFalse(l.didOverflowHeight||l.multiParagraph.didExceedMaxLines||(0 until l.lineCount).any(l::isLineEllipsized))
        for(i in 0 until l.lineCount) assertTrue(l.getLineLeft(i)>=-1f&&l.getLineRight(i)<=b.width+1f&&l.getLineTop(i)>=-1f&&l.getLineBottom(i)<=b.height+1f)
    }
    private fun verifyPhoto(tile:Tile,node:SemanticsNodeInteraction) {
        val path=requireNotNull(tile.asset)
        val wrongPath=requireNotNull(tiles[(tiles.indexOf(tile)+1)%tiles.size].asset)
        assertTrue(path!=wrongPath)
        compose.waitUntil(20_000){listOf(path,wrongPath).all{p->DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(p,384))?.let{!it.isRecycled&&it.width>0&&it.height>0}==true}}
        compose.waitForIdle()
        val pb=node.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val bitmap=requireNotNull(DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(path,384)))
            val wrong=requireNotNull(DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(wrongPath,384)))
            val view=compose.activity.window.decorView
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));val origin=IntArray(2);view.getLocationInWindow(origin)
                // Same pixel-center, integer crop and bilinear oracle as exact accepted Swiss photo test.
                // This new component fixture does not change that accepted test.
                fun reference(source:Bitmap,px:Double,py:Double):Int {
                    val scale=maxOf(pb.width/source.width,pb.height/source.height)
                    val dw=(source.width*scale).roundToInt();val dh=(source.height*scale).roundToInt()
                    val dx=((pb.width.roundToInt()-dw)/2f).roundToInt();val dy=((pb.height.roundToInt()-dh)/2f).roundToInt()
                    val sx=((px-dx)*source.width/dw-.5).coerceIn(0.0,source.width-1.0)
                    val sy=((py-dy)*source.height/dh-.5).coerceIn(0.0,source.height-1.0)
                    val x0=sx.toInt();val y0=sy.toInt()
                    val x1=(x0+1).coerceAtMost(source.width-1);val y1=(y0+1).coerceAtMost(source.height-1)
                    val fx=sx-x0;val fy=sy-y0
                    val a=source.getPixel(x0,y0);val b=source.getPixel(x1,y0)
                    val c=source.getPixel(x0,y1);val d=source.getPixel(x1,y1)
                    fun channel(shift:Int):Int {
                        fun value(pixel:Int)=(pixel shr shift) and 255
                        return ((1-fx)*(1-fy)*value(a)+fx*(1-fy)*value(b)+(1-fx)*fy*value(c)+fx*fy*value(d)).roundToInt().coerceIn(0,255)
                    }
                    return android.graphics.Color.argb(channel(24),channel(16),channel(8),channel(0))
                }
                fun delta(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift)and 255)-((b shr shift)and 255))}
                var matched=0;var flat=0;var wrongAsset=0
                val colors=mutableSetOf<Int>();val samples=listOf(.15f,.3f,.45f,.6f,.75f,.9f)
                for(u in samples)for(v in samples) {
                    val x=(pb.left+pb.width*u-origin[0]).toInt(); val y=(pb.top+pb.height*v-origin[1]).toInt()
                    assertTrue(x in 0 until frame.width&&y in 0 until frame.height)
                    val actual=frame.getPixel(x,y);assertEquals(255,android.graphics.Color.alpha(actual));colors.add(actual)
                    val px=x+origin[0]+.5-pb.left;val py=y+origin[1]+.5-pb.top
                    val expected=reference(bitmap,px,py);assertEquals(255,android.graphics.Color.alpha(expected))
                    if(delta(actual,expected)<=80)matched++
                    if(delta(actual,android.graphics.Color.WHITE)<=80)flat++
                    if(delta(actual,reference(wrong,px,py))<=80)wrongAsset++
                }
                assertTrue("Native opaque original band",matched>=29&&colors.size>=12)
                assertTrue("Flat white and wrong source must be rejected",flat<29&&wrongAsset<29)
                println("LEGACY_V2_NATIVE_PHOTO route=${tile.key} samples=36 matching=$matched colors=${colors.size} flat=$flat wrongAsset=$wrongAsset")
            } finally {frame.recycle()}
        }
    }
    private fun verifyContrast(card:SemanticsNodeInteraction,title:SemanticsNodeInteraction,detail:SemanticsNodeInteraction,titleColor:Color,detailColor:Color) {
        val cb=card.fetchSemanticsNode().boundsInWindow;val tb=title.fetchSemanticsNode().boundsInWindow;val db=detail.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));val origin=IntArray(2);view.getLocationInWindow(origin)
                fun ratio(a:Color,b:Color):Float {val x=a.luminance();val y=b.luminance();return(maxOf(x,y)+.05f)/(minOf(x,y)+.05f)}
                for((b,ink) in listOf(tb to titleColor,db to detailColor)) {
                    val y=((b.top+b.bottom)/2f-origin[1]).toInt()
                    for(xf in listOf(cb.left+8f,cb.right-8f)) {
                        val x=(xf-origin[0]).toInt();assertTrue(x in 0 until frame.width&&y in 0 until frame.height)
                        val pixel=frame.getPixel(x,y);assertEquals(255,android.graphics.Color.alpha(pixel))
                        assertTrue("Text/background native contrast",ratio(ink,Color(pixel))>=4.5f)
                    }
                }
            } finally {frame.recycle()}
        }
    }
    private fun verifyControlsAndCallbacks() {
        val search=compose.onNodeWithTag("$root-search").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        search.performTextInput("Справочник")
        val typedQuery=SemanticsMatcher.expectValue(SemanticsProperties.EditableText,androidx.compose.ui.text.AnnotatedString("Справочник"))
        search.assert(typedQuery)
        compose.onAllNodes(typedQuery).assertCountEquals(1)
        val knowledgeCard=hasText("Справочник") and button and hasClickAction()
        compose.onAllNodes(knowledgeCard).assertCountEquals(1)
        compose.onNode(knowledgeCard).performScrollTo().assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText("Каталог инструментов").assertDoesNotExist()
        compose.onNodeWithTag("$root-clear-search").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("$root-edit-favorites").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Закрепить: Справочник").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("$root-edit-favorites").performScrollTo().performClick()
        compose.onNodeWithTag("$root-only-favorites").performScrollTo().assertHeightIsAtLeast(48.dp).assertIsOff().performClick()
        compose.onAllNodes(knowledgeCard).assertCountEquals(1)
        compose.onNode(knowledgeCard).performScrollTo().assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText("Каталог инструментов").assertDoesNotExist()
        compose.onNodeWithTag("$root-only-favorites").performScrollTo().assertIsOn().performClick()
        compose.runOnIdle{assertTrue(callbackLog.isEmpty())}
        for(tile in tiles)card(tile).performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle{assertEquals(tiles.map{it.key},callbackLog)}
    }
    private fun verifyNoPermissions() {
        val context=compose.activity.applicationContext
        for(permission in permissions)assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(permission))
    }
}
