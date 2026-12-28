package ru.dikora.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.journal.JournalDatabase

/** Synthetic guest root at real 320dp / 200% configuration. Verify that final hub actions
 * scroll completely above the actual dock and accept a physical tap into the existing local
 * catalogue/control-center routes. No map, data change, permission, network, export or file
 * capture operation; native decor pixels are sampled only in memory. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterHubBottomReachabilityUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val premiumTemplate = AppearanceSettings(basePalette = AppearanceBasePalette.PEARL,
        iconStyle = AppearanceIconStyle.ROUNDED, glassMode = AppearanceGlassMode.CLEAR,
        glassIntensity = 75, cardShape = AppearanceCardShape.ROUNDED,
        density = AppearanceDensity.COMPACT, motion = AppearanceMotion.OFF)
    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private val dock = hasTestTag("dv_nav_glass_surface")
    private val actionTag = SemanticsMatcher("Exact hub action tag") { node ->
        node.config.getOrNull(SemanticsProperties.TestTag)?.matches(Regex("dalveter-hub-section-\\d+-action-\\d+")) == true
    }

    @Test fun toolsLastCatalogueActionFullyReachableAboveDockAtDoubleFont() = verify(
        dark = true, tabLabel = "Инструменты", hubTag = "dalveter-hub-tools",
        labels = listOf("Карта и места", "Офлайн-карты", "Прогноз и небесные явления", "Полевые расчёты",
            "Снаряжение", "Справочник", "Локальный помощник", "План безопасности", "Каталог инструментов"),
        finalTag = "dalveter-hub-section-5-action-0", finalSubtitle = "Поиск по функциям приложения",
        destinationHeading = "Все возможности DALVETER",
    )

    @Test fun moreLastControlCenterActionFullyReachableAboveDockAtDoubleFont() = verify(
        dark = false, tabLabel = "Ещё", hubTag = "dalveter-hub-more",
        labels = listOf("Все разделы", "Помощник", "Справочник", "Поиск по приложению", "Черновики и публикации",
            "Личный профиль", "Офлайн-центр", "Резервное копирование", "Центр управления"),
        finalTag = "dalveter-hub-section-5-action-0", finalSubtitle = "Настройки и состояние модулей",
        destinationHeading = "Центр управления",
    )

    private fun verify(dark: Boolean, tabLabel: String, hubTag: String, labels: List<String>,
        finalTag: String, finalSubtitle: String, destinationHeading: String) {
        val desired = premiumTemplate.copy(basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL)
        val expectedRaw = "4|${if (dark) "nature" else "pearl"}|default|rounded|clear|75|rounded|compact|inherit|off|flat"
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val oldAppearancePresent = prefs.contains(key)
        val local = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (local.contains("welcome_complete")) local.getBoolean("welcome_complete", false) else null
        val oldDark = if (local.contains("dark_theme")) local.getBoolean("dark_theme", false) else null
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val mapConsentPresent = mapNetwork.contains("enabled")
        val legacy = local.getString("journal_entries", null)
        val legacyPresent = local.contains("journal_entries")
        val savedPlaces = local.getString("saved_places", null)
        val placesPresent = local.contains("saved_places")
        assertTrue("Only absent or empty synthetic legacy data", legacy == null || legacy == "[]")
        assertTrue("Only absent or empty synthetic places", savedPlaces == null || savedPlaces == "[]")
        fun assertSyntheticUnchanged() {
            assertTrue("Synthetic home region stays absent", store.homeRegionId == null &&
                local.getString("home_region_id_v1", null) == null && !local.contains("home_region_id_v1"))
            assertFalse("No map network consent", mapNetwork.getBoolean("enabled", false))
            assertTrue("Map consent presence unchanged", mapNetwork.contains("enabled") == mapConsentPresent)
            assertTrue("Legacy document unchanged", local.getString("journal_entries", null) == legacy &&
                local.contains("journal_entries") == legacyPresent)
            assertTrue("Places document unchanged", local.getString("saved_places", null) == savedPlaces &&
                local.contains("saved_places") == placesPresent)
        }
        assertSyntheticUnchanged()
        assertEmptyJournal(context)
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, desired))
            assertEquals(expectedRaw, prefs.getString(key, null))
            assertEquals(desired, AppearancePreferences.read(context))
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
                DikoraApp()
            }
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60)
            await(tab("Главная"), deadline).assertIsSelected().assertIsDisplayed()
            compose.runOnIdle {
                assertEquals(320, width)
                assertEquals(760, height)
                assertEquals(1f, density, 0f)
                assertEquals(2f, font, 0f)
            }
            await(tab(tabLabel), deadline).assertIsDisplayed().performTouchInput { click(center) }
            await(tab(tabLabel), deadline).assertIsSelected()
            val hub = hasTestTag(hubTag)
            await(hub, deadline).assertIsDisplayed()
            // Every real wired action remains addressable, including offscreen rows. Do not activate
            // map/offline/AI/backup controls to prove their existence.
            compose.onAllNodes(actionTag and hasAnyAncestor(hub), useUnmergedTree = true).assertCountEquals(labels.size)
            labels.forEach { label ->
                compose.onAllNodes(button and hasText(label) and hasClickAction() and hasAnyAncestor(hub)).assertCountEquals(1)
            }
            val final = button and hasTestTag(finalTag) and hasText(labels.last()) and hasClickAction() and hasAnyAncestor(hub)
            val target = await(final, deadline).performScrollTo().assertIsDisplayed().assertIsEnabled()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val dockNode = compose.onNode(dock, useUnmergedTree = true).assertIsDisplayed()
            assertCompleteText(finalTag, labels.last())
            assertCompleteText(finalTag, finalSubtitle)
            assertDockNames(tabLabel)
            assertAboveDock(target, hub, dockNode)
            assertActualDecor(target, dockNode)
            compose.runOnIdle { assertSyntheticUnchanged() }
            // Physical click into read-only local destinations proves the row is not hidden behind
            // an overlay or accidentally routed to a dock tab. Do not activate any child action.
            target.performTouchInput { click(center) }
            await(hasText(destinationHeading) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading), deadline)
                .assertIsDisplayed()
            compose.onNode(hub).assertDoesNotExist()
            compose.onNode(dock, useUnmergedTree = true).assertDoesNotExist()
            assertEmptyJournal(context)
            await(hasContentDescription("Назад") and hasClickAction(), deadline).assertIsDisplayed().performTouchInput { click(center) }
            await(tab(tabLabel), deadline).assertIsSelected()
            val returned = await(final, deadline).performScrollTo().assertIsDisplayed().assertIsEnabled()
            assertAboveDock(returned, hub, compose.onNode(dock, useUnmergedTree = true).assertIsDisplayed())
            compose.runOnIdle {
                assertSyntheticUnchanged()
                assertEquals(expectedRaw, prefs.getString(key, null))
                assertEquals(desired, AppearancePreferences.read(context))
            }
        } finally {
            val editor = prefs.edit()
            if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
            assertTrue(editor.commit())
            assertTrue("Appearance raw cleanup", prefs.getString(key, null) == oldRaw && prefs.contains(key) == oldAppearancePresent)
            val localEditor = local.edit()
            if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
            if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
            assertTrue(localEditor.commit())
            assertEquals(oldDark != null, local.contains("dark_theme"))
            assertEquals(oldWelcome != null, local.contains("welcome_complete"))
            if (oldDark != null) assertEquals(oldDark, local.getBoolean("dark_theme", false))
            if (oldWelcome != null) assertEquals(oldWelcome, local.getBoolean("welcome_complete", false))
            assertSyntheticUnchanged()
        }
    }

    private fun assertEmptyJournal(context: Context) {
        val empty = runBlocking {
            withContext(Dispatchers.IO) {
                val dao = JournalDatabase.get(context).journalDao()
                dao.getAllOutingsForBackup().isEmpty() && dao.getAllEventsForBackup().isEmpty() && dao.getAllPhotosForBackup().isEmpty()
            }
        }
        assertTrue("Only empty synthetic Room journal data", empty)
    }

    private fun tab(label: String): SemanticsMatcher = tabRole and hasContentDescription(label) and hasAnyAncestor(dock)

    private fun await(matcher: SemanticsMatcher, deadline: Long): SemanticsNodeInteraction {
        val remaining = deadline - System.nanoTime()
        check(remaining > 0) { "Hub reachability deadline exceeded" }
        compose.waitUntil(minOf(20_000L, TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1L))) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1
        }
        return compose.onNode(matcher)
    }

    private fun assertDockNames(selected: String) {
        compose.onAllNodes(tabRole and hasClickAction() and hasAnyAncestor(dock)).assertCountEquals(5)
        for (label in listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё")) {
            val tab = compose.onNode(tab(label)).assertIsDisplayed().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            if (label == selected) tab.assertIsSelected() else tab.assertIsNotSelected()
        }
    }

    private fun assertCompleteText(tag: String, text: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(tag)) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).assertIsDisplayed()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(text, layout.layoutInput.text.text)
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        assertFalse("Final row label must not overflow", layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines)
        assertTrue(layout.lineCount > 0)
        for (line in 0 until layout.lineCount) assertFalse(layout.isLineEllipsized(line))
        assertEquals(text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        assertUnclipped(node)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals((full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals((full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun assertAboveDock(target: SemanticsNodeInteraction, hub: SemanticsMatcher, dockNode: SemanticsNodeInteraction) {
        assertUnclipped(target)
        val action = target.fetchSemanticsNode()
        val area = action.boundsInRoot
        val touch = action.touchBoundsInRoot
        val viewport = compose.onNode(hub).fetchSemanticsNode().boundsInRoot
        val dockTop = dockNode.fetchSemanticsNode().boundsInRoot.top
        val density = action.layoutInfo.density
        assertTrue(with(density) { touch.width.toDp() } >= 48.dp)
        assertTrue(with(density) { touch.height.toDp() } >= 48.dp)
        assertTrue("Entire final action and touch target must stay above the actual dock", area.bottom <= dockTop && touch.bottom <= dockTop)
        assertTrue("Final action must stay inside the scrolled viewport", area.left >= viewport.left - 1f &&
            area.right <= viewport.right + 1f && area.top >= viewport.top - 1f && area.bottom <= viewport.bottom + 1f)
    }

    private fun assertActualDecor(target: SemanticsNodeInteraction, dockNode: SemanticsNodeInteraction) {
        val actionBounds = target.fetchSemanticsNode().boundsInWindow
        val dockBounds = dockNode.fetchSemanticsNode().boundsInWindow
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 320 && view.height == 760 && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            fun crop(bounds: androidx.compose.ui.geometry.Rect): Rect {
                assertTrue(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
                return Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                    ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt()).also { box ->
                    assertTrue(box.left >= 0 && box.top >= 0 && box.right <= view.width && box.bottom <= view.height &&
                        box.width() >= 48 && box.height() >= 48)
                }
            }
            val action = crop(actionBounds)
            val bar = crop(dockBounds)
            assertTrue("Real native pixel crops cannot overlap", action.bottom <= bar.top)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                for (box in listOf(action, bar)) {
                    val colors = mutableSetOf<Int>()
                    for (y in box.top until box.bottom step 4) for (x in box.left until box.right step 4) {
                        colors.add(frame.getPixel(x, y))
                    }
                    assertTrue("Real dock/action region contains visible raster content", colors.size >= 3)
                }
            } finally { frame.recycle() }
        }
    }

    private companion object {
    }
}
