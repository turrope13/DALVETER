package ru.dikora.app.ui.screens

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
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
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.KNOWLEDGE_THUMBNAIL_EDGE
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

/** Diagnostic of actual production KnowledgeScreen and its existing scroll semantics;
 * real pinned public catalogue, read-only synthetic stores, no map or article actions.
 * It does not interpret initial viewport cropping as a text accessibility defect. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeFishHorizontalRowsAccessibilityUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
    fun normalFishRowsReachBothEndpoints() = verify(390,844,1f,"390_100")

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun enlargedFishRowsReachBothEndpoints() = verify(320,760,2f,"320_200")

    private fun verify(width:Int,height:Int,font:Float,device:String) {
        val context=compose.activity.applicationContext
        val permissions=arrayOf(Manifest.permission.INTERNET,Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(*permissions)
        val privateNames=listOf("dikora_knowledge_personal","dikora_knowledge_search","dikora_knowledge_collections")
        val writes=AtomicInteger()
        fun noWrites() {
            for(permission in permissions) assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(permission))
            for(name in privateNames) assertTrue(context.getSharedPreferences(name,Context.MODE_PRIVATE).all.isEmpty())
            assertEquals(0,writes.get())
        }
        noWrites()
        val catalogue=AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        assertEquals(59,catalogue.revision)
        assertEquals(1000,catalogue.articles.map{it.id}.toSet().size)
        assertEquals(999,catalogue.articles.count{!it.isArchived})
        val fish=catalogue.articles.single{it.id=="fish-roach"}
        val fishPath=requireNotNull(fish.imageAssetPath)
        assertEquals("knowledge/photos/efd8f6f221523b6c6a20aecbffcf941fe1b9405d4f745cd1f4370f203e7a0f03.webp",fishPath)
        val gallery=BundledKnowledgePhotoCredits.gallery(context,fish.id,fishPath)
        assertEquals(0,gallery.omittedCount);assertEquals(fishPath,gallery.photos.single().path)
        assertEquals("CC-BY-SA-3.0",gallery.photos.single().license)
        fun unexpectedWrite():Nothing {
            writes.incrementAndGet()
            error("Read-only synthetic layout fixture")
        }
        val catalogStorage=object:KnowledgeCatalogStorage {
            override fun load()=KnowledgeCatalogLoadResult.Success(catalogue)
            override fun replace(catalog:KnowledgeCatalog):KnowledgeWriteResult=unexpectedWrite()
        }
        val personalStorage=object:KnowledgePersonalStorage {
            override fun load()=KnowledgePersonalLoadResult.Success(emptyList())
            override fun update(transform:(List<KnowledgePersonalRecord>)->List<KnowledgePersonalRecord>):KnowledgeWriteResult=unexpectedWrite()
        }
        val collectionStorage=object:KnowledgeCollectionStorage {
            override fun load()=CollectionLoadResult.Success(CollectionDocument())
            override fun update(transform:(CollectionDocument)->CollectionDocument):CollectionWriteResult=unexpectedWrite()
        }
        val repo=KnowledgeRepository(catalogStorage,personalStorage,KnowledgeCatalogProvider{Result.success(catalogue)})
        val collections=KnowledgeCollectionRepository(collectionStorage)
        val appearance=AppearanceCodec.decode("4|swiss|default|outline|off|50|normal|comfortable|inherit|system|flat")
        var actualWidth=0;var actualHeight=0;var actualFont=0f;var actualDensity=0f
        var primary:Throwable?=null
        fun stage(row:String,endpoint:String,check:String) {
            println("R59_SCROLL_STAGE device=$device row=$row endpoint=$endpoint check=$check")
        }
        try {
            compose.setContent {
                val configuration=LocalConfiguration.current;val density=LocalDensity.current
                DikoraAppearanceTheme(darkTheme=false,appearance=appearance) {
                    SideEffect {
                        actualWidth=configuration.screenWidthDp;actualHeight=configuration.screenHeightDp
                        actualFont=density.fontScale;actualDensity=density.density
                    }
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                        KnowledgeScreen(repo,collections,onBack={error("No back action")})
                    }
                }
            }
            val listTag="knowledge-catalogue-list"
            val listAncestor=hasAnyAncestor(hasTestTag(listTag))
            val list=await(hasTestTag(listTag)).assertIsDisplayed()
            compose.runOnIdle {
                assertEquals(width,actualWidth);assertEquals(height,actualHeight)
                assertEquals(font,actualFont,0f);assertEquals(1f,actualDensity,0f)
            }
            stage("route","category","open")
            val fishTile=hasTestTag("knowledge-swiss-section-FISHES") and hasClickAction()
            list.performScrollToNode(fishTile)
            val fishControl=await(fishTile).assertHasClickAction()
            if(font>=2f) {
                // In the prior actual enlarged run the unique descendant was discovered,
                // but assertIsDisplayed failed. The catalogue groups categories in one
                // LazyColumn item. Record exact geometry, then use one direct descendant
                // scroll only if it has not already been fully revealed.
                fun routeGeometry(phase:String):Boolean {
                    val displayed=runCatching{fishControl.assertIsDisplayed();true}.getOrDefault(false)
                    val visible=runCatching{fishControl.getBoundsInRoot()}.getOrNull()
                    val full=runCatching{fishControl.getUnclippedBoundsInRoot()}.getOrNull()
                    val viewport=runCatching{list.getBoundsInRoot()}.getOrNull()
                    val touch=runCatching{fishControl.fetchSemanticsNode().touchBoundsInRoot}.getOrNull()
                    fun px(value:Float?)=if(value!=null&&value.isFinite())value.toInt() else -1
                    val complete=displayed&&visible!=null&&full!=null&&viewport!=null&&
                        (full.right-full.left).value>0f&&(full.bottom-full.top).value>0f&&
                        abs(visible.left.value-full.left.value)<=1f&&abs(visible.right.value-full.right.value)<=1f&&
                        abs(visible.top.value-full.top.value)<=1f&&abs(visible.bottom.value-full.bottom.value)<=1f&&
                        full.left.value>=viewport.left.value-1f&&full.right.value<=viewport.right.value+1f&&
                        full.top.value>=viewport.top.value-1f&&full.bottom.value<=viewport.bottom.value+1f
                    println("R59_SCROLL_ROUTE_GEOMETRY device=$device phase=$phase displayed=${if(displayed)1 else 0} complete=${if(complete)1 else 0} "+
                        "fullL=${px(full?.left?.value)} fullT=${px(full?.top?.value)} fullR=${px(full?.right?.value)} fullB=${px(full?.bottom?.value)} "+
                        "visibleL=${px(visible?.left?.value)} visibleT=${px(visible?.top?.value)} visibleR=${px(visible?.right?.value)} visibleB=${px(visible?.bottom?.value)} "+
                        "viewportL=${px(viewport?.left?.value)} viewportT=${px(viewport?.top?.value)} viewportR=${px(viewport?.right?.value)} viewportB=${px(viewport?.bottom?.value)} "+
                        "touchW=${px(touch?.width)} touchH=${px(touch?.height)}")
                    return complete
                }
                val alreadyComplete=routeGeometry("before")
                println("R59_SCROLL_ROUTE_DIRECT_SCROLL device=$device attempted=${if(alreadyComplete)0 else 1}")
                var complete=false
                try {
                    if(!alreadyComplete)fishControl.performScrollTo()
                } finally {
                    complete=routeGeometry("after")
                }
                fishControl.assertIsDisplayed().assertHasClickAction().assertIsEnabled()
                assertTrue("Enlarged fish category target must be fully revealed inside its actual list viewport",complete)
                val touch=fishControl.fetchSemanticsNode().touchBoundsInRoot
                assertTrue("Enlarged fish category actionable touch target must be at least 48dp",touch.width>=48f&&touch.height>=48f)
                println("R59_SCROLL_ROUTE_REVEALED device=$device complete=1 touchAtLeast48=1 priorCauseNotProved=1")
            }
            fishControl.assertIsDisplayed().assertIsEnabled().performTouchInput{click(center)}
            list.performScrollToIndex(0)
            val live=SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion) and listAncestor
            val categoryCount=hasText("71 материал") and live
            await(categoryCount).assertIsDisplayed()
            val heading=hasText("Рыбы") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
            await(heading and listAncestor).assertIsDisplayed()
            await(heading and listAncestor.not()).assertIsDisplayed()
            assertEquals(2,compose.onAllNodes(heading).fetchSemanticsNodes().size)
            noWrites()
            println("R59_SCROLL_CATEGORY_OK device=$device count=71")

            val horizontal=SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)
            val button=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button)
            fun rowRange(row:SemanticsNodeInteraction):Pair<Float,Float> {
                val range=row.fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange]
                val value=range.value();val max=range.maxValue()
                assertTrue(value.isFinite()&&max.isFinite()&&max>=0f&&value>=-1f&&value<=max+1f)
                return value to max
            }
            fun inspectEndpoint(rowId:String,endpoint:String,rowMatcher:SemanticsMatcher,label:String,disabled:Boolean) {
                stage(rowId,endpoint,"locate")
                val target=hasText(label) and (if(disabled)button else hasClickAction()) and hasAnyAncestor(rowMatcher)
                val node=await(target)
                if(!disabled)node.assertHasClickAction()
                // Explicitly reveal only via scroll semantics: no filter/compare/identifier click.
                stage(rowId,endpoint,"scroll")
                node.performScrollTo().assertIsDisplayed()
                if(disabled) node.assertIsNotEnabled().assert(button) else node.assertIsEnabled()
                stage(rowId,endpoint,"touch")
                val touch=node.fetchSemanticsNode().touchBoundsInRoot
                println("R59_SCROLL_TOUCH device=$device row=$rowId endpoint=$endpoint width=${touch.width.toInt()} height=${touch.height.toInt()} disabled=${if(disabled)1 else 0}")
                if(!disabled) assertTrue("Actionable target must be at least 48dp",touch.width>=48f&&touch.height>=48f)
                stage(rowId,endpoint,"glyph")
                val textMatcher=hasText(label) and hasAnyAncestor(rowMatcher) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
                compose.waitUntil(20_000){compose.onAllNodes(textMatcher,useUnmergedTree=true).fetchSemanticsNodes().size==1}
                val text=compose.onNode(textMatcher,useUnmergedTree=true).assertIsDisplayed()
                val visible=text.getBoundsInRoot();val full=text.getUnclippedBoundsInRoot()
                val fullWidth=(full.right-full.left).value
                val fullHeight=(full.bottom-full.top).value
                println("R59_SCROLL_GLYPH_BOUNDS device=$device row=$rowId endpoint=$endpoint fullW=${fullWidth.toInt()} visibleW=${(visible.right-visible.left).value.toInt()} fullH=${fullHeight.toInt()} visibleH=${(visible.bottom-visible.top).value.toInt()}")
                assertTrue(fullWidth>0f&&fullHeight>0f)
                assertEquals(full.left.value,visible.left.value,1f);assertEquals(full.right.value,visible.right.value,1f)
                assertEquals(full.top.value,visible.top.value,1f);assertEquals(full.bottom.value,visible.bottom.value,1f)
                val layouts=mutableListOf<TextLayoutResult>()
                text.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
                val actual=layouts.single()
                assertEquals(label,actual.layoutInput.text.text)
                assertEquals(font,actual.layoutInput.density.fontScale,0f)
                assertTrue(actual.lineCount>0)
                val visibleEnd=actual.getLineEnd(actual.lineCount-1,visibleEnd=true)
                println("R59_SCROLL_GLYPH_END device=$device row=$rowId endpoint=$endpoint lines=${actual.lineCount} visibleEnd=$visibleEnd expectedEnd=${label.length}")
                assertFalse(actual.didOverflowHeight||(0 until actual.lineCount).any(actual::isLineEllipsized))
                assertEquals(label.length,visibleEnd)
                for(line in 0 until actual.lineCount) {
                    assertTrue(actual.getLineLeft(line)>=-1f&&actual.getLineRight(line)<=fullWidth+1f)
                }
                println("R59_SCROLL_ENDPOINT_OK device=$device row=$rowId endpoint=$endpoint disabled=${if(disabled)1 else 0}")
            }
            val diagnosticFailures=mutableListOf<Throwable>()
            fun probe(row:String,endpoint:String,block:()->Unit) {
                try { block() }
                catch(failure:Throwable) {
                    if(failure !is AssertionError && failure !is IllegalArgumentException &&
                        failure !is IllegalStateException && failure !is ComposeTimeoutException)throw failure
                    diagnosticFailures.add(failure)
                    println("R59_SCROLL_ENDPOINT_FAIL device=$device row=$row endpoint=$endpoint")
                }
            }
            fun moveRow(row:SemanticsNodeInteraction,toEnd:Boolean) {
                val (value,max)=rowRange(row)
                val target=if(toEnd)max else 0f
                if(abs(target-value)>1f) {
                    row.performSemanticsAction(SemanticsActions.ScrollBy){assertTrue(it(target-value,0f))}
                    compose.waitUntil(20_000){abs(rowRange(row).first-target)<=2f}
                }
            }
            fun inspectRow(id:String,first:String,last:String,lastDisabled:Boolean=false) {
                stage(id,"first","row")
                list.performScrollToIndex(0)
                val rowMatcher=horizontal and hasAnyDescendant(hasText(first))
                var row:SemanticsNodeInteraction?=null
                val initialFailures=diagnosticFailures.size
                probe(id,"row") {
                    compose.waitUntil(20_000){compose.onAllNodes(rowMatcher,useUnmergedTree=true).fetchSemanticsNodes().size==1}
                    row=compose.onNode(rowMatcher,useUnmergedTree=true)
                    val initial=rowRange(requireNotNull(row))
                    println("R59_SCROLL_RANGE device=$device row=$id progress=${initial.first.toInt()} maximum=${initial.second.toInt()}")
                    assertTrue(initial.first<=1f)
                }
                val current=row?:return
                probe(id,"first") { inspectEndpoint(id,"first",rowMatcher,first,false) }
                probe(id,"last") {
                    stage(id,"last","range")
                    moveRow(current,true)
                    inspectEndpoint(id,"last",rowMatcher,last,lastDisabled)
                    val end=rowRange(current)
                    println("R59_SCROLL_RANGE device=$device row=$id progress=${end.first.toInt()} maximum=${end.second.toInt()}")
                    assertTrue("The horizontal row must reach its tail",abs(end.first-end.second)<=2f)
                }
                probe(id,"restored") {
                    stage(id,"restored","range")
                    moveRow(current,false)
                    inspectEndpoint(id,"restored",rowMatcher,first,false)
                    val restored=rowRange(current)
                    assertTrue("The horizontal row must return to its start",restored.first<=2f)
                }
                noWrites()
                if(diagnosticFailures.size==initialFailures)println("R59_SCROLL_ROW_OK device=$device row=$id first=1 last=1 restored=1")
            }
            // Existing actual semantics, no new test tags/production wrappers.
            inspectRow("top","Избранное","Фильтры")
            val domain=domainQuickFiltersFor(fish.category)
            assertTrue(domain.size>1&&domain.first().label=="Все")
            inspectRow("domain",domain.first().label,domain.last().label)
            inspectRow("tools","Определитель","Сравнить · 0/4",lastDisabled=true)
            list.performScrollToIndex(0)
            await(categoryCount).assertIsDisplayed()
            await(hasText("Все") and hasClickAction() and listAncestor).assertIsSelected()
            stage("route","search","input")
            val search=await(hasTestTag("knowledge-search-field")).assertIsDisplayed()
            search.performTextReplacement("Rutilus rutilus")
            list.performScrollToIndex(0)
            await(hasText("Результаты поиска по всей энциклопедии") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and listAncestor).assertIsDisplayed()
            search.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("Rutilus rutilus")))
            val current=await(hasText("1 материал") and live).assertIsDisplayed()
            current.assertExists()
            compose.onNode(categoryCount).assertDoesNotExist()
            compose.onNode(hasText("Поиск материалов…") and listAncestor).assertDoesNotExist()
            compose.onNode((hasText("Не удалось выполнить поиск по каталогу.") or hasText("Сократи запрос или фильтр до 512 символов.")) and listAncestor).assertDoesNotExist()
            stage("route","search","fish")
            val fishResult=hasText("Плотва") and hasClickAction()
            list.performScrollToNode(fishResult)
            await(fishResult and listAncestor).assertIsDisplayed()
            val key=DikoraAssetBitmapCache.key(fishPath,KNOWLEDGE_THUMBNAIL_EDGE)
            compose.waitUntil(20_000){DikoraAssetBitmapCache.get(key)?.let{!it.isRecycled&&it.width>0&&it.height>0}==true}
            noWrites()
            println("R59_SCROLL_SEARCH_CONTROLS_OK device=$device category=71 search=1 fishCache=1 privateWrites=0")
            if(diagnosticFailures.isNotEmpty()) {
                val combined=AssertionError("R59_SCROLL_DIAGNOSTIC_ENDPOINT_FAILURES count=${diagnosticFailures.size}")
                diagnosticFailures.forEach{combined.addSuppressed(it)}
                throw combined
            }
            println("R59_SCROLL_DIAGNOSTIC_PASS device=$device rows=3 endpoints=9 category=71 search=1 fishCache=1 privateWrites=0")
        } catch(failure:Throwable) {
            primary=failure;throw failure
        } finally {
            try {
                noWrites()
                println("R59_SCROLL_PRIVACY_CLEAN device=$device writes=0")
            } catch(cleanup:Throwable) {
                val first=primary
                if(first==null)throw cleanup
                if(first!==cleanup)first.addSuppressed(cleanup)
            }
        }
    }

    private fun await(matcher:SemanticsMatcher):SemanticsNodeInteraction {
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1}
        return compose.onNode(matcher)
    }
}
