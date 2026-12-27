package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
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
        val message = "Синтетическая ошибка чтения COMMUNITY"
        render { attempt ->
            if (attempt == 1) CommunityLoadResult.Failure(message)
            else CommunityLoadResult.Success(initial)
        }
        await(message).assertIsDisplayed()
        val retry = await("Повторить чтение").assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
        assertNoOverviewData()
        println("COMMUNITY_TAB_ERROR_ORIGINAL_OK")
        assertAllTenTabs()
        tab("OVERVIEW").assertIsDisplayed().assertIsSelected()
        assertNoDomainWrites(1)
        retry.performClick()
        await(routeCaptions.getValue("OVERVIEW")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(message).assertDoesNotExist()
        compose.onNodeWithText("Повторить чтение").assertDoesNotExist()
        assertAllTenTabs()
        assertNoDomainWrites(2)
        println("COMMUNITY_TAB_ERROR_RETRY_OK")
    }

    @Test fun railHasAccessibleEndpointControlAndUnclippedEndpoints() {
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
            DikoraAppearanceTheme(darkTheme = false, appearance = appearance) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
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
