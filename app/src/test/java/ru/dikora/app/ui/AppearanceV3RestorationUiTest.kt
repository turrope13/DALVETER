package ru.dikora.app.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
import ru.dikora.app.data.appearance.*

/** Actual root composition saved-state restore, not an Android process-death claim. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceV3RestorationUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val restored = StateRestorationTester(compose)
    private val old = AppearanceSettings("#A1B2C3", AppearanceIconStyle.ROUNDED, AppearanceBasePalette.VIOLET)
    private val desired = old.copy(glassMode = AppearanceGlassMode.FROST, glassIntensity = 37,
        cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT,
        navigationAccentHex = "#B65C20", motion = AppearanceMotion.REDUCED)

    @Test fun nonDefaultV2ReadOnlyDraftAndConfirmedV3SurviveSavedStateRestoration() {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val oldWelcome = store.hasCompletedWelcome
        val oldDark = store.isDarkTheme
        val changes = CopyOnWriteArrayList<String?>()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed -> changes.add(changed) }
        // The focused debug suite intentionally uses the acceptance-pilot ID.
        // This scenario never opens Weather or grants a city refresh; a missing
        // home region also excludes a named city, and map consent stays false.
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        assertNull(store.homeRegionId)
        assertFalse(mapNetwork.getBoolean("enabled", false))
        fun assertStored(value: AppearanceSettings, raw: String, count: Int) {
            compose.waitForIdle()
            // Exact explicit pilot refresh action must never be exposed here.
            compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
            compose.runOnIdle {
                assertEquals(value, AppearancePreferences.read(context))
                assertEquals(raw, prefs.getString(key, null))
                assertEquals(List(count) { key }, changes.toList())
                assertNull(store.homeRegionId)
                assertFalse(mapNetwork.getBoolean("enabled", false))
            }
        }
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(false))
            assertTrue(prefs.edit().putString(key, V2).commit())
            prefs.registerOnSharedPreferenceChangeListener(listener)
            restored.setContent { DikoraApp() }
            openAppearance()
            assertLegacySelections()
            selected("appearance-glass-OFF", "appearance-shape-NORMAL", "appearance-density-COMFORTABLE",
                "appearance-nav-accent-inherit", "appearance-motion-SYSTEM")
            node("appearance-glass-intensity").performScrollTo().assertIsNotEnabled()
            assertProgress(50f)
            node("appearance-apply").performScrollTo().assertIsNotEnabled()
            assertStored(old, V2, 0)

            choose("appearance-glass-FROST")
            node("appearance-glass-intensity").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { action -> assertTrue(action(37f)) }
            choose("appearance-shape-ROUNDED")
            choose("appearance-density-COMPACT")
            choose("appearance-nav-accent-custom")
            node("appearance-nav-hex").performScrollTo().performTextReplacement("not-hex")
            choose("appearance-motion-REDUCED")
            node("appearance-apply").performScrollTo().assertIsNotEnabled()
            assertStored(old, V2, 0)
            restored.emulateSavedInstanceStateRestore()
            await(hasTestTag("dalveter-appearance")).assertExists()
            assertLegacySelections()
            assertExpandedSelections(expectedNav = "not-hex")
            node("appearance-apply").performScrollTo().assertIsNotEnabled()
            assertStored(old, V2, 0)

            node("appearance-nav-hex").performScrollTo().performTextReplacement("b65c20")
            node("appearance-apply").performScrollTo().assertIsEnabled().performClick()
            await(hasTestTag("appearance-confirm")).assertIsDisplayed()
            // A restored pending confirmation is still a draft, never an implicit save.
            restored.emulateSavedInstanceStateRestore()
            await(hasTestTag("appearance-confirm")).assertIsDisplayed()
            assertStored(old, V2, 0)
            // Verify the exact restored confirmation, not a stale preview or stale callback.
            val confirmBody = hasTestTag("appearance-confirm-body")
            listOf("Основа: Фиолетовый DALVETER", "Акцент: #A1B2C3", "Значки: Скруглённые",
                "Стекло: Матовое стекло, 37%", "Карточки: Более округлые", "Плотность: Компактная",
                "Цвет навигации: #B65C20", "Анимации: Меньше движения").forEach { label ->
                compose.onNode(hasText(label) and hasAnyAncestor(confirmBody)).performScrollTo().assertIsDisplayed()
            }
            assertStored(old, V2, 0)
            // Match the previously passing real-root integration's physical confirmation touch.
            node("appearance-confirm").assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
            val backReady = hasTestTag("appearance-back") and isEnabled()
            val applyDisabled = hasTestTag("appearance-apply") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled)
            var diagnostic = "RESTORE_DIAG rawMatch=0 decodedMatch=0 keyEvents=0 keyMatch=0 backReady=0 applyDisabled=0 confirmCount=0"
            try {
                compose.waitUntil(20_000) {
                    // Read every field even when an earlier condition fails. The marker contains
                    // only booleans and bounded counts, never preference values or other data.
                    val rawMatch = prefs.getString(key, null) == V3
                    val decodedMatch = AppearancePreferences.read(context) == desired
                    val events = changes.toList()
                    val keyMatch = events == listOf(key)
                    val backCount = compose.onAllNodes(backReady).fetchSemanticsNodes().size
                    val applyCount = compose.onAllNodes(applyDisabled).fetchSemanticsNodes().size
                    val confirmCount = compose.onAllNodes(hasTestTag("appearance-confirm")).fetchSemanticsNodes().size
                    fun bit(value: Boolean) = if (value) 1 else 0
                    diagnostic = "RESTORE_DIAG rawMatch=${bit(rawMatch)} decodedMatch=${bit(decodedMatch)} " +
                        "keyEvents=${events.size.coerceAtMost(99)} keyMatch=${bit(keyMatch)} " +
                        "backReady=${backCount.coerceAtMost(99)} applyDisabled=${applyCount.coerceAtMost(99)} " +
                        "confirmCount=${confirmCount.coerceAtMost(99)}"
                    rawMatch && decodedMatch && keyMatch && backCount == 1 && applyCount == 1 && confirmCount == 0
                }
            } catch (timeout: ComposeTimeoutException) {
                throw AssertionError(diagnostic).apply { initCause(timeout) }
            }
            assertStored(desired, V3, 1)
            node("appearance-confirm").assertDoesNotExist()
            restored.emulateSavedInstanceStateRestore()
            await(hasTestTag("dalveter-appearance")).assertExists()
            node("appearance-confirm").assertDoesNotExist()
            assertLegacySelections()
            assertExpandedSelections(expectedNav = "#B65C20")
            node("appearance-apply").performScrollTo().assertIsNotEnabled()
            assertStored(desired, V3, 1)
            // Independently leave and reopen through the real profile route; this must read the
            // same confirmed current value with no additional preference change.
            node("appearance-back").performScrollTo().assertIsDisplayed().assertIsEnabled()
                .performTouchInput { click(center) }
            node("dalveter-appearance").assertDoesNotExist()
            await(hasText("Оформление") and hasClickAction()).performScrollTo().assertIsDisplayed().assertIsEnabled()
                .performTouchInput { click(center) }
            await(hasTestTag("dalveter-appearance")).assertExists()
            assertLegacySelections()
            assertExpandedSelections(expectedNav = "#B65C20")
            node("appearance-apply").performScrollTo().assertIsNotEnabled()
            assertStored(desired, V3, 1)
        } finally {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            val editor = prefs.edit()
            if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
            assertTrue(editor.commit())
            assertEquals(oldRaw, prefs.getString(key, null))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(oldDark))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(oldWelcome))
        }
    }

    private fun openAppearance() {
        val more = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            (hasText("Ещё") or hasContentDescription("Ещё")) and
            hasAnySibling(hasText("Главная") or hasContentDescription("Главная"))
        await(more).assertIsDisplayed().performClick()
        val hub = hasTestTag("dalveter-hub-more")
        val profile = hasText("Личный профиль") and hasClickAction() and hasAnyAncestor(hub)
        await(hub).performScrollToNode(profile)
        await(profile).performScrollTo().assertIsEnabled().performClick()
        await(hasText("Оформление") and hasClickAction()).performScrollTo().assertIsEnabled().performClick()
        await(hasTestTag("dalveter-appearance")).assertExists()
    }
    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun choose(tag: String) { node(tag).performScrollTo().assertIsEnabled().performClick().assertIsSelected() }
    private fun selected(vararg tags: String) { tags.forEach { node(it).performScrollTo().assertIsSelected() } }
    private fun editable(tag: String): String = node(tag).performScrollTo().fetchSemanticsNode().config[SemanticsProperties.EditableText].text
    private fun assertLegacySelections() {
        selected("appearance-base-VIOLET", "appearance-pack-ROUNDED")
        node("appearance-accent-default").performScrollTo().assertIsNotSelected()
        assertEquals("#A1B2C3", editable("appearance-hex"))
    }
    private fun assertExpandedSelections(expectedNav: String) {
        selected("appearance-glass-FROST", "appearance-shape-ROUNDED", "appearance-density-COMPACT",
            "appearance-nav-accent-custom", "appearance-motion-REDUCED")
        assertProgress(37f)
        assertEquals(expectedNav, editable("appearance-nav-hex"))
    }
    private fun assertProgress(value: Float) {
        val progress = node("appearance-glass-intensity").performScrollTo().fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(value, progress.current, 0f)
        assertEquals(0f, progress.range.start, 0f)
        assertEquals(100f, progress.range.endInclusive, 0f)
    }
    private companion object {
        const val V2 = "2|violet|#A1B2C3|rounded"
        const val V3 = "3|violet|#A1B2C3|rounded|frost|37|rounded|compact|#B65C20|reduced"
    }
}
