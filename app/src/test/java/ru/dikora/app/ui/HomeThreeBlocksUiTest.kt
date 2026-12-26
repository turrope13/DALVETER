package ru.dikora.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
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
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings

/** Actual Compose semantics and touch routing; not a physical device/TalkBack certification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w840dp-h1200dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeThreeBlocksUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val home = hasTestTag("home-journal-CREATE")
    private val blocks = listOf("weather" to "Погода", "outing" to "Выезд", "community" to "Сообщество")
    private fun block(key: String) = hasTestTag("home-block-$key")
    private fun cta(key: String) = hasTestTag("home-cta-$key") and hasClickAction()

    @Test fun defaultHomeHasExactlyThreeNamedBlocksInOrder() = guest(legacyGeometry = true) {
        val knownBlocks = SemanticsMatcher("Home block") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("home-block-") == true
        }
        // On this tablet-sized host the three cards share a single initial viewport.
        // Fail if they are missing, duplicated, reordered, or no longer independently actionable.
        compose.onAllNodes(knownBlocks, useUnmergedTree = true).assertCountEquals(3)
        val boxes = blocks.map { (key, title) ->
            val card = compose.onNode(block(key), useUnmergedTree = true).assertIsDisplayed()
            compose.onNode(hasText(title) and hasAnyAncestor(block(key)), useUnmergedTree = true).assertIsDisplayed()
            compose.onNode(cta(key)).assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
            card.fetchSemanticsNode().boundsInRoot
        }
        assertTrue("Three blocks must have ordered, non-overlapping bounds: $boxes",
            boxes.zipWithNext().all { (a, b) ->
                a.top < b.top && a.bottom <= b.top
            })
        compose.onNode(cta("outing") and hasText("Начать выезд")).assertExists()
        compose.onNodeWithTag("home-detailed-overview").assertDoesNotExist()
        listOf("home-primary-map", "home-primary-weather", "home-primary-field", "home-primary-offline", "home-all-tools")
            .forEach { compose.onNodeWithTag(it).assertDoesNotExist() }
    }

    @Test
    @Config(qualifiers = "ru-rRU-w320dp-h760dp-mdpi", fontScale = 2f)
    fun weatherActionAndBackWorkWithDoubleFont() = guest(expectedFontScale = 2f, expectedWidth = 320) {
        open("weather")
        // The weather tab is the real weather module, not a mock Home dialog.
        waitFor(hasText("Почасовая") and hasClickAction()).assertExists()
        leaveAndAssertHome()
    }

    @Test
    @Config(qualifiers = "ru-rRU-w320dp-h760dp-mdpi", fontScale = 2f)
    fun outingPrimaryActionOpensActualCreationWithoutSaving() = guest(expectedFontScale = 2f, expectedWidth = 320) {
        open("outing", expectedText = "Начать выезд")
        val field = hasText("Название выезда *") and hasSetTextAction()
        waitFor(field).assertExists()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(15_000) { compose.onAllNodes(field).fetchSemanticsNodes().isEmpty() }
        leaveAndAssertHome()
    }

    @Test
    @Config(qualifiers = "ru-rRU-w320dp-h760dp-mdpi", fontScale = 2f)
    fun communityActionOpensLocalCommunityAndBack() = guest(expectedFontScale = 2f, expectedWidth = 320) {
        open("community")
        waitFor(hasText("Локальная подготовка · сетевые функции не подключены")).assertExists()
        leaveAndAssertHome()
    }

    private fun guest(expectedFontScale: Float = 1f, expectedWidth: Int = 840, legacyGeometry: Boolean = false, test: () -> Unit) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val old = store.hasCompletedWelcome
        val ap = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE)
        val ak = AppearancePreferences.DOCUMENT_KEY
        val beforeAppearance = ap.all.toMap()
        check(!beforeAppearance.containsKey(ak) || beforeAppearance[ak] is String)
        val selected = AppearanceSettings()
        assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
        try {
            if (legacyGeometry) {
                assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, selected))
                assertEquals(selected, AppearancePreferences.read(context))
            }
            var androidFont = 0f
            var composeFont = 0f
            var measuredWidth = 0
            compose.setContent {
                val configuration = LocalConfiguration.current
                val density = LocalDensity.current
                SideEffect {
                    androidFont = configuration.fontScale
                    composeFont = density.fontScale
                    measuredWidth = configuration.screenWidthDp
                }
                DikoraApp()
            }
            waitFor(home).assertIsDisplayed()
            compose.runOnIdle {
                assertEquals(expectedWidth, measuredWidth)
                assertEquals(expectedFontScale, androidFont, 0f)
                assertEquals(expectedFontScale, composeFont, 0f)
            }
            test()
        } finally {
            store.hasCompletedWelcome = old
            if (legacyGeometry) {
                val restoreAppearance = ap.edit()
                if (beforeAppearance.containsKey(ak)) restoreAppearance.putString(ak, beforeAppearance[ak] as String)
                else restoreAppearance.remove(ak)
                assertTrue(restoreAppearance.commit())
                assertEquals(beforeAppearance, ap.all.toMap())
            }
        }
    }

    private fun open(key: String, expectedText: String? = null) {
        val matcher = cta(key).let { if (expectedText == null) it else it and hasText(expectedText) }
        compose.onNode(home).performScrollToNode(matcher)
        compose.onNode(matcher).performScrollTo().assertIsDisplayed().assertIsEnabled()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput { click() }
    }

    private fun leaveAndAssertHome() {
        // If a primary action already returned to Home when its dialog was dismissed,
        // never dispatch an additional Back that could finish the host activity.
        if (compose.onAllNodes(home).fetchSemanticsNodes().isEmpty()) {
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        }
        waitFor(home).assertIsDisplayed()
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        // The closed drawer still composes its own "Главная" tab. The approved bottom bar
        // is the only tab group with an "Ещё" sibling; keep Role.Tab and selection assertions.
        val bottomHome = role and (hasText("Главная") or hasContentDescription("Главная")) and
            hasAnySibling(hasText("Ещё") or hasContentDescription("Ещё"))
        compose.onAllNodes(bottomHome).assertCountEquals(1)
        compose.onNode(bottomHome).assertIsDisplayed().assertHasClickAction().assertIsSelected()
    }

    private fun waitFor(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(15_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }
}
