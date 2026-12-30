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
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings

abstract class ReleaseNextAppearanceGridFixture {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val swiss = AppearanceSettings(basePalette = AppearanceBasePalette.SWISS)
    private val context get() = compose.activity.applicationContext
    private val themes = listOf(
        "SWISS" to "Swiss", "TAIGA_V2" to "Тайга",
        "MARBLE_V2" to "Мрамор", "WOOD_V2" to "Дерево",
        "AURORA_V2" to "Сияние", "GRAPHITE_V2" to "Графит",
        "STONE_V2" to "Камень", "LAKE_V2" to "Озеро"
    )

    private fun tile(key: String) = compose.onNodeWithTag("appearance-base-$key")

    private fun target(tag: String) = compose.onNodeWithTag(tag).performScrollTo()
        .assertIsDisplayed().assertHasClickAction()
        .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

    private fun checkLabel(key: String, label: String, scale: Float) {
        val result = mutableListOf<TextLayoutResult>()
        val node = compose.onNode(
            hasText(label) and hasAnyAncestor(hasTestTag("appearance-base-$key")) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true
        )
        node.assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(result)) }
        val layout = result.single()
        assertFalse(label, layout.hasVisualOverflow)
        assertEquals(scale, layout.layoutInput.density.fontScale, 0.01f)
    }

    protected fun verify(width: Int, scale: Float, columns: Int, dark: Boolean) {
        // This is a NEXT release route contract, not a component/legacy fallback.
        assumeTrue("Requires DALVETER_RELEASE_NEXT; run both methods in NEXT CI", BuildConfig.DALVETER_RELEASE_NEXT)
        val config = compose.activity.resources.configuration
        assertEquals(width, config.screenWidthDp)
        assertEquals(scale, config.fontScale, 0.01f)
        assertEquals(160, config.densityDpi)

        val store = LocalStore(context)
        assertEquals(PreferenceWriteResult.CONFIRMED, store.saveHomeRegion("RU-MOS"))
        assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
        assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, swiss))

        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-SETTINGS").assertIsDisplayed().performClick()
        compose.onNodeWithTag("v102-settings-guest").assertExists()
        target("v102-settings-appearance").performClick()
        compose.onNodeWithTag("v102-settings-appearance-editor").assertIsDisplayed()

        themes.chunked(columns).forEach { row ->
            tile(row.first().first).performScrollTo()
            val bounds = row.map { (key, label) ->
                val candidate = tile(key).assertIsDisplayed().assertHasClickAction()
                    .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                checkLabel(key, label, scale)
                val uncut = candidate.getUnclippedBoundsInRoot()
                val clipped = candidate.fetchSemanticsNode().boundsInRoot
                assertEquals((uncut.right - uncut.left).value, clipped.width, 1f)
                assertEquals((uncut.bottom - uncut.top).value, clipped.height, 1f)
                assertTrue(uncut.left >= 0.dp && uncut.right <= width.dp)
                uncut
            }
            bounds.zipWithNext().forEach { (left, right) ->
                assertTrue(left.right <= right.left)
                assertEquals(left.top, right.top)
                assertEquals(left.bottom, right.bottom)
                assertEquals((left.right - left.left).value, (right.right - right.left).value, 1f)
            }
        }

        tile("SWISS").performScrollTo().assertIsSelected()
        target("appearance-base-TAIGA_V2").performTouchInput { click() }
        tile("TAIGA_V2").assertIsSelected()
        tile("SWISS").assertIsNotSelected()
        assertEquals(swiss, AppearancePreferences.readForRoot(context))

        target("appearance-apply").performClick()
        compose.onNodeWithTag("appearance-confirm").assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(20_000) {
            AppearancePreferences.readForRoot(context).basePalette == AppearanceBasePalette.TAIGA_V2
        }
        assertEquals(dark, LocalStore(context).isDarkTheme)
        assertEquals("RU-MOS", LocalStore(context).homeRegionId)
        assertEquals(swiss.copy(basePalette = AppearanceBasePalette.TAIGA_V2),
            AppearancePreferences.readForRoot(context))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseNextAppearanceGridUiTest : ReleaseNextAppearanceGridFixture() {
    @Test fun savedSwissChoiceAt320() = verify(320, 2f, 2, false)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseNextAppearanceGridNormalUiTest : ReleaseNextAppearanceGridFixture() {
    @Test fun savedSwissChoiceAt390() = verify(390, 1f, 4, true)
}
