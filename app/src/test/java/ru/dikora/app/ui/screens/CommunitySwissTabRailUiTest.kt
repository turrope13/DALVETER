package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextLayoutResult
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.community.*
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar

/** Real CommunityScreen, repository and local controls. Storage is an isolated,
 * immutable empty-guest fixture; initialization is admitted, all domain mutations fail. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CommunitySwissTabRailUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val initializes = AtomicInteger()
    private val reads = AtomicInteger()
    private val otherWrites = AtomicInteger()
    private val compositionApplies = AtomicInteger()
    private val activeCompositions = AtomicInteger()
    private val initial = CommunitySnapshot()
    private val routeCaptions = linkedMapOf(
        "OVERVIEW" to "Локальные материалы и подготовка · публикация в интернете не подключена",
        "PUBLICATIONS" to "Здесь появятся только публикации, подтверждённые сервером",
        "DRAFTS" to "Локальные материалы · фильтруй по реальному статусу и полям",
        "READY" to "Подготовлено только локально · отправка и сервер не подключены",
        "PERSONAL" to "Файлы и записи остаются в закрытом хранилище устройства",
        "PROFILE" to "Локальная карточка гостя · не аккаунт и не подтверждённая личность",
        "COMPOSE" to "Ничего не отправляется в сеть · выбери ровно те связи, которые нужны",
        "THEMES" to "Каталог категорий · это не список существующих клубов",
        "RULES" to "Локальная памятка будущего сообщества · сетевой модерации пока нет",
        "PRIVACY" to "Новые публикации личные по умолчанию"
    )

    @Test fun tabsRemainDuringPendingLocalRead() {
        println("COMMUNITY_CONTEXT_BEGIN pending")
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        try {
            render { _ ->
                entered.countDown()
                check(release.await(60, TimeUnit.SECONDS)) { "synthetic read was not released" }
                CommunityLoadResult.Success(initial)
            }
            compose.waitUntil(20_000) { entered.count == 0L }
            assertEquals(1, initializes.get())
            assertEquals(1, reads.get())
            assertNoOverviewData()
            println("COMMUNITY_TAB_LOADING_ORIGINAL_OK")
            assertAllTenTabs()
            tab("OVERVIEW").assertIsDisplayed().assertIsSelected()
            println("COMMUNITY_TAB_LOADING_VISIBLE_OK")
        } finally {
            release.countDown()
        }
        await(routeCaptions.getValue("OVERVIEW")).performScrollTo().assertIsDisplayed()
        assertNoDomainWrites(1)
    }

    @Test fun loadErrorKeepsRealTabsAndRetryRecovers() {
        println("COMMUNITY_CONTEXT_BEGIN retry")
        val message = "Синтетическая ошибка чтения COMMUNITY"
        val repaired = AtomicBoolean(false)
        val failedReads = AtomicInteger()
        render { _ ->
            if (!repaired.get()) {
                failedReads.incrementAndGet()
                CommunityLoadResult.Failure(message)
            } else CommunityLoadResult.Success(initial)
        }
        compose.waitUntil(20_000) { failedReads.get() >= 1 }
        // Exactly the real Text leaf and actionable real Retry. Wrapped text is
        // still exact semantic text; our diagnostic must not use a loose substring.
        val errorText = hasText(message)
        val errorLeaf = errorText and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val retryText = hasText("Повторить чтение")
        val retryAction = retryText and hasClickAction()
        try {
            compose.waitUntil(20_000) {
                compose.onAllNodes(errorLeaf, useUnmergedTree = true).fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodes(retryAction).fetchSemanticsNodes().size == 1
            }
        } catch (failure: Throwable) {
            // Fixed synthetic counters only. No raw tree, real identity or content.
            runCatching {
                val em = compose.onAllNodes(errorText).fetchSemanticsNodes().size
                val eu = compose.onAllNodes(errorText, useUnmergedTree = true).fetchSemanticsNodes().size
                val el = compose.onAllNodes(errorLeaf, useUnmergedTree = true).fetchSemanticsNodes().size
                val rm = compose.onAllNodes(retryText).fetchSemanticsNodes().size
                val ra = compose.onAllNodes(retryAction).fetchSemanticsNodes().size
                val ru = compose.onAllNodes(retryText, useUnmergedTree = true).fetchSemanticsNodes().size
                println("COMMUNITY_ERROR_DIAG merged=$em unmerged=$eu leaf=$el retryMerged=$rm retryAction=$ra retryUnmerged=$ru init=${initializes.get()} reads=${reads.get()} failures=${failedReads.get()}")
                val all = compose.onAllNodes(SemanticsMatcher("all nodes") { true }, useUnmergedTree = true).fetchSemanticsNodes().size
                val tabs = routeCaptions.keys.count { key ->
                    compose.onAllNodes(hasTestTag("community-section-$key"), useUnmergedTree = true).fetchSemanticsNodes().size == 1
                }
                val overview = compose.onAllNodes(hasTestTag("community-section-OVERVIEW") and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)).fetchSemanticsNodes().size
                val privacy = compose.onAllNodes(hasTestTag("community-section-PRIVACY") and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)).fetchSemanticsNodes().size
                val previous = compose.onAllNodes(hasText(routeCaptions.getValue("PRIVACY"))).fetchSemanticsNodes().size
                val ready = compose.onAllNodes(hasText(routeCaptions.getValue("OVERVIEW"))).fetchSemanticsNodes().size
                println("COMMUNITY_CONTEXT_DIAG nodes=$all tabs=$tabs overview=$overview privacy=$privacy previous=$previous ready=$ready applies=${compositionApplies.get()} active=${activeCompositions.get()}")
                compose.runOnIdle {
                    val activity = compose.activity
                    println("COMMUNITY_CONTEXT_LIFECYCLE state=${activity.lifecycle.currentState.ordinal} finishing=${if (activity.isFinishing) 1 else 0} destroyed=${if (activity.isDestroyed) 1 else 0}")
                }
            }
            throw failure
        }
        val error = compose.onNode(errorLeaf, useUnmergedTree = true).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        error.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(message, layout.layoutInput.text.text)
        assertFalse(layout.didOverflowHeight)
        assertEquals(message.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        val retry = compose.onNode(retryAction).assertIsDisplayed()
            .assertHasClickAction().assertHeightIsAtLeast(48.dp)
        assertNoOverviewData()
        assertNoDomainWrites(1)
        assertEquals(1, failedReads.get())
        println("COMMUNITY_TAB_ERROR_ORIGINAL_OK")
        assertAllTenTabs()
        tab("OVERVIEW").assertIsDisplayed().assertIsSelected()
        repaired.set(true)
        retry.performClick()
        await(routeCaptions.getValue("OVERVIEW")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(message, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Повторить чтение").assertDoesNotExist()
        assertAllTenTabs()
        assertNoDomainWrites(2)
        println("COMMUNITY_TAB_ERROR_RETRY_OK")
    }

    @Test fun railHasAccessibleEndpointControlAndUnclippedEndpoints() {
        println("COMMUNITY_CONTEXT_BEGIN rail")
        render { CommunityLoadResult.Success(initial) }
        await(routeCaptions.getValue("OVERVIEW")).assertExists()
        assertAllTenTabs()
        println("COMMUNITY_TAB_RAIL_ORIGINAL_OK")
        val control = compose.onNodeWithTag("community-swiss-tabs-scroll")
            .performScrollTo().assertIsDisplayed().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        control.assertContentDescriptionEquals("Последние разделы")
        assertFullyWithinRail(tab("OVERVIEW"), control)
        control.performClick()
        compose.waitForIdle()
        control.assertContentDescriptionEquals("Первые разделы")
        assertFullyWithinRail(tab("PRIVACY"), control)
        control.performClick()
        compose.waitForIdle()
        control.assertContentDescriptionEquals("Последние разделы")
        assertFullyWithinRail(tab("OVERVIEW"), control)
        assertNoDomainWrites(1)
        println("COMMUNITY_TAB_SCROLL_CONTROL_OK")
    }

    @Test fun everyExistingTabReachesItsRealLocalSection() {
        println("COMMUNITY_CONTEXT_BEGIN routes")
        render { CommunityLoadResult.Success(initial) }
        await(routeCaptions.getValue("OVERVIEW")).assertExists()
        assertAllTenTabs()
        for ((key, caption) in routeCaptions) {
            val node = tab(key).performScrollTo().assertIsDisplayed()
                .assertHasClickAction().assertHeightIsAtLeast(48.dp)
            node.performClick()
            await(caption).performScrollTo().assertIsDisplayed()
            tab(key).assertIsSelected()
        }
        assertNoDomainWrites(1)
        println("COMMUNITY_TAB_ALL_LOCAL_ROUTES_OK count=10")
    }

    private fun render(read: (Int) -> CommunityLoadResult) {
        val ctx = compose.activity.applicationContext
        val storage = object : CommunityStorage {
            override fun load() = read(reads.incrementAndGet())
            override fun update(transform: (CommunitySnapshot) -> CommunitySnapshot): CommunityWriteResult {
                val candidate = transform(initial)
                if (candidate == initial) {
                    initializes.incrementAndGet()
                    return CommunityWriteResult.Saved(initial)
                }
                otherWrites.incrementAndGet()
                error("Unexpected domain mutation in synthetic community fixture")
            }
        }
        val repository = CommunityRepository(storage, CommunityPhotoStore(ctx))
        val appearance = AppearanceSettings(
            basePalette = AppearanceBasePalette.SWISS,
            iconStyle = AppearanceIconStyle.OUTLINE,
            glassMode = AppearanceGlassMode.OFF,
            glassIntensity = 0,
            cardShape = AppearanceCardShape.ROUNDED,
            density = AppearanceDensity.COMPACT,
            motion = AppearanceMotion.OFF
        )
        compose.setContent {
            androidx.compose.runtime.DisposableEffect(Unit) {
                activeCompositions.incrementAndGet()
                onDispose { activeCompositions.decrementAndGet() }
            }
            androidx.compose.runtime.SideEffect { compositionApplies.incrementAndGet() }
            DikoraAppearanceTheme(darkTheme = false, appearance = appearance) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS, LocalCommunityContinuationWitness provides true) {
                    CommunityScreen(repository, emptyList(), emptyList(), onBack = {})
                }
            }
        }
    }

    private fun await(text: String): SemanticsNodeInteraction {
        val matcher = hasText(text)
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun tab(key: String) = compose.onNodeWithTag("community-section-$key")

    private fun assertAllTenTabs() {
        assertEquals(10, routeCaptions.size)
        val matcher = routeCaptions.keys.map { hasTestTag("community-section-$it") }.reduce { a, b -> a or b }
        compose.onAllNodes(matcher).assertCountEquals(10)
        for (key in routeCaptions.keys) {
            tab(key).assertExists().assertHasClickAction()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        }
    }

    private fun assertNoOverviewData() {
        compose.onNodeWithTag("community-swiss-photo", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("community-create-draft").assertDoesNotExist()
        compose.onNodeWithTag("community-metric-drafts", useUnmergedTree = true).assertDoesNotExist()
    }

    private fun assertFullyWithinRail(node: SemanticsNodeInteraction, control: SemanticsNodeInteraction) {
        node.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val tab = node.getUnclippedBoundsInRoot()
        val edge = control.getUnclippedBoundsInRoot()
        // The text is in Russian LTR, and the 18dp page gutter is existing reference geometry.
        // Do not let a clipping-aware accessibility rectangle stand in for the actual tab bounds.
        assertTrue("endpoint tab leaves the rail's left margin", tab.left.value >= 17f)
        assertTrue("endpoint tab overlaps scroll button", tab.right <= edge.left + 1.dp)
    }

    private fun assertNoDomainWrites(expected: Int) {
        assertEquals(expected, initializes.get())
        assertEquals(expected, reads.get())
        assertEquals(0, otherWrites.get())
    }
}
