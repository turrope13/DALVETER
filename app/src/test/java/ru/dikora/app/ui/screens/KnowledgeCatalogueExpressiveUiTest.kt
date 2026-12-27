package ru.dikora.app.ui.screens

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.KNOWLEDGE_THUMBNAIL_EDGE

/** Actual catalogue layout and route actions, using an immutable synthetic catalogue and lists. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeCatalogueExpressiveUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val writes = AtomicInteger()
    private var exits = 0

    @After fun noCatalogueOrPersonalWrites() { assertEquals(0, writes.get()) }

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
    fun catalogueCountsAndSearchPanelBackRemainHonest() {
        open(390, 1f, dark = false, appearance = AppearanceSettings())
        val back = compose.onNodeWithTag("knowledge-catalogue-back")
        val search = compose.onNodeWithTag("knowledge-catalogue-search")
        listOf(back, search).forEach { node ->
            node.assertIsDisplayed().assertHasClickAction().assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        }
        assertTrue(back.getUnclippedBoundsInRoot().right <= search.getUnclippedBoundsInRoot().left)
        assertCompleteText(COUNTS, 1f)
        compose.onNodeWithTag("knowledge-catalogue-book", useUnmergedTree = true)
            .assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp).assert(hasClickAction().not())
        search.performTouchInput { click(center) }
        awaitText("Поиск по энциклопедии").assertExists()
        compose.onNodeWithContentDescription("Записать поиск в историю").assertHasClickAction()
        back.performTouchInput { click(center) }
        compose.onNodeWithText("Поиск по энциклопедии").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, exits) }
        back.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, exits) }
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun compactCatalogueKeepsCompleteTextAndIdentifierTarget() {
        open(320, 2f, dark = true, appearance = AppearanceSettings(
            basePalette = AppearanceBasePalette.VIOLET, iconStyle = AppearanceIconStyle.ROUNDED,
            cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT))
        assertCompleteText("База знаний", 2f)
        assertCompleteText(COUNTS, 2f)
        assertCompleteText("Статус проверки указан в каждой статье.", 2f)
        assertCompleteText("Совпадения в каталоге не подтверждают вид или съедобность.", 2f)
        val identifier = compose.onNodeWithTag("knowledge-catalogue-identifier")
        reveal(hasTestTag("knowledge-catalogue-identifier"))
        identifier.assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(80.dp)
        assertCompleteText("Определитель по признакам", 2f)
        identifier.performScrollTo().performTouchInput { click(center) }
        awaitText("Определитель").assertExists()
        // Existing identifier dialog is unmodified. Check the actual dialog, not a similarly named catalogue label.
        val dialogTitle = hasText("Определитель") and hasAnyAncestor(isDialog())
        compose.onNode(dialogTitle).assertExists()
        val dialogBack = hasTestTag("knowledge-identifier-back") and hasContentDescription("Назад") and
            hasClickAction() and hasAnyAncestor(isDialog())
        compose.onAllNodes(dialogBack).assertCountEquals(1)
        val back = compose.onNode(dialogBack)
        assertPinnedDialogBack(back, dialogTitle)
        back.performTouchInput { click(center) }
        // One tap only. Native Dialog window removal may complete after the click's test-idle boundary.
        // Do not retry or use system Back if the original route has actually failed to close.
        var dialogCount = 0
        var titleCount = 0
        var dialogTitleCount = 0
        var backCount = 0
        var catalogueCount = 0
        try {
            compose.waitUntil(10_000) {
                dialogCount = compose.onAllNodes(isDialog(), useUnmergedTree = true).fetchSemanticsNodes().size
                titleCount = compose.onAllNodesWithText("Определитель").fetchSemanticsNodes().size
                dialogTitleCount = compose.onAllNodes(dialogTitle).fetchSemanticsNodes().size
                backCount = compose.onAllNodes(dialogBack).fetchSemanticsNodes().size
                catalogueCount = compose.onAllNodesWithTag("knowledge-catalogue-identifier").fetchSemanticsNodes().size
                dialogCount == 0 && titleCount == 0 && dialogTitleCount == 0 && backCount == 0 && catalogueCount == 1
            }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("KNOWLEDGE_DISMISS_DIAG dialogs=$dialogCount titles=$titleCount dialogTitles=$dialogTitleCount backs=$backCount catalogueTargets=$catalogueCount", timeout)
        }
        compose.onAllNodes(isDialog(), useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Определитель").assertDoesNotExist()
        identifier.assertIsDisplayed().assertIsEnabled().assertHasClickAction()
        compose.runOnIdle { assertEquals(0, exits) }
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
    fun pairedCatalogueTilesMatchHeightWithVerifiedAndMissingCover() {
        val (catalogue, fish) = coverFixture()
        open(390, 1f, dark = true, appearance = AppearanceSettings(basePalette = AppearanceBasePalette.NATURE), catalogueOverride = catalogue)
        val fishMatcher = hasText(KnowledgeBrowseSection.FISHES.title) and hasClickAction()
        val mammalMatcher = hasText(KnowledgeBrowseSection.MAMMALS.title) and hasClickAction()
        reveal(fishMatcher)
        val credit = awaitRealCover(fish)
        val first = compose.onNode(fishMatcher).assertIsDisplayed().assertHasClickAction()
        val second = compose.onNode(mammalMatcher).assertIsDisplayed().assertHasClickAction()
        val left = first.getUnclippedBoundsInRoot()
        val right = second.getUnclippedBoundsInRoot()
        assertEquals("KNOWLEDGE_PAIR_TOP", left.top.value, right.top.value, 1f)
        assertEquals("KNOWLEDGE_PAIR_BOTTOM", left.bottom.value, right.bottom.value, 1f)
        assertEquals("KNOWLEDGE_PAIR_GAP", 6f, (right.left - left.right).value, 1f)
        assertEquals((left.right - left.left).value, (right.right - right.left).value, 1f)
        first.assertHeightIsAtLeast(48.dp)
        second.assertHeightIsAtLeast(48.dp)
        // Fish credit is present exactly once and only on the verified cover, not a second fabricated cover.
        compose.onAllNodesWithText(credit, useUnmergedTree = true).assertCountEquals(1)
        assertCompleteText(credit, 1f)
        reveal(mammalMatcher)
        second.performTouchInput { click(center) }
        awaitText("← Все разделы · Сбросить фильтры").assertExists()
        // Actual route uses the selected mammal section; it must not show the fish fixture.
        val selectedTitle = catalogue.articles.single { it.id == "mammal-radde-hamster" }.title
        try {
            reveal(hasText(selectedTitle))
        } catch (failure: AssertionError) {
            // Fixed synthetic counters only; no retry, new click, explicit wait or raw tree.
            runCatching {
                fun count(matcher: SemanticsMatcher, unmerged: Boolean = false) =
                    compose.onAllNodes(matcher, useUnmergedTree = unmerged).fetchSemanticsNodes().size.coerceAtMost(999)
                println("KNOWLEDGE_REVEAL_DIAG list=${count(hasTestTag("knowledge-catalogue-list"))}" +
                    " selectedMerged=${count(hasText(selectedTitle))} selectedUnmerged=${count(hasText(selectedTitle), true)}" +
                    " fishMerged=${count(hasText(fish.title))} filterHeader=${count(hasText("← Все разделы · Сбросить фильтры"))}" +
                    " mammalHeading=${count(hasText(KnowledgeBrowseSection.MAMMALS.title))}")
            }.onFailure { println("KNOWLEDGE_REVEAL_DIAG_UNAVAILABLE") }
            throw failure
        }
        awaitText(selectedTitle).assertExists()
        compose.onNodeWithText(fish.title).assertDoesNotExist()
        println("KNOWLEDGE_PAIR_EQUAL_AFTER_REAL_COVER_OK")
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun enlargedCatalogueTilesStaySingleColumnWithCompleteAttribution() {
        val (catalogue, fish) = coverFixture()
        open(320, 2f, dark = true, appearance = AppearanceSettings(basePalette = AppearanceBasePalette.NATURE), catalogueOverride = catalogue)
        val fishMatcher = hasText(KnowledgeBrowseSection.FISHES.title) and hasClickAction()
        val mammalMatcher = hasText(KnowledgeBrowseSection.MAMMALS.title) and hasClickAction()
        reveal(fishMatcher)
        val credit = awaitRealCover(fish)
        val left = compose.onNode(fishMatcher).assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        assertCompleteText(credit, 2f)
        reveal(mammalMatcher)
        val right = compose.onNode(mammalMatcher).assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        assertEquals("KNOWLEDGE_SINGLE_COLUMN_LEFT", left.left.value, right.left.value, 1f)
        assertEquals("KNOWLEDGE_SINGLE_COLUMN_RIGHT", left.right.value, right.right.value, 1f)
        assertTrue((right.right - right.left).value >= 260f)
        assertCompleteText(KnowledgeBrowseSection.MAMMALS.title, 2f)
        assertCompleteText(KnowledgeBrowseSection.MAMMALS.description, 2f)
        println("KNOWLEDGE_SINGLE_COLUMN_REAL_COVER_OK")
    }

    private fun coverFixture(): Pair<KnowledgeCatalog, KnowledgeArticle> {
        val context = compose.activity.applicationContext
        val source = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        val fish = source.articles.single { it.id == "fish-roach" }
        val mammal = source.articles.single { it.id == "mammal-radde-hamster" }
        // Real shipped long attribution vs real article with intentionally unavailable artwork.
        val fishPath = requireNotNull(fish.imageAssetPath)
        val cacheKey = DikoraAssetBitmapCache.key(fishPath, KNOWLEDGE_THUMBNAIL_EDGE)
        DikoraAssetBitmapCache.drop(cacheKey)
        assertNull(DikoraAssetBitmapCache.get(cacheKey))
        assertNull(mammal.imageAssetPath)
        val credits = context.assets.open("knowledge/photo-credits.json").bufferedReader()
            .use { org.json.JSONObject(it.readText()) }
        assertTrue(credits.has(fish.id))
        assertFalse(credits.has(mammal.id))
        return KnowledgeCatalog(source.revision, listOf(fish, mammal)) to fish
    }

    private fun awaitRealCover(fish: KnowledgeArticle): String {
        val path = requireNotNull(fish.imageAssetPath)
        val text = coverCreditText(fish.id)
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().size == 1 &&
                DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(path, KNOWLEDGE_THUMBNAIL_EDGE)) != null
        }
        println("KNOWLEDGE_REAL_COVER_DECODED_OK id=${fish.id}")
        return text
    }

    private fun coverCreditText(articleId: String): String {
        val credits = compose.activity.applicationContext.assets.open("knowledge/photo-credits.json")
            .bufferedReader().use { org.json.JSONObject(it.readText()) }.getJSONObject(articleId)
        return "Фото: ${credits.getString("author")} · ${credits.getString("license")}"
    }

    private fun assertPinnedDialogBack(back: SemanticsNodeInteraction, dialogTitle: SemanticsMatcher) {
        // These are actual MDPI bounds (confirmed in open), not artificial minimum touch expansion.
        var displayed = false
        var enabled = false
        try {
            back.assertIsDisplayed()
            displayed = true
            back.assertIsEnabled()
            enabled = true
            back.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val node = back.fetchSemanticsNode()
            val full = back.getUnclippedBoundsInRoot()
            val visible = back.getBoundsInRoot()
            assertTrue(node.size.width >= 48 && node.size.height >= 48)
            assertEquals((full.right - full.left).value, (visible.right - visible.left).value, 1f)
            assertEquals((full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
            assertTrue((visible.right - visible.left) >= 48.dp && (visible.bottom - visible.top) >= 48.dp)
            assertTrue(node.touchBoundsInRoot.width >= 48f && node.touchBoundsInRoot.height >= 48f)
        } catch (failure: AssertionError) {
            // Return only bounded geometry and booleans. Do not retry the click or dismiss by another route.
            fun px(value: Float?): Int = if (value != null && value.isFinite()) value.roundToInt() else -1
            val node = runCatching { back.fetchSemanticsNode() }.getOrNull()
            val full = runCatching { back.getUnclippedBoundsInRoot() }.getOrNull()
            val visible = runCatching { back.getBoundsInRoot() }.getOrNull()
            val root = runCatching { compose.onNode(isDialog(), useUnmergedTree = true).fetchSemanticsNode() }.getOrNull()
            val titleShown = runCatching { compose.onNode(dialogTitle).assertIsDisplayed(); true }.getOrDefault(false)
            throw AssertionError("KNOWLEDGE_BACK_DIAG displayed=$displayed enabled=$enabled titleDisplayed=$titleShown " +
                "layoutWidth=${node?.size?.width ?: -1} layoutHeight=${node?.size?.height ?: -1} " +
                "visibleWidth=${px(visible?.let { (it.right - it.left).value })} visibleHeight=${px(visible?.let { (it.bottom - it.top).value })} " +
                "fullLeft=${px(full?.left?.value)} fullTop=${px(full?.top?.value)} fullWidth=${px(full?.let { (it.right - it.left).value })} fullHeight=${px(full?.let { (it.bottom - it.top).value })} " +
                "touchWidth=${px(node?.touchBoundsInRoot?.width)} touchHeight=${px(node?.touchBoundsInRoot?.height)} " +
                "dialogWidth=${root?.size?.width ?: -1} dialogHeight=${root?.size?.height ?: -1}", failure)
        }
    }

    private fun open(width: Int, font: Float, dark: Boolean, appearance: AppearanceSettings,
        catalogueOverride: KnowledgeCatalog? = null) {
        fun article(id: String, title: String, offline: Boolean, archived: Boolean = false) = KnowledgeArticle(
            id, title, KnowledgeCategory.GUIDES, "Синтетическое описание", "Синтетический текст", null,
            "", "", "Локальная тестовая запись", null, KnowledgeSourceStatus.REFERENCE, null, offline, 1,
            isArchived = archived)
        val catalogue = catalogueOverride ?: KnowledgeCatalog(1, listOf(
            article("fixture-a", "Первый тестовый материал", true),
            article("fixture-b", "Второй тестовый материал", false),
            article("fixture-retired", "Архив теста", true, archived = true)))
        val personal = if (catalogueOverride == null) listOf(KnowledgePersonalRecord("fixture-a", isFavorite = true)) else emptyList()
        val catalogueStorage = object : KnowledgeCatalogStorage {
            override fun load() = KnowledgeCatalogLoadResult.Success(catalogue)
            override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult = unexpectedWrite()
        }
        val personalStorage = object : KnowledgePersonalStorage {
            override fun load() = KnowledgePersonalLoadResult.Success(personal)
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult = unexpectedWrite()
        }
        val collectionStorage = object : KnowledgeCollectionStorage {
            override fun load() = CollectionLoadResult.Success(CollectionDocument())
            override fun update(transform: (CollectionDocument) -> CollectionDocument): CollectionWriteResult = unexpectedWrite()
        }
        val repository = KnowledgeRepository(catalogueStorage, personalStorage,
            KnowledgeCatalogProvider { Result.success(catalogue) })
        val collections = KnowledgeCollectionRepository(collectionStorage)
        var actualWidth = 0
        var actualFont = 0f
        var composeDensity = 0f
        var composeFont = 0f
        compose.setContent {
            val configuration = LocalContext.current.resources.configuration
            val density = LocalDensity.current
            SideEffect {
                actualWidth = configuration.screenWidthDp
                actualFont = configuration.fontScale
                composeDensity = density.density
                composeFont = density.fontScale
            }
            DikoraAppearanceTheme(darkTheme = dark, appearance = appearance) {
                KnowledgeScreen(repository, collections, onBack = { exits++ })
            }
        }
        awaitText("База знаний").assertExists()
        compose.runOnIdle {
            assertEquals(width, actualWidth)
            assertEquals(font, actualFont, 0f)
            assertEquals(1f, composeDensity, 0f)
            assertEquals(font, composeFont, 0f)
        }
    }

    private fun unexpectedWrite(): Nothing {
        writes.incrementAndGet()
        error("Read-only synthetic layout fixture")
    }

    private fun awaitText(text: String): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().size == 1 }
        return compose.onNodeWithText(text)
    }

    private fun reveal(matcher: SemanticsMatcher) {
        compose.onNodeWithTag("knowledge-catalogue-list").performScrollToNode(matcher)
    }

    private fun assertCompleteText(text: String, font: Float) {
        reveal(hasText(text))
        val label = compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(text, layout.layoutInput.text.text)
        assertEquals(font, layout.layoutInput.density.fontScale, 0f)
        assertFalse(layout.didOverflowHeight || (0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals(text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
    }

    private companion object { const val COUNTS = "2 материалов · 1 офлайн" }
}
