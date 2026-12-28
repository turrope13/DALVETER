package ru.dikora.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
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
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Actual guest-root hub first viewports in one matching synthetic appearance, light and dark.
 * Screenshot-only UI navigation: do not activate any map, trip, search, data, account, permission,
 * network, weather or backup action. No imported/private content, physical device or release claim. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterHubPremiumCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val template = AppearanceSettings(
        basePalette = AppearanceBasePalette.PEARL,
        iconStyle = AppearanceIconStyle.ROUNDED,
        glassMode = AppearanceGlassMode.CLEAR,
        glassIntensity = 75,
        cardShape = AppearanceCardShape.ROUNDED,
        density = AppearanceDensity.COMPACT,
        motion = AppearanceMotion.OFF,
    )
    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    @Test fun premiumHubsPearlLight() = render(false, "light")
    @Test fun premiumHubsNatureDark() = render(true, "dark")

    private fun render(dark: Boolean, suffix: String) {
        val desired = template.copy(basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL)
        val expectedRaw = "4|${if (dark) "nature" else "pearl"}|default|rounded|clear|75|rounded|compact|inherit|off|flat"
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val oldAppearancePresent = prefs.contains(key)
        val localPrefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (localPrefs.contains("welcome_complete")) localPrefs.getBoolean("welcome_complete", false) else null
        val oldDark = if (localPrefs.contains("dark_theme")) localPrefs.getBoolean("dark_theme", false) else null
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val mapConsentPresent = mapNetwork.contains("enabled")
        val legacy = localPrefs.getString("journal_entries", null)
        val legacyPresent = localPrefs.contains("journal_entries")
        val savedPlaces = localPrefs.getString("saved_places", null)
        val placesPresent = localPrefs.contains("saved_places")
        // Fail closed before entering the root. Do not put raw data/region identifiers in assertion messages.
        assertTrue("Only a synthetic guest without a home region may be captured",
            store.homeRegionId == null && localPrefs.getString("home_region_id_v1", null) == null && !localPrefs.contains("home_region_id_v1"))
        assertFalse("No map network consent in this fixture", mapNetwork.getBoolean("enabled", false))
        assertTrue("Only absent or empty synthetic legacy input", legacy == null || legacy == "[]")
        assertTrue("Only absent or empty synthetic saved places", savedPlaces == null || savedPlaces == "[]")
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
            // Single monotonic time budget for navigation readiness; no polling sleeps or unbounded loops.
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60)
            await(tab("Главная"), deadline).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertEquals(dark, store.isDarkTheme)
            }
            for ((label, slug) in listOf("Выезд" to "outing", "Инструменты" to "tools", "Ещё" to "more")) {
                val hubTag = "dalveter-hub-$slug"
                await(tab(label), deadline).assertIsDisplayed().assertHasClickAction().performTouchInput { click(center) }
                await(tab(label), deadline).assertIsSelected()
                await(hasTestTag(hubTag), deadline).assertIsDisplayed()
                compose.waitForIdle()
                val primaryBounds = when (slug) {
                    "outing" -> {
                        await(hasTestTag("dalveter-outing-segment-planned"), deadline).assertIsDisplayed().assertIsSelected()
                        val peer = actualTile(hubTag, "Мои планы", deadline)
                        val filled = actualTile(hubTag, "Создать план", deadline)
                        assertSamePeerGeometry(peer, filled)
                        filled.fetchSemanticsNode().boundsInWindow
                    }
                    "tools" -> {
                        await(hasTestTag("dalveter-hub-tools-search"), deadline).assertIsDisplayed()
                        val edit = await(hasTestTag("dalveter-hub-tools-edit-favorites"), deadline).assertIsDisplayed()
                            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                        val filter = await(hasTestTag("dalveter-hub-tools-only-favorites"), deadline).assertIsDisplayed()
                            .assertHeightIsAtLeast(48.dp).assertIsOff()
                        assertUnclipped(edit, "favorite editor")
                        assertUnclipped(filter, "favorite filter")
                        val heading = compose.onNodeWithText("Избранное", useUnmergedTree = true)
                            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                        val editBox = edit.fetchSemanticsNode().boundsInRoot
                        assertTrue("Favorite title and edit share a vertical band",
                            heading.top < editBox.bottom && editBox.top < heading.bottom && heading.left < editBox.left)
                        assertTrue(editBox.bottom <= filter.fetchSemanticsNode().boundsInRoot.top)
                        // These destinations are merely visible; never click map / offline data.
                        assertSamePeerGeometry(actualTile(hubTag, "Карта и места", deadline), actualTile(hubTag, "Офлайн-карты", deadline))
                        null
                    }
                    "more" -> {
                        await(hasTestTag("dalveter-hub-more-search"), deadline).assertIsDisplayed()
                        val catalog = actualTile(hubTag, "Все разделы", deadline)
                        val assistant = actualTile(hubTag, "Помощник", deadline)
                        assertSamePeerGeometry(catalog, assistant)
                        listOf("Все разделы" to catalog, "Помощник" to assistant).forEachIndexed { index, (actionLabel, tile) ->
                            val tag = "dalveter-hub-section-0-action-${index}"
                            val tileBounds = tile.fetchSemanticsNode().boundsInRoot
                            val icon = compose.onNodeWithTag("$tag-icon", useUnmergedTree = true).assertIsDisplayed()
                                .assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp).assertHasNoClickAction()
                                .fetchSemanticsNode().boundsInRoot
                            val arrow = compose.onNodeWithTag("$tag-arrow", useUnmergedTree = true).assertIsDisplayed()
                                .assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp).assertHasNoClickAction()
                                .fetchSemanticsNode().boundsInRoot
                            val text = compose.onNode(hasText(actionLabel) and hasAnyAncestor(hasTestTag(tag)) and
                                SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult),
                                useUnmergedTree = true).assertIsDisplayed()
                            assertUnclipped(text, actionLabel)
                            val title = text.fetchSemanticsNode().boundsInRoot
                            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                            text.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
                                assertTrue(it(layouts))
                            }
                            val layout = layouts.single()
                            assertEquals(actionLabel, layout.layoutInput.text.text)
                            assertFalse("Actual title has no visual overflow", layout.hasVisualOverflow)
                            assertEquals(icon.center.y, arrow.center.y, 1f)
                            assertTrue("Paired tile reserves separate anchors", icon.right <= arrow.left &&
                                icon.left >= tileBounds.left && arrow.right <= tileBounds.right)
                            assertTrue("Paired tile title below real anchors", title.top >= maxOf(icon.bottom, arrow.bottom) - 1f)
                            assertTrue("Paired tile title contained", title.left >= tileBounds.left &&
                                title.right <= tileBounds.right && title.bottom <= tileBounds.bottom)
                        }
                        println("MORE_CAPTURE_PAIRED_CONTROLS catalog=1 assistant=1 passiveAnchors=4 completeTitles=2 alignedPeers=1")
                        assertSamePeerGeometry(actualTile(hubTag, "Справочник", deadline), actualTile(hubTag, "Поиск по приложению", deadline))
                        null
                    }
                    else -> error("Unknown synthetic hub")
                }
                // No scrolling or editing before capture. The actual first viewport and all selected
                // route semantics must be intact; compare the filled Outing tile to the real scheme.
                compose.runOnIdle {
                    assertEquals(expectedRaw, prefs.getString(key, null))
                    assertEquals(desired, AppearancePreferences.read(context))
                    assertEquals(dark, store.isDarkTheme)
                    assertTrue("Home region must remain unset", store.homeRegionId == null &&
                        localPrefs.getString("home_region_id_v1", null) == null && !localPrefs.contains("home_region_id_v1"))
                    assertFalse("No map consent may be enabled", mapNetwork.getBoolean("enabled", false))
                    assertTrue("Map consent presence unchanged", mapNetwork.contains("enabled") == mapConsentPresent)
                    assertTrue("Legacy journal must remain unchanged", localPrefs.getString("journal_entries", null) == legacy &&
                        localPrefs.contains("journal_entries") == legacyPresent)
                    assertTrue("Saved places must remain unchanged", localPrefs.getString("saved_places", null) == savedPlaces &&
                        localPrefs.contains("saved_places") == placesPresent)
                }
                val primary = primaryBounds?.let { it to resolveDalveterAppearanceScheme(desired, dark).primary.toArgb() }
                capture("redesign-premium-hubs-$slug-$suffix", primary)
            }
        } finally {
            // Restore raw presence/value, including absent keys and old appearance documents.
            // Never re-encode or migrate a previous fixture during cleanup.
            val editor = prefs.edit()
            if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
            assertTrue(editor.commit())
            assertTrue("Appearance fixture cleanup", prefs.getString(key, null) == oldRaw && prefs.contains(key) == oldAppearancePresent)
            val localEditor = localPrefs.edit()
            if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
            if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
            assertTrue(localEditor.commit())
            assertEquals(oldDark != null, localPrefs.contains("dark_theme"))
            assertEquals(oldWelcome != null, localPrefs.contains("welcome_complete"))
            if (oldDark != null) assertEquals(oldDark, localPrefs.getBoolean("dark_theme", false))
            if (oldWelcome != null) assertEquals(oldWelcome, localPrefs.getBoolean("welcome_complete", false))
            assertTrue("Home region must remain unset after cleanup", store.homeRegionId == null &&
                localPrefs.getString("home_region_id_v1", null) == null && !localPrefs.contains("home_region_id_v1"))
            assertFalse("No map consent may be enabled after cleanup", mapNetwork.getBoolean("enabled", false))
            assertTrue("Map consent presence unchanged", mapNetwork.contains("enabled") == mapConsentPresent)
            assertTrue("Legacy journal unchanged after cleanup", localPrefs.getString("journal_entries", null) == legacy &&
                localPrefs.contains("journal_entries") == legacyPresent)
            assertTrue("Saved places unchanged after cleanup", localPrefs.getString("saved_places", null) == savedPlaces &&
                localPrefs.contains("saved_places") == placesPresent)
        }
    }

    private fun tab(label: String): SemanticsMatcher {
        val sibling = if (label == "Ещё") "Главная" else "Ещё"
        return SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            (hasText(label) or hasContentDescription(label)) and
            hasAnySibling(hasText(sibling) or hasContentDescription(sibling))
    }

    private fun await(matcher: SemanticsMatcher, deadline: Long): SemanticsNodeInteraction {
        val remaining = deadline - System.nanoTime()
        check(remaining > 0) { "Hub capture readiness deadline exceeded" }
        val timeout = minOf(20_000L, TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1L))
        compose.waitUntil(timeout) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun actualTile(hubTag: String, label: String, deadline: Long): SemanticsNodeInteraction {
        val node = await(button and hasText(label) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)), deadline)
            .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertUnclipped(node, label)
        return node
    }

    private fun assertSamePeerGeometry(first: SemanticsNodeInteraction, second: SemanticsNodeInteraction) {
        val a = first.fetchSemanticsNode().boundsInRoot
        val b = second.fetchSemanticsNode().boundsInRoot
        assertEquals(a.width, b.width, 1f)
        assertEquals(a.height, b.height, 1f)
        assertEquals(a.top, b.top, 1f)
        assertTrue(a.right < b.left)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun capture(name: String, primary: Pair<Rect, Int>?) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height == 844 && view.resources.displayMetrics.densityDpi == 160)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    sampledColors.add(bitmap.getPixel(x, y))
                }
                check(sampledColors.size >= 6) { "Capture has insufficient pixel variation" }
                primary?.let { (bounds, expectedColor) ->
                    val origin = IntArray(2)
                    view.getLocationInWindow(origin)
                    check(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
                    check(bounds.left >= origin[0] && bounds.top >= origin[1] && bounds.right <= origin[0] + view.width && bounds.bottom <= origin[1] + view.height)
                    val x = ((bounds.left + bounds.right) / 2f - origin[0]).roundToInt()
                    val y = (bounds.bottom - origin[1] - 5f).roundToInt()
                    check(x in 0 until bitmap.width && y in 0 until bitmap.height)
                    assertEquals("Real routed primary tile must have the configured accent fill", expectedColor, bitmap.getPixel(x, y))
                }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        val CAPTURE_NAMES = setOf(
            "redesign-premium-hubs-outing-light", "redesign-premium-hubs-outing-dark",
            "redesign-premium-hubs-tools-light", "redesign-premium-hubs-tools-dark",
            "redesign-premium-hubs-more-light", "redesign-premium-hubs-more-dark",
        )
    }
}
