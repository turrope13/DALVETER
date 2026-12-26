package ru.dikora.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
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

/** Actual Home entry point. Symmetry is required for ordinary empty data at
 * 390dp and default font, not for unbounded user content or urgent warnings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeSymmetricCardGeometryTest {
    @get:Rule val compose = createComposeRule()

    // Historical method identity retained; the approved compact redesign changes the normal height to 198dp.
    @Test fun normalCardsShare354By212DpGeometry() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalStore(context)
        val oldWelcome = store.hasCompletedWelcome
        val ap = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE)
        val ak = AppearancePreferences.DOCUMENT_KEY
        val beforeAppearance = ap.all.toMap()
        check(!beforeAppearance.containsKey(ak) || beforeAppearance[ak] is String)
        val selected = AppearanceSettings()
        var androidWidth = 0
        var androidFont = 0f
        var composeDensity = 0f
        var composeFont = 0f
        try {
            store.hasCompletedWelcome = true
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, selected))
            assertEquals(selected, AppearancePreferences.read(context))
            compose.setContent {
                val configuration = LocalContext.current.resources.configuration
                val density = LocalDensity.current
                SideEffect {
                    androidWidth = configuration.screenWidthDp
                    androidFont = configuration.fontScale
                    composeDensity = density.density
                    composeFont = density.fontScale
                }
                Box(Modifier.fillMaxSize().testTag("home-symmetry-host")) { DikoraApp() }
            }
            compose.runOnIdle {
                assertEquals(390, androidWidth)
                assertEquals(1f, androidFont, 0f)
                assertEquals(1f, composeDensity, 0f)
                assertEquals(1f, composeFont, 0f)
            }
            compose.onNodeWithTag("home-symmetry-host").assertWidthIsEqualTo(390.dp)
            val home = hasTestTag("home-journal-CREATE")
            compose.waitUntil(15_000) { compose.onAllNodes(home).fetchSemanticsNodes().size == 1 }
            val list = compose.onNode(home)
            val cards = listOf("weather" to "Нет сохранённых данных",
                "outing" to "Подготовка, планирование и запись",
                "community" to "Нет локальных черновиков")
            val anchors = mutableListOf<Float>()
            for ((tag, readyText) in cards) {
                val cardTag = hasTestTag("home-block-$tag")
                list.performScrollToNode(cardTag)
                // Never accept loading/failure or a warning as the normal-data fixture.
                val ready = hasText(readyText) and hasAnyAncestor(cardTag)
                compose.waitUntil(15_000) {
                    compose.onAllNodes(ready, useUnmergedTree = true).fetchSemanticsNodes().size == 1
                }
                val card = compose.onNode(cardTag)
                    .assertWidthIsEqualTo(354.dp)
                    .assertHeightIsEqualTo(198.dp)
                val node = card.fetchSemanticsNode()
                anchors += node.positionInRoot.x
                assertEquals("Visible card width must be unclipped: $tag", node.size.width.toFloat(),
                    node.boundsInRoot.width, 1f)
                val actionTag = hasTestTag("home-cta-$tag")
                list.performScrollToNode(actionTag)
                val button = compose.onNode(actionTag and hasClickAction())
                    .assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
                val caption = when (tag) {
                    "weather" -> "Подробнее о погоде"
                    "outing" -> "Начать выезд"
                    else -> "Открыть сообщество"
                }
                val labelBounds = compose.onNode(hasText(caption) and hasAnyAncestor(actionTag),
                    useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                val buttonBounds = button.fetchSemanticsNode().boundsInRoot
                assertEquals("CTA caption must be centered: $tag", buttonBounds.center.x, labelBounds.center.x, 1f)
                if (tag == "outing") {
                    compose.onNodeWithTag("home-outing-safety").assertDoesNotExist()
                    compose.onNodeWithTag("home-outing-retry").assertDoesNotExist()
                }
            }
            assertTrue("Card x positions differ: $anchors", anchors.all { kotlin.math.abs(it - anchors.first()) <= 1f })
        } finally {
            store.hasCompletedWelcome = oldWelcome
            val restoreAppearance = ap.edit()
            if (beforeAppearance.containsKey(ak)) restoreAppearance.putString(ak, beforeAppearance[ak] as String)
            else restoreAppearance.remove(ak)
            assertTrue(restoreAppearance.commit())
            assertEquals(beforeAppearance, ap.all.toMap())
        }
    }
}
