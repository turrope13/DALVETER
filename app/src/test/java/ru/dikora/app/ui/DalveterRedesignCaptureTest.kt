package ru.dikora.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.MainActivity
import ru.dikora.app.data.LocalStore
import java.io.File

/** Synthetic first-fold screenshots rendered from the actual Compose application by Robolectric.
 * These are not physical Android or publication screenshots. No maps, device or private data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterRedesignCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun lightThemeHubs() = render(false, "light")
    @Test fun darkThemeHubs() = render(true, "dark")

    private fun render(dark: Boolean, suffix: String) {
        val store = LocalStore(compose.activity.applicationContext)
        val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        // Identify the actual bottom bar, not the always-composed closed navigation drawer.
        fun bottomTab(label: String): SemanticsMatcher {
            val sibling = if (label == "Ещё") "Главная" else "Ещё"
            return tabRole and (hasText(label) or hasContentDescription(label)) and
                hasAnySibling(hasText(sibling) or hasContentDescription(sibling))
        }
        val homeTab = bottomTab("Главная")
        compose.waitUntil(20_000) {
            compose.onAllNodes(homeTab).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Продолжить как гость").fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodesWithText("Продолжить как гость").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Продолжить как гость").performScrollTo().performClick()
        }
        compose.waitUntil(20_000) { compose.onAllNodes(homeTab).fetchSemanticsNodes().size == 1 }
        compose.onNode(homeTab).assertIsDisplayed().assertHasClickAction().assertIsSelected()
        if (store.isDarkTheme != dark) {
            val moreTab = bottomTab("Ещё")
            compose.onNode(moreTab).performClick()
            val moreHub = hasTestTag("dalveter-hub-more")
            compose.waitUntil(15_000) { compose.onAllNodes(moreHub).fetchSemanticsNodes().size == 1 }
            val profile = hasText("Личный профиль") and hasClickAction() and hasAnyAncestor(moreHub)
            compose.onNode(moreHub).performScrollToNode(profile)
            compose.onNode(profile).performClick()
            compose.onNodeWithText("Тёмная тема").performScrollTo().performClick()
            compose.waitUntil(15_000) { store.isDarkTheme == dark }
            compose.onNode(homeTab).performClick()
        }
        check(store.isDarkTheme == dark) { "Requested theme was not persisted" }
        val destinations = listOf(
                Triple("Главная", "home", "home-block-weather"),
                Triple("Выезд", "outing", "dalveter-hub-outing"),
                Triple("Инструменты", "tools", "dalveter-hub-tools"),
                Triple("Ещё", "more", "dalveter-hub-more")
            )
            for ((label, slug, tag) in destinations) {
                val matcher = bottomTab(label)
                compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
                compose.onNode(matcher).assertIsDisplayed().assertHasClickAction().performClick()
                compose.onNode(matcher).assertIsSelected()
                compose.waitUntil(20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size == 1 }
                if (slug == "home") {
                    compose.waitUntil(20_000) {
                        compose.onAllNodesWithTag("home-journal-CREATE").fetchSemanticsNodes().size == 1 &&
                            compose.onAllNodesWithText("Нет сохранённых данных").fetchSemanticsNodes().isNotEmpty() &&
                            compose.onAllNodesWithTag("home-cta-outing").fetchSemanticsNodes().isNotEmpty()
                    }
                }
                compose.waitForIdle()
                capture("redesign-$slug-$suffix")
                if (slug == "home") {
                    compose.onNodeWithTag("home-journal-CREATE")
                        .performScrollToNode(hasTestTag("home-block-community"))
                    compose.onNodeWithTag("home-block-community").assertIsDisplayed()
                    compose.waitUntil(20_000) {
                        compose.onAllNodesWithText("Нет локальных черновиков").fetchSemanticsNodes().isNotEmpty()
                    }
                    compose.onNodeWithTag("home-cta-community").assertIsEnabled()
                    compose.waitForIdle()
                    capture("redesign-home-community-$suffix")
                }
            }
    }

    private fun capture(name: String) {
        val output = System.getProperty("dalveter.previewDir") ?: return
        check(name.matches(Regex("redesign-(home|home-community|outing|tools|more)-(light|dark)")))
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width > 0 && view.height > 0)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                File(output, "$name.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }
}
