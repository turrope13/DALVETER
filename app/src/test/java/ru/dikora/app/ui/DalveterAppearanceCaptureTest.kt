package ru.dikora.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import org.junit.Assert.assertEquals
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
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings

/**
 * Actual app-root Compose rendering on a synthetic 390x844 mdpi Robolectric host.
 * No map is opened; no private data, device or network-dependent capture is used.
 * Semantic navigation is appropriate for visual evidence, not physical touch acceptance.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterAppearanceCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun lightAppearanceAndConfirmedVioletHome() = captureAppearance(dark = false, applyHome = true)

    @Test fun darkAppearancePreviewWithoutSaving() = captureAppearance(dark = true, applyHome = false)

    private fun captureAppearance(dark: Boolean, applyHome: Boolean) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val oldWelcome = store.hasCompletedWelcome
        val oldDark = store.isDarkTheme
        val oldAppearance = AppearancePreferences.read(context)
        val defaults = AppearanceSettings()
        val desired = AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET, iconStyle = AppearanceIconStyle.ROUNDED)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val defaultRaw = "3|neutral|default|outline|off|50|normal|comfortable|inherit|system"
        val desiredRaw = "3|violet|default|rounded|off|50|normal|comfortable|inherit|system"
        val suffix = if (dark) "dark" else "light"
        try {
            // Deterministic isolated synthetic guest; no welcome/profile user content is copied.
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, defaults))
            assertEquals(defaultRaw, prefs.getString(key, null))
            // Match MainActivity window presentation before composing the actual root.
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

            val home = bottomTab("Главная")
            await(home).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertEquals(dark, store.isDarkTheme)
            }
            val more = bottomTab("Ещё")
            await(more).assertIsDisplayed().performClick()
            val moreHub = hasTestTag("dalveter-hub-more")
            val profile = hasText("Личный профиль") and hasClickAction() and hasAnyAncestor(moreHub)
            await(moreHub).performScrollToNode(profile)
            await(profile).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
            await(hasText("Оформление") and hasClickAction()).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()

            val appearance = hasTestTag("dalveter-appearance")
            val back = hasTestTag("appearance-back")
            val baseNeutral = hasTestTag("appearance-base-NEUTRAL")
            val baseViolet = hasTestTag("appearance-base-VIOLET")
            val packOutline = hasTestTag("appearance-pack-OUTLINE")
            val packRounded = hasTestTag("appearance-pack-ROUNDED")
            val apply = hasTestTag("appearance-apply")
            await(appearance).assertExists()
            compose.onNode(more).assertDoesNotExist()
            compose.onNode(back).performScrollTo().assertIsEnabled().assertIsDisplayed()
            compose.onNode(baseNeutral).performScrollTo().assertIsSelected().assertIsDisplayed()
            // Ten genuine ready styles now precede the base palette selector.
            // Verify that selector at its real position, then capture the actual top.
            compose.onNode(back).performScrollTo().assertIsEnabled().assertIsDisplayed()
            compose.onNodeWithText("Готовые стили").assertIsDisplayed()
            compose.onNodeWithText("Оформление").assertIsDisplayed()
            compose.onNode(apply).assertIsNotEnabled()
            capture("redesign-appearance-top-$suffix")

            // Inspect the genuinely rendered icon alternatives without committing the choice.
            compose.onNode(packRounded).performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
            compose.onNode(packOutline).assertIsNotSelected().assertIsDisplayed()
            capture("redesign-appearance-icons-$suffix")

            // The chosen violet base and rounded pack are real UI draft state, not applied yet.
            compose.onNode(baseViolet).performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
            compose.onNodeWithText("Это образец внешнего вида; элементы предпросмотра не открывают разделы.")
                .performScrollTo().assertIsDisplayed()
            listOf("Светлая тема", "Тёмная тема").forEach { label ->
                compose.onNodeWithText(label).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            }
            // These are now two vertically stacked full preview cards with real Home
            // badge and navigation examples. A 390x844 first viewport cannot show
            // both complete cards after scrolling to the disclaimer. Verify both at
            // their own positions, then align this capture's actual light/dark card.
            val previewIndex = if (dark) 1 else 0
            val previewTitle = if (dark) "Тёмная тема" else "Светлая тема"
            compose.onNodeWithText(previewTitle).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            // Scroll only to this card's lower navigation anchor, then prove its top and
            // all named examples share the resulting real viewport without further scrolling.
            val navigationExamples = compose.onAllNodesWithText("Навигация")
            navigationExamples.assertCountEquals(2)
            navigationExamples[previewIndex].performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            compose.onNodeWithText(previewTitle).assertIsDisplayed().assertHasNoClickAction()
            for (label in listOf("Пример карточки", "Подпись и локальные данные", "Значки главной", "Навигация")) {
                val examples = compose.onAllNodesWithText(label)
                examples.assertCountEquals(2)
                examples[previewIndex].assertIsDisplayed().assertHasNoClickAction()
            }
            compose.runOnIdle {
                assertEquals(defaults, AppearancePreferences.read(context))
                assertEquals(defaultRaw, prefs.getString(key, null))
            }
            capture("redesign-appearance-preview-$suffix")

            if (applyHome) {
                // Capture an actually applied theme only after exact confirmed readback and UI settlement.
                compose.onNode(apply).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
                await(hasTestTag("appearance-confirm")).assertIsDisplayed().performClick()
                compose.waitUntil(20_000) {
                    AppearancePreferences.read(context) == desired &&
                        prefs.getString(key, null) == desiredRaw &&
                        compose.onAllNodes(back and isEnabled()).fetchSemanticsNodes().size == 1 &&
                        compose.onAllNodes(apply and SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
                            .fetchSemanticsNodes().size == 1
                }
                compose.onNode(back).performScrollTo().assertIsEnabled().assertIsDisplayed().performClick()
                await(more).assertIsSelected()
                await(home).assertIsDisplayed().performClick()
                await(home).assertIsSelected()
                compose.waitUntil(20_000) {
                    compose.onAllNodesWithTag("home-journal-CREATE").fetchSemanticsNodes().size == 1 &&
                        compose.onAllNodesWithTag("home-block-weather").fetchSemanticsNodes().size == 1 &&
                        compose.onAllNodesWithText("Нет сохранённых данных").fetchSemanticsNodes().isNotEmpty() &&
                        compose.onAllNodesWithTag("home-cta-outing").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithTag("home-cta-outing").assertIsEnabled()
                assertEquals(desired, AppearancePreferences.read(context))
                capture("redesign-home-violet-rounded-light")
            } else {
                // Closing this draft must not persist the previewed theme.
                compose.onNode(back).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
                await(more).assertIsSelected()
                assertEquals(defaults, AppearancePreferences.read(context))
                assertEquals(defaultRaw, prefs.getString(key, null))
            }
        } finally {
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, oldAppearance))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(oldDark))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(oldWelcome))
        }
    }

    private fun bottomTab(label: String): SemanticsMatcher {
        val sibling = if (label == "Ещё") "Главная" else "Ещё"
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        return role and (hasText(label) or hasContentDescription(label)) and
            hasAnySibling(hasText(sibling) or hasContentDescription(sibling))
    }

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            // Do not resize or pretend to have physical device dimensions.
            check(view.width == 390 && view.height in 750..900) { "Unexpected capture host dimensions" }
            val target = File(directory, "$name.png")
            check(!target.exists()) { "Duplicate capture: $name" }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                target.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        val CAPTURE_NAMES = setOf(
            "redesign-appearance-top-light",
            "redesign-appearance-icons-light",
            "redesign-appearance-preview-light",
            "redesign-appearance-top-dark",
            "redesign-appearance-icons-dark",
            "redesign-appearance-preview-dark",
            "redesign-home-violet-rounded-light",
        )
    }
}
