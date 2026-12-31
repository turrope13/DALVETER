package ru.dikora.app.ui

import android.app.Application
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.screens.ReleaseV102Reference
import ru.dikora.app.ui.screens.ReleaseV104TripCard
import ru.dikora.app.ui.screens.ReleaseV106ReferenceHub
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi")
class V144OutdoorIconUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun exactPackagedArtworkDecodes() {
        val expected = mapOf(
            "animals" to "548b2aa37ca99700a326ba84de93941ab220039ec6fed99dd2e937b1ca4b362b",
            "preparation" to "3e095989292c6bc928bbf7405ef38b10512830464dda07eb94535a83eed9c141",
        )
        for ((name, hash) in expected) {
            val bytes = compose.activity.assets.open("images/dalveter/gds001/$name.webp").use { it.readBytes() }
            assertEquals(hash, MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) })
            val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
            assertEquals(192, bitmap.width)
            assertEquals(192, bitmap.height)
            assertTrue(bitmap.hasAlpha())
            bitmap.recycle()
        }
    }

    private fun exercise(dark: Boolean, compact: Boolean) {
        val palette = mutableStateOf(AppearanceBasePalette.TAIGA_V2)
        var prepareClicks = 0
        var opened: ReleaseV102Reference? = null
        compose.setContent {
            DikoraAppearanceTheme(dark, AppearanceSettings(basePalette = palette.value)) {
                Column(Modifier.fillMaxSize()) {
                    ReleaseV104TripCard { prepareClicks++ }
                    Box(Modifier.weight(1f)) {
                        ReleaseV106ReferenceHub(profileRegionId = null, onSelect = { opened = it })
                    }
                }
            }
        }
        val preparation = compose.onNodeWithTag("v102-open-preparation")
        val animals = compose.onNodeWithTag("release-v102-reference-ANIMALS")
        preparation.assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        animals.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle {
            assertEquals(1, prepareClicks)
            assertEquals(ReleaseV102Reference.ANIMALS, opened)
        }
        fun checkArt(active: String, inactive: String) {
            for (name in listOf("animals", "preparation")) {
                val current = compose.onNodeWithTag("v144-art-images/dalveter/$active/$name.webp", useUnmergedTree = true)
                if (compact) current.assertDoesNotExist() else current.assertIsDisplayed()
                compose.onNodeWithTag("v144-art-images/dalveter/$inactive/$name.webp", useUnmergedTree = true).assertDoesNotExist()
            }
        }
        checkArt("gds001", "v106")
        compose.runOnIdle { palette.value = AppearanceBasePalette.SWISS }
        compose.waitForIdle()
        checkArt("v106", "gds001")
        preparation.assertIsDisplayed().performClick()
        animals.performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(2, prepareClicks) }
    }

    @Test fun normalLightSelectsTaigaThenSwiss() = exercise(dark = false, compact = false)
    @Test fun normalDarkSelectsTaigaThenSwiss() = exercise(dark = true, compact = false)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
    fun compactKeepsClickTargetsWithoutDecorativeArtwork() {
        assertEquals(320, compose.activity.resources.configuration.screenWidthDp)
        assertEquals(2f, compose.activity.resources.configuration.fontScale)
        exercise(dark = false, compact = true)
    }
}
