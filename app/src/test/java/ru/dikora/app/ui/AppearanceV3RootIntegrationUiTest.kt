package ru.dikora.app.ui

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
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

/** Actual app-root appearance route and confirmed local preference transaction in a synthetic
 * Robolectric guest. No real user data, network provider, map navigation, APK or physical-device
 * claim. Optional screenshots show control states/palette preview, not glass/refraction proof. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceV3RootIntegrationUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val defaults = AppearanceSettings()
    private val desired = AppearanceSettings(accentHex = "#246BD6", iconStyle = AppearanceIconStyle.ROUNDED,
        basePalette = AppearanceBasePalette.VIOLET, glassMode = AppearanceGlassMode.CLEAR, glassIntensity = 73,
        cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT,
        navigationAccentHex = "#B65C20", motion = AppearanceMotion.OFF)

    @Test fun v3DraftInvalidNavCancelConfirmedSaveReopenAndResetThroughRealRoot() = withLegacyGuest { fixture ->
        openFromHome()
        assertDefaultsSelected()
        node(APPLY).performScrollTo().assertIsNotEnabled()
        assertStored(fixture, defaults, LEGACY_RAW, 0)

        choose("appearance-base-VIOLET")
        choose("appearance-accent-ocean")
        choose("appearance-pack-ROUNDED")
        choose("appearance-glass-FROST")
        intensity().performScrollTo().assertIsEnabled()
        choose("appearance-glass-CLEAR")
        setIntensity(73f)
        optionalCapture("redesign-appearance-v3-glass-draft-light", 390)
        choose("appearance-shape-ROUNDED")
        choose("appearance-density-COMPACT")
        choose("appearance-nav-accent-custom")
        navField().performScrollTo().assertIsDisplayed().performTextReplacement("not-hex")
        compose.onNodeWithText("Цвет введён неверно", substring = true).performScrollTo().assertIsDisplayed()
        node(APPLY).performScrollTo().assertIsNotEnabled()
        assertStored(fixture, defaults, LEGACY_RAW, 0)
        // UI canonicalizes valid lowercase hex only after validation on explicit submission.
        navField().performScrollTo().performTextReplacement("b65c20")
        choose("appearance-motion-REDUCED")
        choose("appearance-motion-OFF")
        optionalCapture("redesign-appearance-v3-motion-draft-light", 390)
        for (label in listOf("Светлая тема", "Тёмная тема")) {
            compose.onNodeWithText(label).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        }
        compose.onNodeWithText("Светлая тема").performScrollTo().assertIsDisplayed()
        optionalCapture("redesign-appearance-v3-palette-preview-light", 390)
        assertStored(fixture, defaults, LEGACY_RAW, 0)

        openConfirmation()
        assertSummary()
        assertStored(fixture, defaults, LEGACY_RAW, 0)
        cancelConfirmation()
        assertStored(fixture, defaults, LEGACY_RAW, 0)
        assertDesiredSelected(expectedHex = "b65c20")
        openConfirmation()
        confirmAndAwait(fixture, desired, DESIRED_RAW, 1)

        backToProfile()
        openAppearanceFromProfile()
        assertDesiredSelected(expectedHex = "#B65C20")
        node(APPLY).performScrollTo().assertIsNotEnabled()
        // The reopened state is genuine confirmed storage, not a local dialog preview.
        assertStored(fixture, desired, DESIRED_RAW, 1)
        intensity().performScrollTo().assertIsDisplayed()
        optionalCapture("redesign-appearance-v3-reopened-light", 390)

        node(RESET).performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        assertDefaultsSelected()
        assertStored(fixture, desired, DESIRED_RAW, 1)
        openConfirmation()
        cancelConfirmation()
        assertStored(fixture, desired, DESIRED_RAW, 1)
        // Leaving without saving must discard the reset draft, including every extra v3 field.
        backToProfile()
        openAppearanceFromProfile()
        assertDesiredSelected(expectedHex = "#B65C20")
        node(APPLY).performScrollTo().assertIsNotEnabled()
        assertStored(fixture, desired, DESIRED_RAW, 1)

        node(RESET).performScrollTo().performTouchInput { click(center) }
        assertDefaultsSelected()
        openConfirmation()
        confirmAndAwait(fixture, defaults, DEFAULT_V3_RAW, 2)
        backToProfile()
        openAppearanceFromProfile()
        assertDefaultsSelected()
        node(APPLY).performScrollTo().assertIsNotEnabled()
        assertStored(fixture, defaults, DEFAULT_V3_RAW, 2)
        backToProfile()
    }

    @Test
    @Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h640dp-mdpi", fontScale = 2f)
    fun v3CompactGlassSliderHasReal48dpBoundsAndConfirmationScrollsWithoutSaving() = withLegacyGuest { fixture ->
        val config = compose.activity.resources.configuration
        assertEquals(320, config.screenWidthDp)
        assertEquals(2f, config.fontScale, 0f)
        openFromHome()
        val slider = intensity()
        slider.performScrollTo().assertIsNotEnabled()
        assertProgress(50f)
        choose("appearance-glass-FROST", compact = true)
        slider.performScrollTo().assertIsEnabled()
        assertCompactTarget(slider, "glass-intensity")
        slider.assert(hasContentDescription("Интенсивность стекла"))
        // Two real touches near opposite vertical edges of the actual measured slider.
        slider.performTouchInput { click(Offset(width * 0.25f, 4.dp.toPx())) }
        val top = progress().current
        assertTrue("Glass intensity ignored top-edge touch: $top", top in 10f..40f)
        slider.performTouchInput { click(Offset(width * 0.75f, height - 4.dp.toPx())) }
        val bottom = progress().current
        assertTrue("Glass intensity ignored bottom-edge touch: $bottom", bottom in 60f..90f)
        assertTrue("The two touches must move the actual adjustable value", bottom > top)
        setIntensity(0f)
        setIntensity(100f)
        choose("appearance-glass-OFF", compact = true)
        slider.performScrollTo().assertIsNotEnabled()
        assertProgress(100f)
        slider.performTouchInput { click(Offset(width * 0.25f, 4.dp.toPx())) }
        assertProgress(100f)
        choose("appearance-glass-CLEAR", compact = true)
        slider.performScrollTo().assertIsEnabled()
        assertCompactTarget(slider, "glass-intensity-reenabled")
        assertProgress(100f)
        optionalCapture("redesign-appearance-v3-compact-slider-light", 320)
        choose("appearance-shape-ROUNDED", compact = true)
        choose("appearance-density-COMPACT", compact = true)
        choose("appearance-nav-accent-custom", compact = true)
        navField().performScrollTo().assertIsDisplayed().performTextReplacement("#B65C20")
        choose("appearance-motion-REDUCED", compact = true)
        assertStored(fixture, defaults, LEGACY_RAW, 0)
        val apply = node(APPLY).performScrollTo().assertIsEnabled()
        assertCompactTarget(apply, "apply")
        apply.performTouchInput { click(center) }
        val body = node(CONFIRM_BODY).assert(hasScrollAction())
        confirmText("Стекло: Прозрачное стекло, 100%").performScrollTo().assertIsDisplayed()
        confirmText("Плотность: Компактная").performScrollTo().assertIsDisplayed()
        confirmText("Анимации: Меньше движения").performScrollTo().assertIsDisplayed()
        val explanation = confirmText(
            "Изменятся только оформление и набор значков интерфейса. Данные и содержимое карты останутся без изменений."
        ).performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        explanation.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action -> assertTrue(action(layouts)) }
        val layout = layouts.single()
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        assertFalse("Expanded confirmation clips text at 200%", layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines || (0 until layout.lineCount).any(layout::isLineEllipsized))
        body.assert(hasScrollAction())
        assertCompactTarget(node(CONFIRM), "confirm")
        assertCompactTarget(node(CANCEL), "cancel")
        cancelConfirmation()
        assertStored(fixture, defaults, LEGACY_RAW, 0)
        backToProfile()
        openAppearanceFromProfile()
        assertDefaultsSelected()
        node(APPLY).performScrollTo().assertIsNotEnabled()
        assertStored(fixture, defaults, LEGACY_RAW, 0)
        backToProfile()
    }

    private data class Fixture(val context: Context, val prefs: SharedPreferences, val key: String,
        val changes: CopyOnWriteArrayList<String?>)

    private fun withLegacyGuest(test: (Fixture) -> Unit) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val oldWelcome = store.hasCompletedWelcome
        val oldDark = store.isDarkTheme
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val changes = CopyOnWriteArrayList<String?>()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey -> changes.add(changedKey) }
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(false))
            // Deliberately seed the previously shipped document version. Reading must not migrate it.
            assertTrue(prefs.edit().putString(key, LEGACY_RAW).commit())
            assertEquals(defaults, AppearancePreferences.read(context))
            assertEquals(LEGACY_RAW, prefs.getString(key, null))
            prefs.registerOnSharedPreferenceChangeListener(listener)
            compose.setContent { DikoraApp() }
            test(Fixture(context, prefs, key, changes))
        } finally {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            // Restore the exact previous raw fixture state, including absent/legacy values.
            val editor = prefs.edit()
            if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
            assertTrue(editor.commit())
            assertEquals(oldRaw, prefs.getString(key, null))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(oldDark))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(oldWelcome))
        }
    }

    private val more: SemanticsMatcher
        get() = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            (hasText("Ещё") or hasContentDescription("Ещё")) and
            hasAnySibling(hasText("Главная") or hasContentDescription("Главная"))

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun openFromHome() {
        await(more).assertIsDisplayed().performTouchInput { click(center) }
        val hub = hasTestTag("dalveter-hub-more")
        val profile = hasText("Личный профиль") and hasClickAction() and hasAnyAncestor(hub)
        await(hub).performScrollToNode(profile)
        await(profile).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        openAppearanceFromProfile()
    }
    private fun openAppearanceFromProfile() {
        await(hasText("Оформление") and hasClickAction()).performScrollTo().assertIsDisplayed().assertIsEnabled()
            .performTouchInput { click(center) }
        await(hasTestTag(ROOT)).assertExists()
        compose.onNode(more).assertDoesNotExist()
    }
    private fun backToProfile() {
        await(hasTestTag(BACK)).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        await(more).assertIsSelected()
        node(ROOT).assertDoesNotExist()
    }

    private fun choose(tag: String, compact: Boolean = false) {
        val choice = node(tag).performScrollTo().assertIsDisplayed().assertIsEnabled()
        if (compact) assertCompactTarget(choice, tag)
        choice.assertHasClickAction().performTouchInput { click(center) }.assertIsSelected()
    }
    private fun selected(vararg tags: String) { tags.forEach { node(it).performScrollTo().assertIsDisplayed().assertIsSelected() } }
    private fun navField() = node("appearance-nav-hex")
    private fun intensity() = node("appearance-glass-intensity")
    private fun progress() = intensity().fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
    private fun assertProgress(value: Float) {
        val actual = progress()
        assertEquals(0f, actual.range.start, 0f)
        assertEquals(100f, actual.range.endInclusive, 0f)
        assertEquals(value, actual.current, 0f)
        intensity().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "${value.toInt()}%"))
    }
    private fun setIntensity(value: Float) {
        intensity().performScrollTo().assertIsEnabled().performSemanticsAction(SemanticsActions.SetProgress) { action ->
            assertTrue(action(value))
        }
        assertProgress(value)
    }
    private fun assertDefaultsSelected() {
        selected("appearance-base-NEUTRAL", "appearance-accent-default", "appearance-pack-OUTLINE",
            "appearance-glass-OFF", "appearance-shape-NORMAL", "appearance-density-COMFORTABLE",
            "appearance-nav-accent-inherit", "appearance-motion-SYSTEM")
        intensity().performScrollTo().assertIsNotEnabled()
        assertProgress(50f)
        navField().assertDoesNotExist()
    }
    private fun assertDesiredSelected(expectedHex: String) {
        selected("appearance-base-VIOLET", "appearance-accent-ocean", "appearance-pack-ROUNDED",
            "appearance-glass-CLEAR", "appearance-shape-ROUNDED", "appearance-density-COMPACT",
            "appearance-nav-accent-custom", "appearance-motion-OFF")
        intensity().performScrollTo().assertIsEnabled()
        assertProgress(73f)
        val hex = navField().performScrollTo().assertIsDisplayed().fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        assertEquals(expectedHex, hex)
    }

    private fun openConfirmation() {
        node(APPLY).performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        await(hasTestTag(CONFIRM)).assertIsDisplayed()
    }
    private fun cancelConfirmation() {
        await(hasTestTag(CANCEL)).assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        node(CONFIRM).assertDoesNotExist()
    }
    // The sample previews can now repeat summary text, including the motion label.
    // Match the actual dialog body, never a hidden or background preview.
    private fun confirmText(label: String) = compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(CONFIRM_BODY)))
    private fun assertSummary() {
        node(CONFIRM_BODY).assert(hasScrollAction())
        listOf("Стекло: Прозрачное стекло, 73%", "Карточки: Более округлые", "Плотность: Компактная",
            "Цвет навигации: #B65C20", "Анимации: Без анимаций").forEach { label ->
            confirmText(label).performScrollTo().assertIsDisplayed()
        }
    }
    private fun confirmAndAwait(fixture: Fixture, expected: AppearanceSettings, raw: String, count: Int) {
        await(hasTestTag(CONFIRM)).assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        val enabledBack = hasTestTag(BACK) and isEnabled()
        val disabledApply = hasTestTag(APPLY) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled)
        compose.waitUntil(20_000) {
            AppearancePreferences.read(fixture.context) == expected && fixture.prefs.getString(fixture.key, null) == raw &&
                compose.onAllNodes(enabledBack).fetchSemanticsNodes().size == 1 &&
                compose.onAllNodes(disabledApply).fetchSemanticsNodes().size == 1 &&
                fixture.changes.toList() == List(count) { fixture.key }
        }
        assertStored(fixture, expected, raw, count)
        node(CONFIRM).assertDoesNotExist()
    }
    private fun assertStored(fixture: Fixture, expected: AppearanceSettings, raw: String, count: Int) {
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(expected, AppearancePreferences.read(fixture.context))
            assertEquals(raw, fixture.prefs.getString(fixture.key, null))
            assertEquals(List(count) { fixture.key }, fixture.changes.toList())
        }
    }

    private fun assertCompactTarget(target: SemanticsNodeInteraction, label: String) {
        val node = target.fetchSemanticsNode()
        val density = node.layoutInfo.density
        val visible = target.getBoundsInRoot()
        val full = target.getUnclippedBoundsInRoot()
        val visibleWidth = visible.right - visible.left
        val visibleHeight = visible.bottom - visible.top
        val fullWidth = full.right - full.left
        val fullHeight = full.bottom - full.top
        val touchHeight = with(density) { node.touchBoundsInRoot.height.toDp() }
        val touchWidth = with(density) { node.touchBoundsInRoot.width.toDp() }
        assertEquals("$label font scale", 2f, density.fontScale, 0f)
        target.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertTrue("$label full measured target <48dp", fullWidth >= 48.dp && fullHeight >= 48.dp)
        assertTrue("$label visible target <48dp", visibleWidth >= 48.dp && visibleHeight >= 48.dp)
        assertTrue("$label touch target <48dp", touchWidth >= 48.dp && touchHeight >= 48.dp)
    }

    private fun optionalCapture(name: String, width: Int) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == width && view.height > 0 && view.resources.displayMetrics.densityDpi == 160)
            val target = File(directory, "$name.png")
            check(!target.exists())
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                target.outputStream().use { check(frame.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { frame.recycle() }
        }
    }

    private companion object {
        const val ROOT = "dalveter-appearance"
        const val BACK = "appearance-back"
        const val APPLY = "appearance-apply"
        const val RESET = "appearance-reset"
        const val CONFIRM = "appearance-confirm"
        const val CANCEL = "appearance-cancel-confirm"
        const val CONFIRM_BODY = "appearance-confirm-body"
        const val LEGACY_RAW = "2|neutral|default|outline"
        const val DESIRED_RAW = "3|violet|#246BD6|rounded|clear|73|rounded|compact|#B65C20|off"
        const val DEFAULT_V3_RAW = "3|neutral|default|outline|off|50|normal|comfortable|inherit|system"
        val CAPTURE_NAMES = setOf("redesign-appearance-v3-glass-draft-light", "redesign-appearance-v3-motion-draft-light",
            "redesign-appearance-v3-palette-preview-light", "redesign-appearance-v3-reopened-light",
            "redesign-appearance-v3-compact-slider-light")
    }
}
