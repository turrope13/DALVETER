package ru.dikora.app.ui.screens

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import java.util.concurrent.atomic.AtomicInteger

/** Independent actual production KnowledgeScreen label-layout control; uses only the
 * pinned public catalogue and read-only synthetic repository, not a mock chip. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeDomainFilterTextInkUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun swissDomainSelectedLabelsUseResolvedActionInk() = checkInk(swiss = true)
    @Test fun legacyDomainSelectedLabelsKeepDefaultMaterialInk() = checkInk(swiss = false)

    private fun checkInk(swiss: Boolean) {
        val context = compose.activity.applicationContext
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.INTERNET, Manifest.permission.ACCESS_FINE_LOCATION)
        val privateNames = listOf("dikora_knowledge_personal", "dikora_knowledge_search", "dikora_knowledge_collections")
        fun noPrivateData() {
            assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.INTERNET))
            for (name in privateNames) assertTrue(context.getSharedPreferences(name, Context.MODE_PRIVATE).all.isEmpty())
        }
        noPrivateData()
        val catalogue = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        assertEquals(61, catalogue.revision)
        assertEquals(1000, catalogue.articles.map { it.id }.toSet().size)
        val writes = AtomicInteger()
        fun unexpectedWrite(): Nothing {
            writes.incrementAndGet()
            error("Read-only synthetic layout fixture")
        }
        val catalogStorage = object : KnowledgeCatalogStorage {
            override fun load() = KnowledgeCatalogLoadResult.Success(catalogue)
            override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult = unexpectedWrite()
        }
        val personalStorage = object : KnowledgePersonalStorage {
            override fun load() = KnowledgePersonalLoadResult.Success(emptyList())
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult = unexpectedWrite()
        }
        val collectionStorage = object : KnowledgeCollectionStorage {
            override fun load() = CollectionLoadResult.Success(CollectionDocument())
            override fun update(transform: (CollectionDocument) -> CollectionDocument): CollectionWriteResult = unexpectedWrite()
        }
        val repo = KnowledgeRepository(catalogStorage, personalStorage, KnowledgeCatalogProvider { Result.success(catalogue) })
        val collections = KnowledgeCollectionRepository(collectionStorage)
        val appearance = if (swiss) AppearanceCodec.decode("4|swiss|default|outline|off|50|normal|comfortable|inherit|system|flat")
            else AppearanceSettings(basePalette = AppearanceBasePalette.NATURE)
        var expectedInk = Color.Unspecified
        var expectedFill = Color.Unspecified
        var actualWidth = 0
        var actualHeight = 0
        var actualFont = 0f
        var actualDensity = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val density = LocalDensity.current
            DikoraAppearanceTheme(darkTheme = false, appearance = appearance) {
                val colors = MaterialTheme.colorScheme
                val tokens = resolveDalveterSwissPresentation(colors, appearance)
                SideEffect {
                    actualWidth = configuration.screenWidthDp
                    actualHeight = configuration.screenHeightDp
                    actualFont = density.fontScale
                    actualDensity = density.density
                    expectedInk = if (swiss) tokens.actionInk else colors.onSecondaryContainer
                    expectedFill = if (swiss) tokens.actionFill else colors.secondaryContainer
                }
                CompositionLocalProvider(LocalDalveterVisualGrammar provides
                    if (swiss) DalveterVisualGrammar.SWISS else DalveterVisualGrammar.LEGACY) {
                    KnowledgeScreen(repo, collections, onBack = { error("No back action") })
                }
            }
        }
        val listTag = "knowledge-catalogue-list"
        val listAncestor = hasAnyAncestor(hasTestTag(listTag))
        val list = await(hasTestTag(listTag)).assertIsDisplayed()
        val fishTile = if (swiss) hasTestTag("knowledge-swiss-section-FISHES") and hasClickAction()
            else hasText(KnowledgeBrowseSection.FISHES.title) and hasClickAction()
        list.performScrollToNode(fishTile)
        await(fishTile).assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        list.performScrollToIndex(0)
        val live = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion) and listAncestor
        await(hasText("71 материал") and live).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(390, actualWidth); assertEquals(844, actualHeight)
            assertEquals(1f, actualFont, 0f); assertEquals(1f, actualDensity, 0f)
            assertTrue(expectedInk.alpha == 1f && expectedFill.alpha == 1f)
        }

        fun assertSelectedLabel(label: String) {
            val chip = await(hasText(label) and hasClickAction() and listAncestor).assertIsDisplayed()
                .assertIsSelected().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val textMatcher = hasText(label) and listAncestor and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
            compose.waitUntil(20_000) { compose.onAllNodes(textMatcher, useUnmergedTree = true).fetchSemanticsNodes().size == 1 }
            val text = compose.onNode(textMatcher, useUnmergedTree = true).assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
            val actual = layouts.single()
            assertEquals(label, actual.layoutInput.text.text)
            assertFalse(actual.didOverflowHeight || (0 until actual.lineCount).any(actual::isLineEllipsized))
            assertEquals(label.length, actual.getLineEnd(actual.lineCount - 1, visibleEnd = true))
            val ink = actual.layoutInput.style.color
            assertEquals(expectedInk, ink)
            assertEquals(1f, ink.alpha, 0f)
            val a = ink.luminance(); val b = expectedFill.luminance()
            assertTrue("Actual selected label must meet contrast 4.5:1", (maxOf(a,b)+.05f)/(minOf(a,b)+.05f) >= 4.5f)
            chip.assertIsSelected()
        }

        assertSelectedLabel("Все")
        val predator = await(hasText("Хищные") and hasClickAction() and listAncestor).assertIsNotSelected()
        predator.performTouchInput { click(center) }
        await(hasText("27 материалов") and live).assertIsDisplayed()
        assertSelectedLabel("Хищные")
        await(hasText("Все") and hasClickAction() and listAncestor).assertIsNotSelected().performTouchInput { click(center) }
        await(hasText("71 материал") and live).assertIsDisplayed()
        assertSelectedLabel("Все")
        noPrivateData()
        assertEquals(0, writes.get())
        println("R59_DOMAIN_INK_OK swiss=${if(swiss)1 else 0} labels=3 contrast=4.5 counts=71_27_71 writes=0")
    }

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }
}
