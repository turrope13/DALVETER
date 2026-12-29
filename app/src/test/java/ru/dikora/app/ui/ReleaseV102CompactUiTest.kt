package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.ui.screens.ReleaseV102Tab

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV102CompactUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun enlargedTabsPreserveTextAndTouchTargets() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        for (destination in ReleaseV102Tab.entries) {
            val tag = "release-v102-tab-" + destination.name
            compose.onNodeWithTag(tag).assertIsDisplayed().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val label = compose.onNode(
                hasText(destination.label) and hasAnyAncestor(hasTestTag(tag)) and
                    SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true
            )
            label.assertIsDisplayed()
            val actual = label.getBoundsInRoot()
            val full = label.getUnclippedBoundsInRoot()
            assertEquals(destination.label + " clipped width", (full.right - full.left).value, (actual.right - actual.left).value, 1f)
            assertEquals(destination.label + " clipped height", (full.bottom - full.top).value, (actual.bottom - actual.top).value, 1f)
            val result = mutableListOf<TextLayoutResult>()
            label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(result)) }
            val layout = result.single()
            assertEquals(destination.label, layout.layoutInput.text.text)
            assertEquals("System font scale must remain 2", 2f, layout.layoutInput.density.fontScale, 0.01f)
            assertFalse(destination.label + " has text overflow", layout.hasVisualOverflow)
        }
        println("V102_COMPACT_OK tabs=5 fontScale=2")
    }
}
