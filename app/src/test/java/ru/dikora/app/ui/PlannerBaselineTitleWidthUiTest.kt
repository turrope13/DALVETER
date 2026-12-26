package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.knowledge.KnowledgeCatalog
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.KnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeWriteResult
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.data.planner.*
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.ui.screens.PlannerScreen
import ru.dikora.app.ui.theme.*

/** Actual Planner legacy baseline: measured allocated heading width; no dialog or data mutation. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-w320dp-h760dp-mdpi",fontScale=2f,application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerBaselineTitleWidthUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val writes=AtomicInteger();private val backs=AtomicInteger();private val starts=AtomicInteger()
    private val create=hasText("Создать план") and hasClickAction()
    private val selector=hasTestTag("planner-section-trigger")
    @Test fun legacyPlanner200TitleUsesMeasuredAllocatedWidth() {
        val context=compose.activity.applicationContext
        val storage=object:PlannerStorage{
            override fun load()=PlannerLoadResult.Success(emptyList())
            override fun update(transform:(List<PlannerPlan>)->List<PlannerPlan>):PlannerUpdateResult {
                writes.incrementAndGet();return PlannerUpdateResult.Rejected("Unexpected fixture write")
            }
        }
        val repository=PlannerRepository(storage)
        val places=LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context))
        val gear=GearRepository(SharedPreferencesGearStorage(context), InternalGearPhotoStorage(context))
        val preparation=PlannerGearPreparationStore(context);val links=PlannerTripLinksStore(context)
        val safety=SafetyRepository(SharedPreferencesSafetyStorage(context));val favorites=PlannerFavoriteStore(context)
        val knowledge=KnowledgeRepository(object:KnowledgeCatalogStorage{
            override fun load()=KnowledgeCatalogLoadResult.Success(null)
            override fun replace(catalog:KnowledgeCatalog):KnowledgeWriteResult=KnowledgeWriteResult.Updated
        },SharedPreferencesKnowledgePersonalStorage(context),KnowledgeCatalogProvider{
            Result.failure(IllegalStateException("Synthetic catalogue unavailable"))})
        val settings=AppearanceSettings(basePalette=AppearanceBasePalette.MARBLE_V2,motion=AppearanceMotion.OFF)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,2f)) {
                DikoraAppearanceTheme(darkTheme=false,appearance=settings) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.LEGACY) {
                        Box(Modifier.size(320.dp,760.dp)) {
                            PlannerScreen(repository,places,gear,preparation,links,safety,knowledge,favorites,emptyList(),
                                onBack={backs.incrementAndGet()},onStartOuting={starts.incrementAndGet()})
                        }
                    }
                }
            }
        }
        compose.waitUntil(20_000){compose.onAllNodes(create and isEnabled()).fetchSemanticsNodes().size==1}
        compose.onAllNodes(create).assertCountEquals(1)
        compose.onNode(create).assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        compose.onNode(selector).assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val back=compose.onNode(hasContentDescription("Назад") and hasClickAction()).assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        back.performTouchInput { click(center) }
        compose.runOnIdle{assertEquals(1,backs.get());assertEquals(0,starts.get());assertEquals(0,writes.get())}
        assertTrue((storage.load() as PlannerLoadResult.Success).plans.isEmpty())
        val node=compose.onNode(hasText("План") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>();node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val t=layouts.single();val b=node.fetchSemanticsNode().boundsInWindow
        assertEquals(2f,t.layoutInput.density.fontScale,0f)
        assertEquals("План",t.layoutInput.text.text)
        assertEquals(4,t.getLineEnd(t.lineCount-1,visibleEnd=true))
        assertFalse(t.didOverflowHeight || t.multiParagraph.didExceedMaxLines || (0 until t.lineCount).any(t::isLineEllipsized))
        val full=node.getUnclippedBoundsInRoot();val visible=node.getBoundsInRoot()
        assertEquals((full.right-full.left).value,(visible.right-visible.left).value,1f)
        assertEquals((full.bottom-full.top).value,(visible.bottom-visible.top).value,1f)
        assertEquals(t.size.width.toFloat(),b.width,1f)
        for(i in 0 until t.lineCount) assertTrue(t.getLineLeft(i)>=-1f && t.getLineRight(i)<=b.width+1f && t.getLineTop(i)>=-1f && t.getLineBottom(i)<=b.height+1f)
        for(i in 0 until t.layoutInput.text.length) { val g=t.getBoundingBox(i);assertTrue(g.left>=-1f && g.right<=b.width+1f && g.top>=-1f && g.bottom<=b.height+1f) }
        println("PLANNER_BASELINE_TITLE_CONTROLS_OK font=2 touch=48 writes=0")
        assertTrue("PLANNER_BASELINE_TITLE_WIDTH_REQUIRED size=${t.size.width} paragraph=${t.multiParagraph.width.roundToInt()} overflow=${t.didOverflowWidth}",abs(t.size.width-t.multiParagraph.width)<=1f && !t.didOverflowWidth)
        println("PLANNER_BASELINE_TITLE_WIDTH_PASS size=${t.size.width} paragraph=${t.multiParagraph.width.roundToInt()}")
    }
}
