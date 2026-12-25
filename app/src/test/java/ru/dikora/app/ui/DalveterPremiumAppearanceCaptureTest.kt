package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.AppearanceScreen
import ru.dikora.app.ui.screens.dalveterReadyAppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Genuine native Compose frames of the production Appearance form using a synthetic confirmed
 * Pearl value and real palette/badge resolver. No app data, Preference writes, actual save,
 * network, map, personal data or stitched/mock images. Cancellation is tested, not a save. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterPremiumAppearanceCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val submissions = mutableListOf<AppearanceSettings>()
    private val current get() = dalveterReadyAppearanceSettings().toMap().getValue("pearl")

    @Test fun premiumGalleryHueAndPreviewLight() {
        render(false)
        node("appearance-ready-pearl").performScrollTo().assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("Жемчуг / Полночь").assertIsDisplayed()
        capture("redesign-appearance-premium-gallery-light")
        // Hue slider is the actual native production control; no keyboard input is required.
        node("appearance-hue").performScrollTo().assertIsEnabled().performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(210f)) }
        compose.onNodeWithTag("appearance-hue-draft-swatch", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Оттенок для выбора: 210°").assertIsDisplayed()
        compose.onNodeWithTag("appearance-hue-spectrum", useUnmergedTree = true).assertIsDisplayed()
        capture("redesign-appearance-premium-hue-light")

        choose("appearance-glass-CLEAR")
        node("appearance-glass-intensity").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(65f)) }
        choose("appearance-shape-ROUNDED")
        choose("appearance-density-COMPACT")
        choose("appearance-nav-accent-custom")
        node("appearance-nav-hex").performScrollTo().performTextReplacement("#168C85")
        choose("appearance-motion-REDUCED")
        node("appearance-badge-RELIEF").performScrollTo().assertIsSelected()
        // Explicit navigation-only jump clears focus; then naturally scroll back to the real
        // light preview. This is one actual viewport, not a composite of different positions.
        node("appearance-jump-to-save").performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("appearance-apply")).fetchSemanticsNodes().size == 1 }
        node("appearance-apply").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Светлая тема").performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        compose.onAllNodesWithText("Пример карточки").onFirst().assertIsDisplayed()
        compose.onAllNodesWithText("Значки главной").onFirst().assertIsDisplayed()
        compose.onAllNodesWithText("Навигация").onFirst().assertIsDisplayed()
        compose.onAllNodesWithText("Анимации: Меньше движения").onFirst().assertIsDisplayed()
        capture("redesign-appearance-premium-preview-light")
        compose.runOnIdle { assertTrue(submissions.isEmpty()) }
    }

    @Test fun premiumRecipesBadgeAndConfirmationDark() {
        render(true)
        // Scroll naturally to the later custom recipes from the base palette section;
        // this yields the actual lower gallery viewport, not an artificial gallery image.
        node("appearance-base-NEUTRAL").performScrollTo().assertIsDisplayed()
        node("appearance-ready-aurora").performScrollTo().assertIsDisplayed()
        node("appearance-ready-sunrise").performScrollTo().assertIsDisplayed()
        node("appearance-ready-aurora").assertIsDisplayed()
        node("appearance-ready-lake").assertIsDisplayed()
        capture("redesign-appearance-premium-recipes-dark")

        choose("appearance-ready-pearl")
        choose("appearance-pack-OUTLINE")
        node("appearance-glass-OFF").performScrollTo().assertIsDisplayed()
        node("appearance-badge-FLAT").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("appearance-badge-example-RELIEF-1", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        node("appearance-badge-FLAT").assertIsDisplayed()
        node("appearance-badge-RELIEF").assertIsDisplayed().assertIsSelected()
        for (style in AppearanceBadgeStyle.entries) for (index in 0..1) {
            compose.onNodeWithTag("appearance-badge-example-${style.name}-$index", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp).assertHasNoClickAction()
        }
        capture("redesign-appearance-premium-badges-dark")
        // Real editing and review. Deliberately do not confirm or save; cancel afterwards.
        node("appearance-hex").performScrollTo().performTextReplacement("#5F4BC8")
        choose("appearance-glass-CLEAR")
        node("appearance-glass-intensity").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(65f)) }
        choose("appearance-shape-NORMAL")
        choose("appearance-density-COMPACT")
        choose("appearance-nav-accent-custom")
        node("appearance-nav-hex").performScrollTo().performTextReplacement("#168C85")
        choose("appearance-motion-REDUCED")
        node("appearance-apply").performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        node("appearance-confirm").assertIsDisplayed().assertIsEnabled()
        val summary = listOf("Основа: Жемчужная основа", "Акцент: #5F4BC8", "Значки: Контурные", "Значки главной: Объёмные декоративные",
            "Стекло: Прозрачное стекло, 65%", "Карточки: Стандартные", "Плотность: Компактная",
            "Цвет навигации: #168C85", "Анимации: Меньше движения")
        summary.forEach { label ->
            compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("appearance-confirm-body"))).performScrollTo().assertIsDisplayed()
        }
        compose.onNode(hasText(summary.first()) and hasAnyAncestor(hasTestTag("appearance-confirm-body"))).performScrollTo().assertIsDisplayed()
        node("appearance-confirm").assertIsDisplayed(); node("appearance-cancel-confirm").assertIsDisplayed()
        capture("redesign-appearance-premium-confirm-dark")
        node("appearance-cancel-confirm").performTouchInput { click(center) }
        node("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle { assertTrue(submissions.isEmpty()) }
    }

    private fun render(dark: Boolean) {
        val config = compose.activity.resources.configuration
        assertEquals(390, config.screenWidthDp)
        assertEquals(844, config.screenHeightDp)
        assertEquals(1f, config.fontScale, 0f)
        assertEquals(listOf("pearl", "forest", "taiga", "marble", "wood", "aurora", "lake", "sunrise", "graphite", "violet"),
            dalveterReadyAppearanceSettings().map { it.first })
        assertEquals(AppearanceBasePalette.PEARL, current.basePalette)
        assertEquals(AppearanceBadgeStyle.RELIEF, current.badgeStyle)
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        compose.setContent {
            DikoraAppearanceTheme(dark, current) {
                AppearanceScreen(current = current, previewScheme = ::resolveDalveterAppearanceScheme,
                    onApply = { submissions.add(it) }, onBack = {})
            }
        }
        node("dalveter-appearance").assertIsDisplayed()
    }

    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun choose(tag: String) { node(tag).performScrollTo().assertIsEnabled().performTouchInput { click(center) }.assertIsSelected() }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            assertTrue("No paid, persisted or real save action", submissions.isEmpty())
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height == 844)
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
        val CAPTURE_NAMES = setOf("redesign-appearance-premium-gallery-light", "redesign-appearance-premium-hue-light",
            "redesign-appearance-premium-preview-light", "redesign-appearance-premium-recipes-dark",
            "redesign-appearance-premium-badges-dark", "redesign-appearance-premium-confirm-dark")
    }
}
