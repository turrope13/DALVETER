package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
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
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.screens.ReleaseV1Tab
import ru.dikora.app.ui.screens.releaseV1Species

/** Real NEXT card position, not arbitrary semantics collection order. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV102RegionalSpeciesSearchOrderUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun exactSpeciesTitlePrecedesIncidentalRegionalNoticeInActualAnimalsSearch() {
        assertTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val context = compose.activity.applicationContext
        assertEquals(PreferenceWriteResult.CONFIRMED, LocalStore(context).saveHomeRegion("RU-MOS"))
        val query = "Оса обыкновенная"
        val exactId = "insects-common-wasp"
        val incidentalId = "mammal-red-fox"
        val exactTag = "release-v1-species-$exactId"
        val incidentalTag = "release-v1-species-$incidentalId"
        val entries = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles.map {
            KnowledgeEntry(it, KnowledgePersonalRecord(it.id))
        }
        // Prove the real catalogue and underlying ranking for this query, independently of UI ordering.
        val ranked = releaseV1Species(entries, ReleaseV1Tab.ANIMALS, query)
        assertEquals(exactId, ranked.first().article.id)
        assertTrue(ranked.any { it.article.id == incidentalId })
        assertEquals(RegionalHuntingReferenceState.HAS_NOTICE, regionalHuntingReferenceState(incidentalId, "RU-MOS"))
        assertEquals(RegionalHuntingReferenceState.NO_NOTICE, regionalHuntingReferenceState(exactId, "RU-MOS"))

        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick()
        compose.onNodeWithTag("release-v102-reference-ANIMALS").performClick()
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag("release-v1-search").fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithTag("release-v102-profile-region")
            .assertTextContains("Московская область", substring = true)
        compose.onNodeWithTag("release-v1-search").performTextReplacement(query)
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag(exactTag).fetchSemanticsNodes().size == 1 &&
                compose.onAllNodesWithTag(incidentalTag).fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithTag("release-v1-species-list").performScrollToIndex(0)
        compose.onNodeWithTag("release-v1-search").assertTextContains(query, substring = true)
        val speciesCard = SemanticsMatcher("presented species card") { node ->
            node.config.contains(SemanticsProperties.TestTag) &&
                node.config[SemanticsProperties.TestTag].let {
                    it.startsWith("release-v1-species-") && it != "release-v1-species-list"
                }
        }
        val visible = compose.onAllNodes(speciesCard).fetchSemanticsNodes().filter { node ->
            node.boundsInRoot.width > 0f && node.boundsInRoot.height > 0f
        }
        assertTrue(visible.any { it.config[SemanticsProperties.TestTag] == exactTag })
        assertTrue(visible.any { it.config[SemanticsProperties.TestTag] == incidentalTag })
        // Russian LTR grid: first actual row, then leftmost card, independent of returned node order.
        val top = visible.minOf { it.boundsInRoot.top }
        val first = visible.filter { it.boundsInRoot.top - top <= 1f }.minBy { it.boundsInRoot.left }
        val firstTag = first.config[SemanticsProperties.TestTag]
        assertEquals("Exact title must precede incidental regional-notice matches", exactTag, firstTag)
        compose.onNodeWithTag(firstTag).assertTextContains(query, substring = true)
        compose.onNodeWithTag(incidentalTag).assertTextContains("Региональные сведения", substring = true)
    }
}
