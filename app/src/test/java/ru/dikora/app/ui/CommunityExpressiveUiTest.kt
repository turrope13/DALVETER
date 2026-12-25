package ru.dikora.app.ui

import android.content.Context
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.community.CommunityDraft
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.CommunitySnapshot
import ru.dikora.app.data.community.CommunityStorage
import ru.dikora.app.data.community.CommunityVisibility
import ru.dikora.app.data.community.CommunityWriteResult
import ru.dikora.app.ui.screens.CommunityScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Synthetic in-memory storage permits only the initial identity update required by the real
 * repository. No draft/profile mutation, photo picker, exchange or network action is allowed. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CommunityExpressiveUiTest {
    @get:Rule val compose = createComposeRule()
    private val initializationCalls = AtomicInteger(0)
    private val rejectedUpdates = AtomicInteger(0)

    @After fun onlyIdentityInitializationWasAttempted() {
        assertEquals(1, initializationCalls.get())
        assertEquals(0, rejectedUpdates.get())
    }

    @Test fun overviewKeepsRealLocalMetricsAndBalancedCards() {
        render(390, 1f, dark = false)
        awaitText("Мастерская материалов").assertIsDisplayed()
        awaitText("Локальные материалы и подготовка · публикация в интернете не подключена").assertIsDisplayed()
        compose.onNodeWithTag("community-create-draft").assertIsDisplayed().assertIsEnabled()
            .assertHeightIsAtLeast(56.dp)
        val metrics = listOf("drafts" to "1", "prepared" to "1", "unfinished" to "1", "profile" to "0 из 5")
        val bounds = metrics.map { (key, _) ->
            compose.onNodeWithTag("community-metric-$key", useUnmergedTree = true).getUnclippedBoundsInRoot()
        }
        metrics.forEach { (key, value) ->
            val card = hasTestTag("community-metric-$key")
            compose.onNode(card, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            compose.onNode(hasText(value) and hasAnyAncestor(card), useUnmergedTree = true).assertExists()
        }
        bounds.chunked(2).forEach { pair ->
            assertEquals((pair[0].right - pair[0].left).value, (pair[1].right - pair[1].left).value, 1f)
            assertEquals(pair[0].top.value, pair[1].top.value, 1f)
            assertEquals(pair[0].bottom.value, pair[1].bottom.value, 1f)
            assertTrue(pair[0].right <= pair[1].left)
        }
        awaitText("Подписчики, просмотры и лайки не рассчитываются.", substring = true)
            .performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun preparedDraftKeepsFullLocalWarningAndWrappedReadOnlyActionsAtDoubleFont() {
        render(320, 2f, dark = true)
        val metricBounds = listOf("drafts", "prepared", "unfinished", "profile").map { key ->
            compose.onNodeWithTag("community-metric-$key", useUnmergedTree = true).getUnclippedBoundsInRoot()
        }
        assertTrue("Metrics stack at large text instead of squeezing labels",
            metricBounds.zipWithNext().all { (first, second) -> first.bottom <= second.top })
        metricBounds.forEach { assertEquals(288f, (it.right - it.left).value, 1f) }
        assertCompleteText("Незавершено", 2f)
        assertCompleteText("Подготовлено", 2f)
        val tab = compose.onNodeWithTag("community-section-READY").performScrollTo()
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        assertCompleteText("Готово к публикации", 2f)
        tab.performTouchInput { click(center) }
        awaitText("Подготовленные материалы не являются опубликованными. Перед будущим обменом повторно проверь текст, связи и фотографии.")
            .performScrollTo().assertIsDisplayed()
        awaitText("Найдено: 1 из 1").assertExists()
        awaitText(PREPARED).performScrollTo().assertIsDisplayed()
        awaitText("Только локально подготовлен. Ничего не отправлено.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(UNPREPARED).assertDoesNotExist()
        val preview = compose.onNodeWithTag("community-draft-preview").performScrollTo().assertIsDisplayed()
        val edit = compose.onNodeWithTag("community-draft-edit")
        val delete = compose.onNodeWithTag("community-draft-delete")
        val positions = listOf(preview, edit, delete).map { it.getUnclippedBoundsInRoot() }
        positions.forEachIndexed { index, a -> positions.drop(index + 1).forEach { b ->
            assertTrue("Action targets do not overlap", a.right <= b.left || b.right <= a.left ||
                a.bottom <= b.top || b.bottom <= a.top)
        } }
        assertTrue("Compact actions actually wrap", positions.zipWithNext().any { (a, b) -> a.bottom <= b.top })
        listOf(preview, edit, delete).forEach { control ->
            control.performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        assertCompleteText("Просмотр", 2f)
        assertCompleteText("Изменить", 2f)
        preview.performScrollTo().performTouchInput { click(center) }
        awaitText("Гостевой профиль не является сетевой учётной записью.").assertExists()
        compose.onNode(hasText("Закрыть") and hasClickAction()).assertIsDisplayed().performTouchInput { click(center) }
        awaitText(PREPARED).assertExists()
        compose.onNodeWithText("Гостевой профиль не является сетевой учётной записью.").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun guestProfileKeepsLocalNoticeAndPhotoAndSaveTargetsAtDoubleFont() {
        render(320, 2f, dark = false)
        compose.onNodeWithTag("community-section-PROFILE").performScrollTo().assertIsDisplayed()
            .performTouchInput { click(center) }
        awaitText("Гостевой профиль DALVETER").performScrollTo().assertIsDisplayed()
        assertCompleteText("Гостевой профиль DALVETER", 2f)
        assertCompleteText("Без регистрации · не сетевой аккаунт", 2f)
        compose.onNodeWithTag("community-guest-avatar", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed().assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(64.dp)
            .assert(hasClickAction().not())
        compose.onNodeWithTag("community-profile-photo").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("community-profile-save").performScrollTo().assertIsDisplayed().assertIsEnabled()
            .assertHeightIsAtLeast(80.dp)
        awaitText("Видимость влияет только на локальную подготовку профиля. Ни один вариант не создаёт сетевой аккаунт.")
            .performScrollTo().assertIsDisplayed()
        awaitText("Профиль хранится только на этом устройстве. Имя, регион и интересы не отправляются автоматически.")
            .performScrollTo().assertIsDisplayed()
    }

    private fun render(width: Int, font: Float, dark: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val initial = CommunitySnapshot(drafts = listOf(
            CommunityDraft(id = "unprepared-fixture", title = UNPREPARED, body = "Локальная заметка"),
            CommunityDraft(id = "prepared-fixture", title = PREPARED, body = "Локально проверенный материал",
                status = CommunityDraftStatus.READY_FOR_PUBLICATION, visibility = CommunityVisibility.PREPARED)
        ))
        val storage = object : CommunityStorage {
            override fun load() = CommunityLoadResult.Success(initial)
            override fun update(transform: (CommunitySnapshot) -> CommunitySnapshot): CommunityWriteResult {
                // The real initialize() calls update { it } once even for an existing profile.
                // Accept that exact no-op on the synthetic immutable snapshot, not any mutation.
                val candidate = transform(initial)
                if (candidate == initial && initializationCalls.compareAndSet(0, 1)) {
                    return CommunityWriteResult.Saved(initial)
                }
                rejectedUpdates.incrementAndGet()
                error("Unexpected update in synthetic layout fixture")
            }
        }
        val repository = CommunityRepository(storage, CommunityPhotoStore(context))
        var androidWidth = 0
        var androidFont = 0f
        var composeDensity = 0f
        var composeFont = 0f
        val appearance = AppearanceSettings(iconStyle = AppearanceIconStyle.ROUNDED,
            glassMode = AppearanceGlassMode.FROST, cardShape = AppearanceCardShape.ROUNDED,
            density = AppearanceDensity.COMPACT)
        compose.setContent {
            val configuration = LocalContext.current.resources.configuration
            val density = LocalDensity.current
            SideEffect {
                androidWidth = configuration.screenWidthDp
                androidFont = configuration.fontScale
                composeDensity = density.density
                composeFont = density.fontScale
            }
            DikoraAppearanceTheme(darkTheme = dark, appearance = appearance) {
                CommunityScreen(repository, emptyList(), emptyList(), onBack = {})
            }
        }
        awaitText("Мастерская материалов").assertExists()
        compose.runOnIdle {
            assertEquals(width, androidWidth)
            assertEquals(font, androidFont, 0f)
            assertEquals(1f, composeDensity, 0f)
            assertEquals(font, composeFont, 0f)
        }
    }

    private fun awaitText(text: String, substring: Boolean = false): SemanticsNodeInteraction {
        val matcher = hasText(text, substring = substring)
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun assertCompleteText(text: String, font: Float) {
        val label = compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(text, layout.layoutInput.text.text)
        assertEquals(font, layout.layoutInput.density.fontScale, 0f)
        assertTrue(layout.lineCount > 0)
        assertFalse(layout.didOverflowHeight || layout.multiParagraph.width > layout.layoutInput.constraints.maxWidth ||
            (0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals(text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
    }

    private companion object {
        const val PREPARED = "Подготовленный материал"
        const val UNPREPARED = "Незавершённый материал"
    }
}
