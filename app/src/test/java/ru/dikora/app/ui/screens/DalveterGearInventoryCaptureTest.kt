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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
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
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.journal.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.ui.components.LocalExportActions
import ru.dikora.app.ui.components.LocalExportActionsLocal
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Actual top-level inventory screen, not an item-row mockup or a real user's inventory.
 * Isolated immutable synthetic repositories; only local fixture reads; no navigation or action is pressed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f,
    application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterGearInventoryCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val forbidden = AtomicInteger()
    private var sidecar: SharedPreferences? = null

    @After fun noSyntheticWritesOrRoutes() {
        assertEquals(0, forbidden.get())
        sidecar?.let { assertTrue("Synthetic sidecar is unchanged", it.all.isEmpty()) }
    }

    @Test fun gearInventoryLight() = render(false, "redesign-gear-inventory-light")
    @Test fun gearInventoryDark() = render(true, "redesign-gear-inventory-dark")

    private fun render(dark: Boolean, name: String) {
        fun item(id: String, title: String, quantity: Int, condition: GearCondition) = GearItem(
            id, title, GearCategory.CAMPING, GearDirection.UNIVERSAL,
            null, null, null, null, condition, null, quantity, "", "", 1L, 1L)
        val first = item("preview-lamp", "Тестовый фонарь", 2, GearCondition.GOOD)
        val second = item("preview-thermos", "Тестовый термос", 1, GearCondition.REPAIR)
        val kit = GearKit("preview-kit", "Тестовый комплект", listOf(first.id, second.id), false)
        val initial = GearSnapshot(listOf(first, second), listOf(kit))
        val storage = object : GearStorage {
            override fun load() = GearLoadResult.Success(initial)
            override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult = unexpected()
        }
        val photoStorage = object : GearPhotoStorage {
            override suspend fun copyFrom(uri: Uri): String = unexpected()
            override fun delete(fileName: String): Boolean = unexpected()
            override fun file(fileName: String): File = unexpected()
            override fun totalBytes(): Long = 0L
        }
        val repository = GearRepository(storage, photoStorage)
        val planner = PlannerRepository(object : PlannerStorage {
            override fun load() = PlannerLoadResult.Success(emptyList())
            override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult = unexpected()
        })
        val journal = JournalGearRepository(object : JournalGearStorage {
            override fun load() = JournalGearListResult.Success(emptyMap())
            override fun update(transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>): JournalGearUpdateResult = unexpected()
        })
        // The real two sidecar adapters need a preferences object. Use only a fresh,
        // dedicated Robolectric namespace; never access the user's standard stores.
        val context = compose.activity.applicationContext
        val prefs = context.getSharedPreferences("synthetic_gear_inventory_capture", Context.MODE_PRIVATE)
        assertTrue("Only absent synthetic sidecar values may be rendered", prefs.all.isEmpty())
        sidecar = prefs
        val favorites = GearFavoriteStore(prefs)
        val maintenance = GearMaintenanceStore(prefs)
        val appearance = AppearanceSettings(basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL,
            iconStyle = AppearanceIconStyle.ROUNDED, cardShape = AppearanceCardShape.ROUNDED,
            density = AppearanceDensity.COMPACT, motion = AppearanceMotion.OFF,
            glassMode = AppearanceGlassMode.FROST, glassIntensity = 75)
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        var width = 0
        var height = 0
        var density = 0f
        var font = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val localDensity = LocalDensity.current
            SideEffect {
                width = configuration.screenWidthDp
                height = configuration.screenHeightDp
                density = localDensity.density
                font = localDensity.fontScale
            }
            DikoraAppearanceTheme(darkTheme = dark, appearance = appearance) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                        CompositionLocalProvider(LocalExportActionsLocal provides LocalExportActions(isBusy = false) { unexpected() }) {
                            GearScreen(repository, favorites, maintenance, planner, journal,
                                onBack = { unexpected() }, onOpenRelatedOuting = { unexpected() },
                                onOpenRelatedPlans = { unexpected() })
                        }
                    }
                }
            }
        }
        val add = await(hasTestTag("dv_gear_add") and hasClickAction() and isEnabled())
        compose.runOnIdle {
            assertEquals(390, width)
            assertEquals(844, height)
            assertEquals(1f, density, 0f)
            assertEquals(1f, font, 0f)
        }
        await(hasText("Снаряжение")).assertIsDisplayed()
        await(hasText("Мой инвентарь")).assertIsDisplayed()
        await(hasText("Локальный каталог")).assertIsDisplayed()
        await(hasText("Позиций: 2 · Единиц: 3")).assertIsDisplayed()
        await(hasText("Требуют ремонта: 1 · Изношены: 0")).assertIsDisplayed()
        await(hasText("По сохранённым данным, не проверка исправности.")).assertIsDisplayed()
        compose.onNodeWithTag("gear-inventory-badge", useUnmergedTree = true).assertIsDisplayed()
            .assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp).assert(hasClickAction().not())
        val metricBounds = listOf("gear-inventory-metric-total", "gear-inventory-metric-attention").map { tag ->
            val node = compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed()
            assertUnclipped(node, "Inventory metric")
            node.getUnclippedBoundsInRoot()
        }
        val (total, attention) = metricBounds
        assertEquals((total.right - total.left).value, (attention.right - attention.left).value, 1f)
        assertEquals(total.top.value, attention.top.value, 1f)
        assertEquals(total.bottom.value, attention.bottom.value, 1f)
        assertTrue(total.right <= attention.left)
        val inventory = compose.onNodeWithTag("dv_gear_inventory").assertIsSelected().assertIsEnabled().assertIsDisplayed()
        val kits = compose.onNodeWithTag("dv_gear_kits").assertIsNotSelected().assertIsEnabled().assertIsDisplayed()
        listOf(inventory, kits).forEach { control ->
            control.assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            assertUnclipped(control, "Catalogue tab")
        }
        inventory.assertTextContains("Инвентарь · 2")
        kits.assertTextContains("Комплекты · 1")
        val a = inventory.getUnclippedBoundsInRoot()
        val b = kits.getUnclippedBoundsInRoot()
        assertEquals((a.right - a.left).value, (b.right - b.left).value, 1f)
        assertEquals(a.top.value, b.top.value, 1f)
        assertTrue(a.right <= b.left)
        add.assertIsDisplayed().assertIsEnabled().assertHasClickAction().assertHeightIsAtLeast(56.dp)
            .assertWidthIsAtLeast(48.dp).assertTextContains("Добавить предмет")
        assertUnclipped(add, "Inventory add CTA")
        compose.runOnIdle { assertTrue(prefs.all.isEmpty()) }
        // Genuine first top-level viewport only. No scroll stitching or control activation.
        capture(name)
    }

    private fun unexpected(): Nothing {
        forbidden.incrementAndGet()
        error("Synthetic capture forbids writes, media access, export and navigation")
    }

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height == 844) { "Expected exact 390x844 host" }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    sampledColors.add(bitmap.getPixel(x, y))
                }
                check(sampledColors.size >= 6) { "Capture has insufficient pixel variation" }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        val CAPTURE_NAMES = setOf("redesign-gear-inventory-light", "redesign-gear-inventory-dark")
    }
}
