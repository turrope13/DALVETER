package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w760dp-h1200dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterUiHubsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun allActionsRemainReachableWithDoubleFontAndEmptySectionsStayHidden() {
        val clicks = IntArray(5)
        val labels = listOf("Открыть карту", "Проверить снаряжение", "Погода и наблюдения", "Безопасность", "История выездов")

        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Box(Modifier.size(360.dp, 600.dp)) {
                        DalveterHubScreen(
                            title = "Тестовый раздел",
                            subtitle = "Доступные действия",
                            sections = listOf(
                                DalveterHubSection("Пустой раздел", emptyList()),
                                DalveterHubSection("Первый раздел", labels.take(2).mapIndexed { index, label ->
                                    DalveterHubAction(label, "Действие с полной подписью", Icons.Rounded.Build) { clicks[index]++ }
                                }),
                                DalveterHubSection("Второй раздел", labels.drop(2).mapIndexed { index, label ->
                                    DalveterHubAction(label, "Открыть существующую функцию", Icons.Rounded.Cloud) { clicks[index + 2]++ }
                                }),
                            ),
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("Пустой раздел").assertDoesNotExist()
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        compose.runOnIdle { assertTrue(clicks.all { it == 0 }) }
        labels.forEachIndexed { index, label ->
            compose.onNode(hasText(label) and hasClickAction() and role).performScrollTo()
                .assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
            compose.runOnIdle {
                assertEquals(1, clicks[index])
                assertEquals(index + 1, clicks.sum())
            }
        }
    }

    @Test fun twoColumnTilesHaveEqualMeasuredBoundsAndOddTileUsesFullWidth() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraTheme(darkTheme = true) {
                    Box(Modifier.size(360.dp, 600.dp)) {
                        DalveterHubScreen(
                            title = "Инструменты",
                            sections = listOf(DalveterHubSection("Подготовка", listOf(
                                DalveterHubAction("Карта", "Открыть карту", Icons.Rounded.Build) {},
                                DalveterHubAction("Длинная подпись инструмента", "Подробное описание существующей функции", Icons.Rounded.Cloud) {},
                                DalveterHubAction("Следующий раздел", null, Icons.Rounded.Build) {},
                            ))),
                        )
                    }
                }
            }
        }
        val first = compose.onNodeWithTag("dalveter-hub-section-0-action-0").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val second = compose.onNodeWithTag("dalveter-hub-section-0-action-1").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(first.width, second.width, 1f)
        assertEquals(first.height, second.height, 1f)
        assertEquals(first.top, second.top, 1f)
        assertTrue(second.left > first.left)
        val last = compose.onNodeWithTag("dalveter-hub-section-0-action-2").performScrollTo().assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(last.width > first.width * 1.9f)
    }

    @Test fun toolsWithoutOptionalRoutesDoNotAdvertiseUnavailableDirectActions() {
        var opens = 0
        val ignore: () -> Unit = {}
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                ToolsHubScreen(
                    onOpenCatalog = { opens++ },
                    onOpenKnowledge = ignore,
                    onOpenAi = ignore,
                    onOpenGear = ignore,
                    onOpenSafety = ignore,
                    onOpenWeather = ignore,
                    onOpenOfflineCenter = ignore,
                )
            }
        }
        compose.onNodeWithText("Карта и места").assertDoesNotExist()
        compose.onNodeWithText("Полевые расчёты").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, opens) }
        compose.onNode(hasText("Каталог инструментов") and hasClickAction()).performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, opens) }
    }
    @Test fun outingSegmentsSwitchVisibleActionsAndRestoreSelectionAtDoubleFontSize() {
        var diaryOpens = 0
        var otherOpens = 0
        val ignored: () -> Unit = { otherOpens++ }
        val restore = StateRestorationTester(compose)
        restore.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Box(Modifier.size(360.dp, 600.dp)) {
                        OutingHubScreen(
                            onOpenDiary = { diaryOpens++ },
                            onCreateOuting = ignored,
                            onOpenPlanner = ignored,
                            onCreatePlan = ignored,
                            onOpenFieldMode = ignored,
                            onOpenGear = ignored,
                            onOpenSafety = ignored,
                            onOpenWeather = ignored,
                        )
                    }
                }
            }
        }
        val planned = compose.onNodeWithTag("dalveter-outing-segment-planned")
        val active = compose.onNodeWithTag("dalveter-outing-segment-active")
        val history = compose.onNodeWithTag("dalveter-outing-segment-history")
        planned.performScrollTo().assertIsDisplayed().assertIsSelected().assertHeightIsAtLeast(48.dp)
        active.assertIsNotSelected()
        compose.onNodeWithText("Мои планы").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Дневник выезда").assertDoesNotExist()
        active.performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        compose.onNodeWithText("Мои планы").assertDoesNotExist()
        compose.onNodeWithText("Дневник выезда").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, diaryOpens); assertEquals(0, otherOpens) }
        history.performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        compose.onNodeWithText("Дневник выезда").assertDoesNotExist()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("dalveter-outing-segment-history").assertIsSelected()
        compose.onNodeWithText("Мои планы").assertDoesNotExist()
        compose.onNode(hasText("История и статистика") and hasClickAction())
            .performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, diaryOpens); assertEquals(0, otherOpens) }
    }


    @Test fun toolSearchFiltersActualDestinationsAndClearsWithoutOpeningAnything() {
        var weather = 0
        var other = 0
        val ignored: () -> Unit = { other++ }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Box(Modifier.size(360.dp, 600.dp)) {
                        ToolsHubScreen(ignored, ignored, ignored, ignored, ignored, { weather++ }, ignored)
                    }
                }
            }
        }
        val search = compose.onNodeWithTag("dalveter-hub-tools-search")
        search.performScrollTo().performTextInput("  пОгОдА  ")
        compose.onNodeWithText("Снаряжение").assertDoesNotExist()
        compose.onNodeWithText("Каталог инструментов").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, weather); assertEquals(0, other) }
        compose.onNode(hasText("Прогноз и небесные явления") and hasClickAction())
            .performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, weather); assertEquals(0, other) }
        search.performScrollTo().performTextReplacement("ZZZ-no-match")
        compose.onNodeWithText("Прогноз и небесные явления").assertDoesNotExist()
        compose.onNodeWithText("Ничего не найдено").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("dalveter-hub-tools-clear-search").performScrollTo().performClick()
        compose.onNode(hasText("Снаряжение") and hasClickAction()).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ничего не найдено").assertDoesNotExist()
    }

    @Test fun moreSearchRestoresQueryAndOnlyTheChosenActualActionOpens() {
        var backup = 0
        var other = 0
        val ignored: () -> Unit = { other++ }
        val restore = StateRestorationTester(compose)
        restore.setContent {
            DikoraTheme(darkTheme = true) {
                Box(Modifier.size(360.dp, 600.dp)) {
                    MoreHubScreen(ignored, ignored, ignored, ignored, ignored, { backup++ }, ignored)
                }
            }
        }
        compose.onNodeWithTag("dalveter-hub-more-search").performScrollTo().performTextInput("РЕЗЕРВНОЕ")
        compose.onNodeWithText("Личный профиль").assertDoesNotExist()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Личный профиль").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, backup); assertEquals(0, other) }
        compose.onNode(hasText("Резервное копирование") and hasClickAction()).performScrollTo()
            .assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, backup); assertEquals(0, other) }
    }

    @Test fun localToolFavoritesCanBePinnedFilteredRestoredAndRemovedWithoutOpeningRoutes() {
        var offline = 0
        var other = 0
        val ignored: () -> Unit = { other++ }
        val restore = StateRestorationTester(compose)
        restore.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraTheme(darkTheme = true) {
                    Box(Modifier.size(360.dp, 600.dp)) {
                        ToolsHubScreen(ignored, ignored, ignored, ignored, ignored, ignored, { offline++ })
                    }
                }
            }
        }
        val edit = compose.onNodeWithTag("dalveter-hub-tools-edit-favorites")
        val only = compose.onNodeWithTag("dalveter-hub-tools-only-favorites")
        edit.performScrollTo().performClick()
        val pin = compose.onNode(hasText("Закрепить: Офлайн-карты") and hasClickAction())
        pin.performScrollTo().assertHeightIsAtLeast(48.dp).performClick().assertIsOn()
        edit.performScrollTo().performClick()
        only.performScrollTo().performClick().assertIsOn()
        compose.onNodeWithText("Снаряжение").assertDoesNotExist()
        restore.emulateSavedInstanceStateRestore()
        only.assertIsOn()
        compose.onNodeWithText("Снаряжение").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, offline); assertEquals(0, other) }
        compose.onNode(hasText("Офлайн-карты") and hasClickAction()).performScrollTo()
            .assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, offline); assertEquals(0, other) }
        edit.performScrollTo().performClick()
        pin.performScrollTo().assertIsOn().performClick().assertIsOff()
        edit.performScrollTo().performClick()
        compose.onNodeWithText("Нет закреплённых инструментов").performScrollTo().assertIsDisplayed()
        only.performScrollTo().performClick().assertIsOff()
        compose.onNode(hasText("Снаряжение") and hasClickAction()).performScrollTo().assertIsDisplayed()
    }
}
