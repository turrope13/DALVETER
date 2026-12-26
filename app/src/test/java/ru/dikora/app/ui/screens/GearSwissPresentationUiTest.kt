package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.journal.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.ui.components.LocalExportActions
import ru.dikora.app.ui.components.LocalExportActionsLocal
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

/** Actual GearScreen and imported-photo path, with immutable synthetic stores.
 * All photo bytes are generated locally by the test and never copied/deleted by app actions. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GearSwissPresentationUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val forbidden = AtomicInteger()
    private var sidecar: SharedPreferences? = null
    private var originalPhoto: File? = null
    private var originalHash: ByteArray? = null
    private val itemName = "Контрольный фонарь"
    private val photoName = "synthetic-gear-photo.png"
    private val appearance = mutableStateOf(AppearanceSettings(basePalette = AppearanceBasePalette.SWISS,
        cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT,
        glassMode = AppearanceGlassMode.OFF, glassIntensity = 65, motion = AppearanceMotion.OFF))

    @After fun noWritesOrPhotoMutation() {
        assertEquals(0, forbidden.get())
        sidecar?.let { assertTrue(it.all.isEmpty()) }
        originalPhoto?.let { file ->
            assertArrayEquals(originalHash, digest(file))
            assertTrue(file.delete())
        }
    }

    @Test fun swissKnownWeightAndRealActions() = verify("known",750L,false,true)
    @Test fun swissUnknownWeightAndRealActions() = verify("unknown",null,false,true)
    @Test fun swissEmptyInventoryAndAddCancel() = verify("empty",null,true,true)
    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun enlargedSwissKeepsRealPhotoAndActions() = verify("large",750L,false,false)

    private fun verify(scope:String,grams:Long?,empty:Boolean,positive:Boolean) {
        host(grams,empty)
        val add=await(hasTestTag("dv_gear_add") and hasClickAction() and isEnabled())
        if(!add.isDisplayed())add.performScrollTo()
        // Preserve the actual physical tap and dialog assertions. At normal font size,
        // the host's automatic idle loop timed out after opening this editor.
        val autoAdvanceBefore=compose.mainClock.autoAdvance
        if(positive) compose.mainClock.autoAdvance=false
        try {
            add.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                .performTouchInput { click(center) }
            if(positive) compose.mainClock.advanceTimeBy(480)
            compose.onNode(hasText("Новое снаряжение") and hasAnyAncestor(isDialog())).assertExists()
            compose.onNodeWithTag("dv_gear_name").assertExists()
            compose.onNode(hasText("Отмена") and hasAnyAncestor(isDialog())).assertIsDisplayed().performTouchInput { click(center) }
            if(positive) compose.mainClock.advanceTimeBy(480)
            compose.onNode(hasText("Новое снаряжение") and hasAnyAncestor(isDialog())).assertDoesNotExist()
        } finally {
            compose.mainClock.autoAdvance=autoAdvanceBefore
        }
        if(positive) compose.waitForIdle()
        println("GEAR_SWISS_ADD_CANCEL_OK scope=$scope")
        val count=if(empty)"Позиций: 0 · Единиц: 0" else "Позиций: 1 · Единиц: 2"
        await(hasText(count)).performScrollTo().assertIsDisplayed()
        if(empty) {
            await(hasText("Инвентарь пока пуст")).performScrollTo().assertIsDisplayed()
            compose.onAllNodesWithContentDescription("Фото снаряжения").assertCountEquals(0)
        } else {
            val photo=hasContentDescription("Фото снаряжения")
            await(photo,unmerged=true).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            assertTrue(nativeCrop(photo).toSet().size>=4)
            assertCompleteTitle()
            val itemCard=hasText(itemName) and hasClickAction()
            await(itemCard).performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            compose.onNodeWithContentDescription("В избранное").performScrollTo().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            await(itemCard).performScrollTo().performTouchInput { click(center) }
            val weight=hasText("Вес одной единицы") and hasAnyAncestor(isDialog())
            await(weight,unmerged=true).performScrollTo().assertIsDisplayed()
            if(grams!=null) await(hasText("$grams г") and hasAnyAncestor(isDialog()),unmerged=true).performScrollTo().assertIsDisplayed()
            else compose.onAllNodes(hasText("Не указан") and hasAnyAncestor(isDialog()),useUnmergedTree=true).assertCountEquals(2)
            compose.onNode(hasText("Закрыть") and hasAnyAncestor(isDialog())).assertIsDisplayed().performTouchInput { click(center) }
            compose.onAllNodes(isDialog()).assertCountEquals(0)
        }
        compose.runOnIdle { assertEquals(0,forbidden.get()) }
        assertArrayEquals(originalHash,digest(requireNotNull(originalPhoto)))
        println("GEAR_SWISS_CONTROLS_OK scope=$scope")
        val overview=compose.onAllNodesWithTag("gear-swiss-overview",useUnmergedTree=true).fetchSemanticsNodes().size==1
        val mass=compose.onAllNodesWithTag("gear-swiss-total-weight",useUnmergedTree=true).fetchSemanticsNodes().size==1
        val hero=compose.onAllNodesWithTag("gear-swiss-hero",useUnmergedTree=true).fetchSemanticsNodes().size==1
        if(positive) assertTrue("GEAR_SWISS_REQUIRED scope=$scope overview=$overview mass=$mass hero=$hero",overview&&mass&&hero)
        else { assertFalse(hero);println("GEAR_SWISS_CONTROL_PASS scope=$scope") }
    }

    private fun assertCompleteTitle() {
        val title = compose.onNode(hasText(itemName) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        title.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val text = layouts.single()
        assertEquals(itemName.length, text.getLineEnd(text.lineCount-1, visibleEnd = true))
        assertFalse(text.didOverflowHeight || text.multiParagraph.didExceedMaxLines)
        assertFalse((0 until text.lineCount).any(text::isLineEllipsized))
    }

    private fun host(grams:Long?,empty:Boolean) {
        val context = compose.activity.applicationContext
        val file = File.createTempFile("gear-v2-synthetic-", ".png", context.cacheDir)
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        try {
            for (y in 0 until 64) for (x in 0 until 64) bitmap.setPixel(x,y,
                if (y<32) if (x<32) 0xFFCA4020.toInt() else 0xFF267FA8.toInt()
                else if (x<32) 0xFF1F9852.toInt() else 0xFFDCBC52.toInt())
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
        } finally { bitmap.recycle() }
        originalPhoto=file; originalHash=digest(file)
        val item = GearItem("gear-v2-synthetic", itemName, GearCategory.CAMPING, GearDirection.UNIVERSAL,
            photoName, null, null, null, GearCondition.GOOD, null, 2, "", "", 1L, 1L, care=GearCare(unitGrams=grams))
        val initial = GearSnapshot(if(empty)emptyList() else listOf(item), emptyList())
        val repo = GearRepository(object : GearStorage {
            override fun load() = GearLoadResult.Success(initial)
            override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult = unexpected()
        }, object : GearPhotoStorage {
            override suspend fun copyFrom(uri: Uri): String = unexpected()
            override fun delete(fileName: String): Boolean = unexpected()
            override fun file(fileName: String): File { assertEquals(photoName,fileName); return file }
            override fun totalBytes(): Long = file.length()
        })
        val planner = PlannerRepository(object : PlannerStorage {
            override fun load() = PlannerLoadResult.Success(emptyList())
            override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult = unexpected()
        })
        val journal = JournalGearRepository(object : JournalGearStorage {
            override fun load() = JournalGearListResult.Success(emptyMap())
            override fun update(transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>): JournalGearUpdateResult = unexpected()
        })
        val prefs=context.getSharedPreferences("synthetic_gear_v2_presentation",Context.MODE_PRIVATE)
        assertTrue(prefs.all.isEmpty());sidecar=prefs
        val favorites=GearFavoriteStore(prefs); val maintenance=GearMaintenanceStore(prefs)
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        compose.setContent {
            DikoraAppearanceTheme(false, appearance.value) {
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS,
                            LocalExportActionsLocal provides LocalExportActions(isBusy=false) { unexpected() }) {
                            GearScreen(repo,favorites,maintenance,planner,journal,onBack={ unexpected() },
                                onOpenRelatedOuting={unexpected()},onOpenRelatedPlans={unexpected()})
                        }
                    }
                }
            }
        }
    }

    private fun await(matcher: SemanticsMatcher, unmerged: Boolean=false): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher,useUnmergedTree=unmerged).fetchSemanticsNodes().size==1 }
        return compose.onNode(matcher,useUnmergedTree=unmerged)
    }

    private fun nativeCrop(matcher: SemanticsMatcher, maxWidth:Int=Int.MAX_VALUE, maxHeight:Int=Int.MAX_VALUE): IntArray {
        compose.waitForIdle()
        val bounds=compose.onNode(matcher,useUnmergedTree=true).fetchSemanticsNode().boundsInWindow
        return compose.runOnIdle {
            val view=compose.activity.window.decorView
            val offset=IntArray(2);view.getLocationInWindow(offset)
            val left=(bounds.left-offset[0]).roundToInt();val top=(bounds.top-offset[1]).roundToInt()
            val w=minOf(bounds.width.roundToInt(),maxWidth); val h=minOf(bounds.height.roundToInt(),maxHeight)
            check(view.isAttachedToWindow && view.isLaidOut && view.resources.displayMetrics.densityDpi==160)
            check(w>0 && h>0 && left>=0 && top>=0 && left+w<=view.width && top+h<=view.height)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try { view.draw(Canvas(frame)); IntArray(w*h).also { pixels ->
                frame.getPixels(pixels,0,w,left,top,w,h)
                assertTrue(pixels.all { android.graphics.Color.alpha(it)==255 })
            } } finally { frame.recycle() }
        }
    }
    private fun digest(file:File)=MessageDigest.getInstance("SHA-256").digest(file.readBytes())
    private fun unexpected():Nothing { forbidden.incrementAndGet();error("Synthetic Gear mutation forbidden") }
}
