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
class GearV2PresentationUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val forbidden = AtomicInteger()
    private var sidecar: SharedPreferences? = null
    private var originalPhoto: File? = null
    private var originalHash: ByteArray? = null
    private val itemName = "Контрольный фонарь"
    private val photoName = "synthetic-gear-photo.png"
    private val appearance = mutableStateOf(AppearanceSettings(basePalette = AppearanceBasePalette.TAIGA_V2,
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

    @Test fun v2ChromeAndHeaderArtworkPreserveImportedPhotoAndIndependentActions() {
        host()
        val add = await(hasTestTag("dv_gear_add") and hasClickAction() and isEnabled()).assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        await(hasText("Позиций: 1 · Единиц: 2")).assertIsDisplayed()
        val header = await(hasText("Мой инвентарь")).assertIsDisplayed()
        val motif = hasTestTag("gear-v2-section-motif-gear-inventory-badge")
        val illustration = hasTestTag("gear-v2-section-photo-gear-inventory-badge")
        val chrome = hasTestTag("gear-v2-inventory-chrome")
        compose.onNode(motif, useUnmergedTree = true).assertDoesNotExist()
        compose.onNode(illustration, useUnmergedTree = true).assertDoesNotExist()
        compose.onNode(chrome, useUnmergedTree = true).assertDoesNotExist()
        val off = nativeCrop(hasText("Мой инвентарь"), maxWidth=100, maxHeight=24)
        assertTrue(off.toSet().size >= 2)
        val photo = hasContentDescription("Фото снаряжения")
        await(photo, unmerged = true).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        val before = nativeCrop(photo)
        assertTrue("Real synthetic imported photograph must show all four color regions", before.toSet().size >= 4)
        val itemCard = hasText(itemName) and hasClickAction()
        await(itemCard).performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        compose.onNodeWithContentDescription("В избранное").performScrollTo().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertCompleteTitle()
        // Existing controls already work, without writing the synthetic store.
        await(itemCard).performScrollTo().performTouchInput { click(center) }
        compose.onNode(hasText("Закрыть") and hasAnyAncestor(isDialog())).assertIsDisplayed().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(0, forbidden.get()); appearance.value = appearance.value.copy(glassMode = AppearanceGlassMode.FROST) }
        println("GEAR_V2_BASELINE_CONTROLS_OK case=normal")
        header.performScrollTo()
        try {
            compose.waitUntil(15_000) {
                compose.onAllNodes(motif, useUnmergedTree = true).fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodes(illustration, useUnmergedTree = true).fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodes(chrome, useUnmergedTree = true).fetchSemanticsNodes().size == 1
            }
        } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
            assertEquals("GEAR_V2_CHROME_REQUIRED", 1, compose.onAllNodes(chrome, useUnmergedTree = true).fetchSemanticsNodes().size)
            assertEquals("GEAR_V2_MOTIF_REQUIRED", 1, compose.onAllNodes(motif, useUnmergedTree = true).fetchSemanticsNodes().size)
            assertEquals("GEAR_V2_ART_REQUIRED", 1, compose.onAllNodes(illustration, useUnmergedTree = true).fetchSemanticsNodes().size)
            throw failure
        }
        compose.onNode(motif, useUnmergedTree = true).assertIsDisplayed().assertHasNoClickAction()
        compose.onNode(illustration, useUnmergedTree = true).assertIsDisplayed().assertHasNoClickAction()
            .assertWidthIsEqualTo(76.dp).assertHeightIsEqualTo(36.dp)
        val actualArtwork = nativeCrop(illustration)
        assertTrue("Native ready illustration must vary actual pixels", actualArtwork.toSet().size >= 10)
        compose.onNode(chrome, useUnmergedTree = true).assertHasNoClickAction()
        val on = nativeCrop(hasText("Мой инвентарь"), maxWidth=100, maxHeight=24)
        assertTrue("Shared V2 panel must repaint actual background", !off.contentEquals(on))
        await(photo, unmerged = true).performScrollTo().assertIsDisplayed()
        assertTrue("Imported photo pixels unchanged by decorative chrome", before.contentEquals(nativeCrop(photo)))
        assertCompleteTitle()
        // The real photo, favorite and card route remain separate actions as above.
        compose.onNodeWithContentDescription("В избранное").performScrollTo().assertHasClickAction()
        await(itemCard).performScrollTo().assertHasClickAction()
        compose.runOnIdle { appearance.value = appearance.value.copy(glassIntensity = 0) }
        header.performScrollTo()
        compose.onNode(motif, useUnmergedTree = true).assertDoesNotExist()
        compose.onNode(illustration, useUnmergedTree = true).assertDoesNotExist()
        compose.onNode(chrome, useUnmergedTree = true).assertDoesNotExist()
        assertTrue("Zero intensity matches original OFF pixels", off.contentEquals(nativeCrop(hasText("Мой инвентарь"), maxWidth=100, maxHeight=24)))
        compose.runOnIdle { appearance.value = appearance.value.copy(basePalette = AppearanceBasePalette.TAIGA, glassIntensity = 65) }
        compose.onNode(motif, useUnmergedTree = true).assertDoesNotExist()
        compose.onNode(illustration, useUnmergedTree = true).assertDoesNotExist()
        add.assertIsDisplayed().assertIsEnabled().assertHasClickAction()
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun enlargedTextKeepsRealPhotoAndActionsWithoutDecorativeOverlay() {
        appearance.value = appearance.value.copy(glassMode = AppearanceGlassMode.FROST)
        host()
        val add = await(hasTestTag("dv_gear_add") and hasClickAction() and isEnabled()).assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        // The real Add CTA is pinned outside the scroll container. Scrolling
        // it cannot succeed; prove its fixed visible geometry and actual action.
        add.performTouchInput { click(center) }
        compose.onNode(hasText("Новое снаряжение") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNodeWithTag("dv_gear_name").assertExists()
        compose.onNode(hasText("Отмена") and hasAnyAncestor(isDialog())).assertIsDisplayed().performTouchInput { click(center) }
        compose.onNode(hasText("Новое снаряжение") and hasAnyAncestor(isDialog())).assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, forbidden.get()) }
        await(hasText("Мой инвентарь")).performScrollTo().assertIsDisplayed()
        compose.onNode(hasTestTag("gear-v2-section-motif-gear-inventory-badge"), useUnmergedTree = true).assertDoesNotExist()
        compose.onNode(hasTestTag("gear-v2-section-photo-gear-inventory-badge"), useUnmergedTree = true).assertDoesNotExist()
        compose.onNode(hasTestTag("gear-v2-inventory-chrome"), useUnmergedTree = true).assertDoesNotExist()
        val photo = hasContentDescription("Фото снаряжения")
        await(photo, unmerged = true).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            .assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(64.dp)
        assertTrue(nativeCrop(photo).toSet().size >= 4)
        assertCompleteTitle()
        compose.onNodeWithContentDescription("В избранное").performScrollTo().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        println("GEAR_V2_BASELINE_CONTROLS_OK case=large")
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

    private fun host() {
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
            photoName, null, null, null, GearCondition.GOOD, null, 2, "", "", 1L, 1L)
        val initial = GearSnapshot(listOf(item), emptyList())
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
            DikoraAppearanceTheme(true, appearance.value) {
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(LocalExportActionsLocal provides LocalExportActions(isBusy=false) { unexpected() }) {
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
