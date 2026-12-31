package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
import android.graphics.Bitmap
import android.graphics.Canvas
import java.io.File
import androidx.compose.ui.unit.dp

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-w390dp-h844dp-mdpi")
class U001MatrixTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun shot(name: String) {
        compose.waitForIdle()
        val out = System.getProperty("u001.capture") ?: return
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(out, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            bitmap.recycle()
        }
    }

    private fun matrix(width: Int, scale: Float, dark: Boolean) {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val context = compose.activity.applicationContext
        val config = compose.activity.resources.configuration
        check(config.screenWidthDp == width && config.fontScale == scale)
        LocalStore(context).saveDarkTheme(dark)
        check(LocalStore(context).isDarkTheme == dark)
        compose.setContent { DikoraApp() }
        val tabs = ru.dikora.app.ui.screens.ReleaseV102Tab.entries.map { item ->
            // Standard-size labels retain their distinct icons even if the dock wraps.
            if (scale == 1f) compose.onNodeWithTag("v104-rendered-icon-" + item.name, useUnmergedTree = true).assertIsDisplayed()
            val tag = "release-v102-tab-" + item.name
            val node = compose.onNodeWithTag(tag)
            node.assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val label = compose.onNode(hasText(item.label) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
            val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            label.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
                check(it(results))
            }
            check(results.single().let { !it.hasVisualOverflow && it.layoutInput.density.fontScale == scale })
            node.getUnclippedBoundsInRoot()
        }
        tabs.forEachIndexed { index, a ->
            tabs.drop(index + 1).forEach { b ->
                check(a.right <= b.left || a.bottom <= b.top || b.right <= a.left || b.bottom <= a.top)
            }
        }
        val name = "w$width-${scale.toInt()}x-" + if (dark) "dark" else "light"
        shot("$name-home")
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick()
        compose.onNodeWithTag("release-v102-reference-ANIMALS").performScrollTo().assertHeightIsAtLeast(48.dp)
        shot("$name-reference")
        compose.onNodeWithTag("release-v102-tab-SETTINGS").performClick()
        val toggle = compose.onNodeWithTag("v102-settings-dark").performScrollTo().assertHeightIsAtLeast(48.dp)
        if (dark) toggle.assertIsOn() else toggle.assertIsOff()
        shot("$name-settings")
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 1f)
    fun w320x1light() = matrix(320, 1f, false)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 1f)
    fun w320x1dark() = matrix(320, 1f, true)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
    fun w320x2light() = matrix(320, 2f, false)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
    fun w320x2dark() = matrix(320, 2f, true)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
    fun w390x1light() = matrix(390, 1f, false)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
    fun w390x1dark() = matrix(390, 1f, true)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 2f)
    fun w390x2light() = matrix(390, 2f, false)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 2f)
    fun w390x2dark() = matrix(390, 2f, true)

    @Test
    @Config(qualifiers = "ru-rRU-sw600dp-w600dp-h844dp-mdpi", fontScale = 1f)
    fun w600x1light() = matrix(600, 1f, false)

    @Test
    @Config(qualifiers = "ru-rRU-sw600dp-w600dp-h844dp-mdpi", fontScale = 1f)
    fun w600x1dark() = matrix(600, 1f, true)

    @Test
    @Config(qualifiers = "ru-rRU-sw600dp-w600dp-h844dp-mdpi", fontScale = 2f)
    fun w600x2light() = matrix(600, 2f, false)

    @Test
    @Config(qualifiers = "ru-rRU-sw600dp-w600dp-h844dp-mdpi", fontScale = 2f)
    fun w600x2dark() = matrix(600, 2f, true)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w844dp-h390dp-land-mdpi")
    fun landscapeBack() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        check(compose.activity.resources.configuration.screenWidthDp == 844)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick()
        compose.onNodeWithTag("release-v102-reference-FISH").performScrollTo().performClick()
        compose.onNodeWithTag("release-v106-reference-back").assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("release-v106-reference-hub").assertIsDisplayed()
        shot("landscape")
    }
}
