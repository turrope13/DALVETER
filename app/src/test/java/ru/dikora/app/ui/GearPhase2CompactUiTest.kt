package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.export.LocalExportRequest
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.journal.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.ui.components.LocalExportActions
import ru.dikora.app.ui.components.LocalExportActionsLocal
import ru.dikora.app.ui.screens.GearScreen
import ru.dikora.app.ui.theme.DikoraTheme
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceSettings
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min
import kotlin.math.max

/**
 * Actual GearScreen with synthetic stores (the read-only primary-CTA fixture and
 * the existing LocalExportActions test seam). Robolectric semantic/layout and
 * center-tap regressions, not physical-device or TalkBack certification.
 */
@RunWith(RobolectricTestRunner::class)
// Robolectric 4.16.1 overlays the method's 1f default onto a class default as "inherit".
// Keep the class at 1f and request 2f explicitly on each accessibility case.
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h800dp-port-mdpi",
    application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GearPhase2CompactUiTest {
    @get:Rule val compose = createComposeRule()
    private val forbiddenWrites = AtomicInteger()
    private val exports = mutableListOf<LocalExportRequest>()
    private val planTargets = mutableListOf<String>()
    private val dialog = hasAnyAncestor(isDialog())
    private var sidecar: SharedPreferences? = null
    private var sidecarBefore: Map<String, *> = emptyMap<String, Any>()
    private var fixture: CatalogFixture? = null

    private val item = GearItem("phase2-fixture-item", "Полевой фонарь", GearCategory.CAMPING,
        GearDirection.UNIVERSAL, null, null, null, null, GearCondition.GOOD,
        null, 2, "", "", 1L, 1L)
    private val kit = GearKit("phase2-fixture-kit", "Контрольный комплект", listOf(item.id), false)
    private val populated = GearSnapshot(listOf(item), listOf(kit))

    private fun unexpectedWrite(): Nothing {
        forbiddenWrites.incrementAndGet()
        error("Unexpected synthetic mutation or photo access")
    }

    /** The only permitted mutation, in the copy test, never touches disk.
     * Reject every other proposed change before changing the in-memory snapshot. */
    private inner class CatalogFixture(val original: GearSnapshot, val allowCopy: Boolean) : GearStorage {
        @Volatile var snapshot = original
            private set
        val acceptedWrites = AtomicInteger()
        override fun load() = GearLoadResult.Success(snapshot)
        @Synchronized override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult {
            if (!allowCopy || acceptedWrites.get() != 0 || snapshot != original) unexpectedWrite()
            val candidate = transform(snapshot)
            val added = candidate.kits.filter { next -> original.kits.none { it.id == next.id } }.singleOrNull()
            if (candidate.items != original.items || candidate.kits.size != original.kits.size + 1 ||
                candidate.kits.filterNot { it == added } != original.kits || added == null ||
                added.id.isBlank() || added.name != "${kit.name} — копия" || added.isBuiltIn ||
                added.itemIds != kit.itemIds) unexpectedWrite()
            snapshot = candidate
            acceptedWrites.incrementAndGet()
            return GearUpdateResult.Updated(candidate)
        }
    }

    @After fun noUnintendedChanges() {
        assertEquals("Unexpected catalog, planner, journal or media mutation", 0, forbiddenWrites.get())
        sidecar?.let { assertEquals("Favorite/maintenance sidecar changed", sidecarBefore, it.all.toMap()) }
        fixture?.let { state ->
            if (!state.allowCopy) {
                assertEquals(0, state.acceptedWrites.get())
                assertEquals(state.original, state.snapshot)
            } else {
                assertEquals(1, state.acceptedWrites.get())
                assertEquals(state.original.items, state.snapshot.items)
                assertEquals(kit, state.snapshot.kits.single { it.id == kit.id })
            }
        }
    }

    @Test
    @Config(fontScale = 2f)
    fun inventoryAddAt320And200PercentFitsAndOpensEditor() {
        host()
        assertPrimary("dv_gear_add", "Добавить предмет", 2f, 80).performTouchInput { click(center) }
        compose.onNode(hasText("Новое снаряжение") and dialog).assertExists()
        compose.onNodeWithTag("dv_gear_name").assertExists()
        cancelDialog("Новое снаряжение")
    }

    @Test
    @Config(fontScale = 2f)
    fun createKitAt320And200PercentRtlFitsAndOpensEditor() {
        host(direction = LayoutDirection.Rtl)
        openKits()
        assertPrimary("dv_kit_add", "Создать комплект", 2f, 80, LayoutDirection.Rtl, scroll = true)
            .performTouchInput { click(center) }
        compose.onNode(hasText("Новый комплект") and dialog).assertExists()
        compose.onNodeWithTag("dv_kit_name").assertExists()
        cancelDialog("Новый комплект")
    }

    @Test
    @Config(fontScale = 1f)
    fun normalFontKeepsBothCatalogActionsAvailable() {
        host(fontScale = 1f)
        assertPrimary("dv_gear_add", "Добавить предмет", 1f, 56).performTouchInput { click(center) }
        compose.onNode(hasText("Новое снаряжение") and dialog).assertExists()
        compose.onNodeWithTag("dv_gear_name").assertExists()
        cancelDialog("Новое снаряжение")
        openKits()
        assertPrimary("dv_kit_add", "Создать комплект", 1f, 56, scroll = true)
            .performTouchInput { click(center) }
        compose.onNode(hasText("Новый комплект") and dialog).assertExists()
        compose.onNodeWithTag("dv_kit_name").assertExists()
        cancelDialog("Новый комплект")
    }

    @Test
    @Config(fontScale = 2f)
    fun kitActionsWrapAndOpenIndependentTargetsWithoutMutatingData() {
        host(populated)
        openKits()
        // Measure the entire action group at one scroll position, not separately
        // after moving each control into view (which would mask horizontal clipping).
        showKitActionArea()
        verifyKitActionGeometry()

        action("Вес и комплектность").performTouchInput { click(center) }
        val calculator = "Вес и комплектность · ${kit.name}"
        compose.onNode(hasText(calculator) and dialog).assertExists()
        compose.onNode(hasText("Закрыть") and dialog).assertIsDisplayed().performTouchInput { click(center) }
        compose.onNode(hasText(calculator) and dialog).assertDoesNotExist()
        showKitActionArea()
        verifyKitActionGeometry()

        action("Экспортировать").performTouchInput { click(center) }
        compose.runOnIdle {
            assertEquals(listOf(LocalExportRequest("GEAR", "KIT", kit.id, "GEAR-${kit.name}")), exports)
            assertTrue(planTargets.isEmpty())
        }
        action("Планы").performTouchInput { click(center) }
        compose.runOnIdle {
            assertEquals(listOf(kit.id), planTargets)
            assertEquals(1, exports.size)
        }
        action("Удалить").performTouchInput { click(center) }
        val deleteTitle = "Удалить комплект?"
        compose.onNode(hasText(deleteTitle) and dialog).assertExists()
        // Never confirm deletion; the complete input snapshot must survive.
        cancelDialog(deleteTitle)
        compose.runOnIdle {
            assertEquals(populated, fixture!!.snapshot)
            assertEquals(0, fixture!!.acceptedWrites.get())
        }
    }

    @Test
    @Config(fontScale = 2f)
    fun copyTapCreatesExactlyOneInMemoryKitWithoutChangingOriginalMembers() {
        host(populated, allowCopy = true)
        openKits()
        showKitActionArea()
        verifyKitActionGeometry()
        action("Копировать").performTouchInput { click(center) }
        compose.waitUntil(15_000) { fixture!!.acceptedWrites.get() == 1 }
        val copiedName = "${kit.name} — копия"
        compose.waitUntil(15_000) { compose.onAllNodesWithText(copiedName).fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText(copiedName).performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            val actual = fixture!!.snapshot
            assertEquals(populated.items, actual.items)
            assertEquals(kit, actual.kits.single { it.id == kit.id })
            val copy = actual.kits.single { it.id != kit.id }
            assertEquals(copiedName, copy.name)
            assertEquals(kit.itemIds, copy.itemIds)
            assertFalse(copy.isBuiltIn)
            assertTrue(exports.isEmpty() && planTargets.isEmpty())
        }
    }

    @Test
    @Config(fontScale = 2f)
    fun compactAppearanceKeepsStackedTabsAndInventoryStatusAtDoubleFont() {
        host(populated, appearance = AppearanceSettings(basePalette = AppearanceBasePalette.NEUTRAL,
            cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT,
            iconStyle = AppearanceIconStyle.ROUNDED))
        val hostBounds = compose.onNodeWithTag("gear-phase2-host").fetchSemanticsNode().boundsInRoot
        val tabs = listOf("dv_gear_inventory" to "Инвентарь · 1", "dv_gear_kits" to "Комплекты · 1").map { (tag, text) ->
            val tab = compose.onNodeWithTag(tag).assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            val node = tab.fetchSemanticsNode()
            val label = compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
            assertTextLayout(label, text, 2f, LayoutDirection.Ltr, node.boundsInRoot)
            assertVisibleTouchTarget(tab, 48, hostBounds, text)
        }
        assertEquals("Stacked tabs must use the same available width", tabs[0].width, tabs[1].width, 1f)
        assertTrue("Stacked tab touch areas intersect", tabs[0].bottom <= tabs[1].top + 0.5f)
        compose.onNodeWithTag("dv_gear_inventory").assertIsSelected()
        compose.onNodeWithTag("dv_gear_kits").assertIsNotSelected()
        listOf("Позиций: 1 · Единиц: 2", "Требуют ремонта: 0 · Изношены: 0",
            "По сохранённым данным, не проверка исправности.").forEach { text ->
            val label = compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            val layout = checkedTextLayout(label, text, 2f, LayoutDirection.Ltr)
            assertTextFits(label, text, layout, hostBounds)
        }
        assertPrimary("dv_gear_add", "Добавить предмет", 2f, 80)
        compose.runOnIdle {
            assertEquals(populated, fixture!!.snapshot)
            assertEquals(0, fixture!!.acceptedWrites.get())
        }
    }

    private fun host(
        initial: GearSnapshot = GearSnapshot(emptyList(), emptyList()),
        fontScale: Float = 2f,
        direction: LayoutDirection = LayoutDirection.Ltr,
        allowCopy: Boolean = false,
        appearance: AppearanceSettings? = null,
    ) {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val storage = CatalogFixture(initial, allowCopy)
        fixture = storage
        val gear = GearRepository(storage, object : GearPhotoStorage {
            override suspend fun copyFrom(uri: Uri): String = unexpectedWrite()
            override fun delete(fileName: String): Boolean = unexpectedWrite()
            override fun file(fileName: String): File = unexpectedWrite()
            override fun totalBytes(): Long = 0L
        })
        val planner = PlannerRepository(object : PlannerStorage {
            override fun load() = PlannerLoadResult.Success(emptyList())
            override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult =
                unexpectedWrite()
        })
        val journal = JournalGearRepository(object : JournalGearStorage {
            override fun load() = JournalGearListResult.Success(emptyMap())
            override fun update(transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>): JournalGearUpdateResult =
                unexpectedWrite()
        })
        val preferences = ctx.getSharedPreferences("synthetic_gear_phase2_compact", Context.MODE_PRIVATE)
        assertTrue(preferences.edit().clear().commit())
        sidecar = preferences
        sidecarBefore = preferences.all.toMap()
        val favorites = GearFavoriteStore(preferences)
        val maintenance = GearMaintenanceStore(preferences)
        var androidWidth = 0
        var androidFont = 0f
        var composeDensity = 0f
        var composeFont = 0f
        var actualDirection: LayoutDirection? = null
        compose.setContent {
            // Only layout direction is overridden in the RTL test. Font size,
            // density and width must come from the real Robolectric configuration.
            CompositionLocalProvider(
                LocalLayoutDirection provides direction,
                LocalExportActionsLocal provides LocalExportActions(isBusy = false) { req ->
                    exports += req
                    true
                },
            ) {
                val configuration = LocalContext.current.resources.configuration
                val density = LocalDensity.current
                val layoutDirection = LocalLayoutDirection.current
                SideEffect {
                    androidWidth = configuration.screenWidthDp
                    androidFont = configuration.fontScale
                    composeDensity = density.density
                    composeFont = density.fontScale
                    actualDirection = layoutDirection
                }
                val screen: @androidx.compose.runtime.Composable () -> Unit = {
                    Box(Modifier.fillMaxSize().testTag("gear-phase2-host")) {
                        GearScreen(gear, favorites, maintenance, planner, journal,
                            onBack = {}, onOpenRelatedPlans = { planTargets += it })
                    }
                }
                if (appearance == null) {
                    DikoraTheme(darkTheme = direction == LayoutDirection.Rtl, content = screen)
                } else {
                    DikoraAppearanceTheme(darkTheme = direction == LayoutDirection.Rtl,
                        appearance = appearance, content = screen)
                }
            }
        }
        compose.onNodeWithTag("gear-phase2-host").assertWidthIsEqualTo(320.dp)
        compose.runOnIdle {
            assertEquals(320, androidWidth)
            assertEquals(fontScale, androidFont, 0f)
            assertEquals(1f, composeDensity, 0f)
            assertEquals(fontScale, composeFont, 0f)
            assertEquals(direction, actualDirection)
        }
        compose.waitUntil(15_000) {
            compose.onAllNodes(hasTestTag("dv_gear_add") and hasClickAction() and isEnabled()).fetchSemanticsNodes().size == 1
        }
    }

    private fun openKits() {
        val tab = compose.onNodeWithTag("dv_gear_kits")
        tab.assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        tab.assertIsSelected()
    }

    private fun cancelDialog(title: String) {
        compose.onNode(hasText("Отмена") and dialog).assertIsDisplayed().performTouchInput { click(center) }
        compose.onNode(hasText(title) and dialog).assertDoesNotExist()
    }

    private fun action(text: String): SemanticsNodeInteraction =
        compose.onNode(hasText(text) and hasClickAction())

    private fun showKitActionArea() {
        compose.onNodeWithTag("dv_kit_add").performScrollTo().assertIsDisplayed()
        compose.waitForIdle()
    }

    private fun verifyKitActionGeometry() {
        val labels = listOf("Вес и комплектность", "Экспортировать", "Планы", "Копировать", "Удалить")
        val host = compose.onNodeWithTag("gear-phase2-host").fetchSemanticsNode().boundsInRoot
        val rectangles = labels.map { text ->
            val control = action(text).assertIsDisplayed().assertIsEnabled()
            val target = control.fetchSemanticsNode()
            val label = compose.onNode(hasText(text) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            assertTextLayout(label, text, 2f, LayoutDirection.Ltr, target.boundsInRoot)
            assertVisibleTouchTarget(control, 48, host, text)
        }
        // At double-size text the four secondary actions need more than one
        // row. All five controls must be simultaneously visible and disjoint.
        val footer = rectangles.drop(1)
        assertTrue("No action wrapping at 320dp / 200% font",
            footer.indices.any { i -> (i + 1 until footer.size).any { j ->
                val a = footer[i]
                val b = footer[j]
                // At least two footer controls occupy overlapping x ranges
                // in distinct vertical rows. Different vertical alignment
                // or unequal heights in a single row cannot pass this.
                min(a.right, b.right) - max(a.left, b.left) > 1f &&
                    (a.bottom <= b.top + 0.5f || b.bottom <= a.top + 0.5f)
            } })
        for (i in rectangles.indices) for (j in i + 1 until rectangles.size) {
            val a = rectangles[i]
            val b = rectangles[j]
            val overlapWidth = min(a.right, b.right) - max(a.left, b.left)
            val overlapHeight = min(a.bottom, b.bottom) - max(a.top, b.top)
            assertFalse("Overlapping reported touch bounds: ${labels[i]} / ${labels[j]}",
                overlapWidth > 0.5f && overlapHeight > 0.5f)
        }
    }

    private fun assertPrimary(
        tag: String, text: String, fontScale: Float, minHeightDp: Int,
        direction: LayoutDirection = LayoutDirection.Ltr, scroll: Boolean = false,
    ): SemanticsNodeInteraction {
        val button = compose.onNodeWithTag(tag)
        if (scroll) button.performScrollTo()
        button.assertIsDisplayed().assertIsEnabled()
        val target = button.fetchSemanticsNode()
        // Confirm the real text received the intended font/direction before
        // accepting a height failure; a misconfigured render is not proof.
        val label = compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
        val layout = checkedTextLayout(label, text, fontScale, direction)
        val host = compose.onNodeWithTag("gear-phase2-host").fetchSemanticsNode().boundsInRoot
        assertVisibleTouchTarget(button, minHeightDp, host, tag)
        assertTextFits(label, text, layout, target.boundsInRoot)
        return button
    }

    private fun assertTextLayout(
        label: SemanticsNodeInteraction, text: String, fontScale: Float,
        direction: LayoutDirection, owner: Rect,
    ) {
        val layout = checkedTextLayout(label, text, fontScale, direction)
        assertTextFits(label, text, layout, owner)
    }

    private fun checkedTextLayout(
        label: SemanticsNodeInteraction, text: String, fontScale: Float, direction: LayoutDirection,
    ): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        label.assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            assertTrue("$text missing text layout", it(layouts))
        }
        assertEquals("$text unexpected layout count", 1, layouts.size)
        val layout = layouts.single()
        assertEquals("$text mdpi", 1f, layout.layoutInput.density.density, 0f)
        assertEquals("$text effective font scale", fontScale, layout.layoutInput.density.fontScale, 0f)
        assertEquals("$text actual layout direction", direction, layout.layoutInput.layoutDirection)
        assertEquals(text, layout.layoutInput.text.text)
        return layout
    }

    private fun assertTextFits(
        label: SemanticsNodeInteraction, text: String, layout: TextLayoutResult, owner: Rect,
    ) {
        val node = label.fetchSemanticsNode()
        val bounds = node.boundsInRoot
        assertEquals("$text clipped width", node.size.width.toFloat(), bounds.width, 1f)
        assertEquals("$text clipped height", node.size.height.toFloat(), bounds.height, 1f)
        assertInside(bounds, owner, "$text outside action")
        assertTrue("$text missing text line", layout.lineCount > 0)
        // hasVisualOverflow can be a false positive at native fontScale=2.
        assertFalse("$text real paragraph does not fit allotted width or height",
            layout.multiParagraph.width > layout.layoutInput.constraints.maxWidth ||
                layout.didOverflowHeight || (0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals("$text trailing characters clipped", text.length,
            layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
    }

    private fun assertVisibleTouchTarget(
        control: SemanticsNodeInteraction, minHeightDp: Int, host: Rect, label: String,
    ): Rect {
        val node = control.fetchSemanticsNode()
        val visible = node.boundsInRoot
        val minHeight = with(compose.density) { minHeightDp.dp.toPx() }
        val minTouch = with(compose.density) { 48.dp.toPx() }
        assertTrue("$label action height ${node.size.height}px < $minHeight px", node.size.height >= minHeight)
        assertEquals("$label clipped width", node.size.width.toFloat(), visible.width, 1f)
        assertEquals("$label clipped height", node.size.height.toFloat(), visible.height, 1f)
        val touch = node.touchBoundsInRoot
        assertTrue("$label reported touch target too small", touch.width >= minTouch && touch.height >= minTouch)
        assertInside(visible, host, "$label visible bounds outside host")
        assertInside(touch, host, "$label reported touch bounds outside host")
        return touch
    }

    private fun assertInside(inner: Rect, outer: Rect, message: String) {
        assertTrue("$message: $inner, $outer", inner.left >= outer.left - 1f &&
            inner.top >= outer.top - 1f && inner.right <= outer.right + 1f && inner.bottom <= outer.bottom + 1f)
    }
}
