package ru.dikora.app.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.*

/** Real app root through More→Profile→Appearance, synthetic guest only. No map, GPS, weather
 * refresh, profile data edits, export or backup actions. Exact raw cosmetic fixture restored. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearancePremiumRootIntegrationUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val restored = StateRestorationTester(compose)
    private val old = AppearanceSettings("#A1B2C3", AppearanceIconStyle.ROUNDED, AppearanceBasePalette.VIOLET,
        AppearanceGlassMode.CLEAR, 80, AppearanceCardShape.ROUNDED, AppearanceDensity.COMPACT,
        "#246BD6", AppearanceMotion.REDUCED)
    private val desired = AppearanceSettings("#A1B2C3", AppearanceIconStyle.ROUNDED, AppearanceBasePalette.TAIGA,
        AppearanceGlassMode.CLEAR, 73, AppearanceCardShape.NORMAL, AppearanceDensity.COMFORTABLE,
        "#B65C20", AppearanceMotion.OFF, AppearanceBadgeStyle.RELIEF)

    @Test fun oldV3ReadOnlyPremiumDraftAndExplicitV4SaveRestoreThroughRealRoot() {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val local = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (local.contains("welcome_complete")) local.getBoolean("welcome_complete", false) else null
        val oldDark = if (local.contains("dark_theme")) local.getBoolean("dark_theme", false) else null
        val legacy = local.getString("journal_entries", null)
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        assertTrue("Only absent/empty synthetic legacy journal input", legacy == null || legacy == "[]")
        assertNull(store.homeRegionId)
        assertFalse(mapNetwork.getBoolean("enabled", false))
        val changes = CopyOnWriteArrayList<String?>()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed -> changes.add(changed) }
        fun assertStored(value: AppearanceSettings, raw: String, count: Int, expectedDark: Boolean = false) {
            compose.waitForIdle()
            compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
            compose.runOnIdle {
                assertEquals(value, AppearancePreferences.read(context))
                assertEquals(raw, prefs.getString(key, null))
                assertEquals(List(count) { key }, changes.toList())
                if (expectedDark) assertTrue("Only explicit dark toggle may enable dark mode", store.isDarkTheme)
                else assertFalse("Preset must not switch light/dark mode", store.isDarkTheme)
                assertTrue(local.contains("dark_theme"))
                assertEquals(expectedDark, local.getBoolean("dark_theme", false))
                assertNull(store.homeRegionId)
                assertFalse(mapNetwork.getBoolean("enabled", false))
                assertEquals(legacy, local.getString("journal_entries", null))
            }
        }
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(false))
            assertTrue(prefs.edit().putString(key, OLD_V3).commit())
            prefs.registerOnSharedPreferenceChangeListener(listener)
            restored.setContent { DikoraApp() }
            openAppearance()
            selected("appearance-base-VIOLET", "appearance-badge-FLAT", "appearance-pack-ROUNDED")
            node("appearance-apply").performScrollTo().assertIsNotEnabled()
            assertStored(old, OLD_V3, 0)

            choose("appearance-ready-pearl")
            selected("appearance-base-PEARL", "appearance-pack-ROUNDED", "appearance-badge-RELIEF",
                "appearance-glass-FROST", "appearance-shape-ROUNDED", "appearance-density-COMFORTABLE",
                "appearance-motion-SYSTEM", "appearance-nav-accent-inherit")
            assertProgress(75f)
            assertStored(old, OLD_V3, 0)
            restored.emulateSavedInstanceStateRestore()
            await(hasTestTag("dalveter-appearance")).assertExists()
            selected("appearance-ready-pearl", "appearance-base-PEARL", "appearance-badge-RELIEF")
            assertProgress(75f)
            assertStored(old, OLD_V3, 0)

            choose("appearance-ready-lake")
            selected("appearance-base-TAIGA", "appearance-pack-OUTLINE", "appearance-badge-RELIEF",
                "appearance-glass-FROST", "appearance-density-COMPACT", "appearance-motion-REDUCED",
                "appearance-nav-accent-custom")
            assertEquals("#246BD6", editable("appearance-hex"))
            assertEquals("#28765D", editable("appearance-nav-hex"))
            assertProgress(55f)
            // Every cosmetic field remains independently editable after a preset is selected.
            node("appearance-hex").performScrollTo().performTextReplacement("a1b2c3")
            node("appearance-nav-hex").performScrollTo().performTextReplacement("b65c20")
            choose("appearance-pack-ROUNDED")
            choose("appearance-badge-FLAT")
            choose("appearance-badge-RELIEF")
            choose("appearance-glass-CLEAR")
            node("appearance-glass-intensity").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(73f)) }
            choose("appearance-shape-NORMAL")
            choose("appearance-density-COMFORTABLE")
            choose("appearance-motion-OFF")
            node("appearance-ready-lake").performScrollTo().assertIsNotSelected()
            assertStored(old, OLD_V3, 0)

            openConfirmation()
            assertSummary()
            assertStored(old, OLD_V3, 0)
            node("appearance-cancel-confirm").assertIsDisplayed().performTouchInput { click(center) }
            node("appearance-confirm").assertDoesNotExist()
            assertStored(old, OLD_V3, 0)
            openConfirmation()
            restored.emulateSavedInstanceStateRestore()
            await(hasTestTag("appearance-confirm")).assertIsDisplayed()
            assertSummary()
            assertStored(old, OLD_V3, 0)
            // One actual visible explicit confirmation, not a semantic/implicit save.
            node("appearance-confirm").assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
            val backReady = hasTestTag("appearance-back") and isEnabled()
            val applyDisabled = hasTestTag("appearance-apply") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled)
            var diagnostic = "PREMIUM_SAVE_DIAG rawMatch=0 decodedMatch=0 keyEvents=0 keyMatch=0 backReady=0 applyDisabled=0 confirmCount=0"
            try {
                compose.waitUntil(20_000) {
                    val rawMatch = prefs.getString(key, null) == NEW_V4
                    val decodedMatch = AppearancePreferences.read(context) == desired
                    val events = changes.toList()
                    val keyMatch = events == listOf(key)
                    val backCount = compose.onAllNodes(backReady).fetchSemanticsNodes().size
                    val applyCount = compose.onAllNodes(applyDisabled).fetchSemanticsNodes().size
                    val confirmCount = compose.onAllNodes(hasTestTag("appearance-confirm")).fetchSemanticsNodes().size
                    fun bit(value: Boolean) = if (value) 1 else 0
                    diagnostic = "PREMIUM_SAVE_DIAG rawMatch=${bit(rawMatch)} decodedMatch=${bit(decodedMatch)} " +
                        "keyEvents=${events.size.coerceAtMost(99)} keyMatch=${bit(keyMatch)} " +
                        "backReady=${backCount.coerceAtMost(99)} applyDisabled=${applyCount.coerceAtMost(99)} confirmCount=${confirmCount.coerceAtMost(99)}"
                    rawMatch && decodedMatch && keyMatch && backCount == 1 && applyCount == 1 && confirmCount == 0
                }
            } catch (timeout: ComposeTimeoutException) { throw AssertionError(diagnostic).apply { initCause(timeout) } }
            assertStored(desired, NEW_V4, 1)
            restored.emulateSavedInstanceStateRestore()
            await(hasTestTag("dalveter-appearance")).assertExists()
            assertConfirmedChoices()
            assertStored(desired, NEW_V4, 1)
            node("appearance-back").performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
            node("dalveter-appearance").assertDoesNotExist()
            openProfileAppearance()
            assertConfirmedChoices()
            assertStored(desired, NEW_V4, 1)

            // Real app-root dark-mode persistence, independent of the V4 appearance document.
            val darkChanges = CopyOnWriteArrayList<String?>()
            val darkListener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
                if (changed == "dark_theme") darkChanges.add(changed)
            }
            local.registerOnSharedPreferenceChangeListener(darkListener)
            try {
                fun backToProfile() {
                    node("appearance-back").performScrollTo().assertIsDisplayed().assertIsEnabled()
                        .performTouchInput { click(center) }
                    node("dalveter-appearance").assertDoesNotExist()
                    await(hasTestTag("profile-theme-toggle")).assertExists()
                }
                fun assertTheme(expectedDark: Boolean, events: Int) {
                    val expectedState = if (expectedDark) ToggleableState.On else ToggleableState.Off
                    val toggle = hasTestTag("profile-theme-toggle") and
                        SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, expectedState)
                    compose.waitUntil(20_000) {
                        local.contains("dark_theme") && local.getBoolean("dark_theme", false) == expectedDark &&
                            darkChanges.toList() == List(events) { "dark_theme" } &&
                            compose.onAllNodes(toggle).fetchSemanticsNodes().size == 1
                    }
                    node("profile-theme-toggle").performScrollTo().assertIsDisplayed().assertIsEnabled()
                    if (expectedDark) node("profile-theme-toggle").assertIsOn()
                    else node("profile-theme-toggle").assertIsOff()
                    assertStored(desired, NEW_V4, 1, expectedDark)
                    assertEquals(List(events) { "dark_theme" }, darkChanges.toList())
                }
                backToProfile()
                assertTheme(false, 0)
                node("profile-theme-toggle").performTouchInput { click(center) }
                assertTheme(true, 1)
                restored.emulateSavedInstanceStateRestore()
                await(hasTestTag("profile-theme-toggle")).assertExists()
                assertTheme(true, 1)
                openProfileAppearance()
                assertConfirmedChoices()
                assertStored(desired, NEW_V4, 1, expectedDark = true)
                backToProfile()
                assertTheme(true, 1)
                node("profile-theme-toggle").performTouchInput { click(center) }
                assertTheme(false, 2)
                openProfileAppearance()
                assertConfirmedChoices()
                assertStored(desired, NEW_V4, 1)
                assertEquals(listOf("dark_theme", "dark_theme"), darkChanges.toList())
            } finally {
                local.unregisterOnSharedPreferenceChangeListener(darkListener)
            }
        } finally {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            val editor = prefs.edit()
            if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
            assertTrue(editor.commit())
            assertEquals(oldRaw, prefs.getString(key, null))
            val localEditor = local.edit()
            if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
            if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
            assertTrue(localEditor.commit())
            assertEquals(oldDark != null, local.contains("dark_theme"))
            assertEquals(oldWelcome != null, local.contains("welcome_complete"))
            assertEquals(oldDark ?: false, store.isDarkTheme)
            assertEquals(oldWelcome ?: false, store.hasCompletedWelcome)
        }
    }

    private fun assertConfirmedChoices() {
        selected("appearance-base-TAIGA", "appearance-pack-ROUNDED", "appearance-badge-RELIEF", "appearance-glass-CLEAR",
            "appearance-shape-NORMAL", "appearance-density-COMFORTABLE", "appearance-nav-accent-custom", "appearance-motion-OFF")
        assertEquals("#A1B2C3", editable("appearance-hex"))
        assertEquals("#B65C20", editable("appearance-nav-hex"))
        assertProgress(73f)
        node("appearance-confirm").assertDoesNotExist()
        node("appearance-apply").performScrollTo().assertIsNotEnabled()
    }

    private fun openAppearance() {
        val more = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            (hasText("Ещё") or hasContentDescription("Ещё")) and
            hasAnySibling(hasText("Главная") or hasContentDescription("Главная"))
        await(more).assertIsDisplayed().performClick()
        val hub = hasTestTag("dalveter-hub-more")
        val profile = hasText("Личный профиль") and hasClickAction() and hasAnyAncestor(hub)
        await(hub).performScrollToNode(profile)
        await(profile).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        openProfileAppearance()
    }

    private fun openProfileAppearance() {
        await(hasText("Оформление") and hasClickAction()).performScrollTo().assertIsDisplayed().assertIsEnabled()
            .performTouchInput { click(center) }
        await(hasTestTag("dalveter-appearance")).assertExists()
    }
    private fun openConfirmation() {
        node("appearance-apply").performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        await(hasTestTag("appearance-confirm")).assertIsDisplayed()
    }
    private fun assertSummary() {
        listOf("Основа: Таёжная основа", "Акцент: #A1B2C3", "Значки: Скруглённые", "Значки главной: Объёмные декоративные",
            "Стекло: Прозрачное стекло, 73%", "Карточки: Стандартные", "Плотность: Комфортная", "Цвет навигации: #B65C20", "Анимации: Без анимаций").forEach { label ->
            compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("appearance-confirm-body"))).performScrollTo().assertIsDisplayed()
        }
    }
    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun choose(tag: String) { node(tag).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }.assertIsSelected() }
    private fun selected(vararg tags: String) { tags.forEach { node(it).performScrollTo().assertIsSelected() } }
    private fun editable(tag: String) = node(tag).performScrollTo().fetchSemanticsNode().config[SemanticsProperties.EditableText].text
    private fun assertProgress(value: Float) {
        val progress = node("appearance-glass-intensity").performScrollTo().fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(value, progress.current, 0f)
        assertEquals(0f, progress.range.start, 0f)
        assertEquals(100f, progress.range.endInclusive, 0f)
    }
    private companion object {
        const val OLD_V3 = "3|violet|#A1B2C3|rounded|clear|80|rounded|compact|#246BD6|reduced"
        const val NEW_V4 = "4|taiga|#A1B2C3|rounded|clear|73|normal|comfortable|#B65C20|off|relief"
    }
}
