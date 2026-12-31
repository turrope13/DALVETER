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
class U001JourneyTest {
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

    private fun tab(id: String) {
        compose.onNodeWithTag("release-v102-tab-$id").performClick().assertIsSelected()
        shot(id)
    }

    @Test fun destinations() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        LocalStore(compose.activity.applicationContext).saveDarkTheme(false)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v2-home").assertExists()
        shot("HOME")
        tab("MAP")
        tab("COMMUNITY")
        tab("SETTINGS")
        tab("REFERENCE")
        compose.onNodeWithTag("release-v102-reference-ANIMALS").performClick()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-species-list").fetchSemanticsNodes().size == 1 }
        compose.waitUntil(20_000) {
            compose.onAllNodesWithContentDescription("Проверяем иллюстрацию", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        }
        shot("ANIMALS")
        compose.onNodeWithTag("release-v1-search").performTextInput("лось")
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-species-mammal-moose").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("release-v1-species-mammal-moose").performClick()
        compose.onNodeWithTag("release-v1-detail").assertExists()
        // Gallery metadata is read asynchronously on Dispatchers.IO in the real detail.
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("v107-photo-indicator").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("v107-photo-indicator").assertExists()
        // The temporary fallback has an icon child. Wait for the actual Image.
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("v107-photo-0", useUnmergedTree = true)
                .fetchSemanticsNodes().singleOrNull()?.children?.isEmpty() == true
        }
        shot("DETAIL")
    }

    @Test fun preparation() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
        compose.onNodeWithTag("map-tools-open").performScrollTo().assertHasClickAction().performClick()
        compose.onNodeWithTag("v102-open-preparation").performScrollTo().performClick()
        compose.onNodeWithTag("v1-preparation-scroll").assertExists()
        shot("PREP")
        compose.onNodeWithTag("v110-gear-open").performClick()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("v110-gear-add").fetchSemanticsNodes().isNotEmpty()
        }
        shot("GEAR")
    }
    @Test fun moreScreens() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-MAP").performClick()
        compose.onNodeWithTag("map-tools-open").performScrollTo().performClick()
        compose.onNodeWithTag("map-tools-back").assertIsDisplayed()
        shot("TOOLS")
        compose.onNodeWithTag("map-tools-back").performClick()
        compose.onNodeWithTag("release-v102-tab-SETTINGS").performClick()
        compose.onNodeWithTag("v102-settings-licenses").performScrollTo().performClick()
        compose.onNodeWithText("Лицензии и авторство").assertExists()
        compose.onNodeWithText("Закрыть").performClick()
        compose.onNodeWithTag("v102-settings-appearance").performScrollTo().performClick()
        compose.onNodeWithTag("v102-settings-appearance-editor").assertIsDisplayed()
        shot("APPEARANCE")
    }

    @Test fun journal() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
        compose.onNodeWithTag("map-tools-open").performScrollTo().assertHasClickAction().performClick()
        compose.onNodeWithTag("v102-open-preparation").performScrollTo().performClick()
        compose.onNodeWithTag("v1-preparation-scroll").performScrollToNode(hasTestTag("v111-journal-open"))
        compose.onNodeWithTag("v111-journal-open").assertIsEnabled().performClick()
        compose.onNodeWithTag("v111-journal-list").assertExists()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("v111-journal-add").fetchSemanticsNodes().isNotEmpty()
        }
        shot("JOURNAL")
    }
}
