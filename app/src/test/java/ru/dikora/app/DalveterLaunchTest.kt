package ru.dikora.app

import androidx.compose.ui.geometry.Offset
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** JVM rendering only. These images must never be presented as Android store screenshots. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterLaunchTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun capture(name: String) {
        val dir = System.getProperty("dalveter.previewDir") ?: return
        compose.runOnIdle {
            val root = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            try {
                root.draw(Canvas(bitmap))
                File(dir, "$name.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private fun enterHome() {
        compose.waitForIdle()
        compose.waitUntil(20000) { compose.onAllNodesWithText("Продолжить как гость").fetchSemanticsNodes().isNotEmpty() }
        if (System.getProperty("dalveter.previewDir") != null) { Thread.sleep(800); compose.waitForIdle() }
        capture("welcome")
        compose.onNodeWithText("Продолжить как гость").performScrollTo().performClick()
        compose.waitUntil(15000) {
            compose.onAllNodes((hasText("Главная") or hasContentDescription("Главная")) and hasAnySibling(hasText("Ещё") or hasContentDescription("Ещё")) and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun tab(title: String) = compose.onNode(
        (hasText(title) or hasContentDescription(title)) and
            hasAnySibling(
                hasText(if (title == "Ещё") "Главная" else "Ещё") or
                    hasContentDescription(if (title == "Ещё") "Главная" else "Ещё")
            ) and
            SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role,
                androidx.compose.ui.semantics.Role.Tab)
    )

    private fun hubAction(tag: String, label: String): SemanticsNodeInteraction {
        val root = hasTestTag(tag)
        compose.waitUntil(15_000) { compose.onAllNodes(root).fetchSemanticsNodes().size == 1 }
        val action = hasText(label) and hasClickAction() and hasAnyAncestor(root)
        compose.onNode(root).performScrollToNode(action)
        return compose.onNode(action).performScrollTo().assertIsDisplayed()
    }

    private fun backTo(title: String) {
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        tab(title).assertIsSelected()
    }

    @Test fun allDestinationsAndBackStack() {
        enterHome()
        listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё").forEach {
            tab(it).assertIsDisplayed().assertHasClickAction()
                .assertHeightIsAtLeast(androidx.compose.ui.unit.Dp(48f))
                .assertWidthIsAtLeast(androidx.compose.ui.unit.Dp(48f))
        }
        tab("Карта").performClick()
        tab("Карта").assertIsSelected()
        tab("Инструменты").performClick().assertIsSelected()
        hubAction("dalveter-hub-tools", "Справочник").performClick()
        compose.waitUntil(15_000) {
            compose.onAllNodes(hasTestTag("knowledge-catalogue-search") and hasClickAction()).fetchSemanticsNodes().size == 1
        }
        tab("Инструменты").assertIsSelected()
        tab("Карта").assertIsNotSelected()
        backTo("Инструменты")
        compose.onNodeWithTag("dalveter-hub-tools").assertIsDisplayed()
        backTo("Карта")
        tab("Выезд").performClick().assertIsSelected()
        hubAction("dalveter-hub-outing", "Мои планы").performClick()
        tab("Выезд").assertDoesNotExist()
        compose.onNodeWithText("Путешествия и подготовка к выездам").assertExists()
        val section = compose.onNodeWithTag("planner-section-trigger")
        section.assertIsDisplayed().assertHeightIsAtLeast(androidx.compose.ui.unit.Dp(48f)).performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("planner-section-option-CALENDAR").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("planner-section-option-CALENDAR").assertIsDisplayed().performClick()
        section.assert(hasText("Раздел: Календарь", substring = true))
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Мои путешествия").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Всего планов").assertDoesNotExist()
        capture("planner-compact")
        compose.onNodeWithText("Подробнее").performScrollTo().performClick()
        compose.onNodeWithText("Всего планов").assertExists()
        compose.onNodeWithText("Свернуть").performScrollTo().performClick()
        compose.onNodeWithText("Всего планов").assertDoesNotExist()
        backTo("Выезд")
        compose.onNodeWithTag("dalveter-hub-outing").assertIsDisplayed()
        backTo("Карта")
        tab("Ещё").performClick().assertIsSelected()
        hubAction("dalveter-hub-more", "Личный профиль").performClick()
        tab("Ещё").assertIsSelected()
        compose.onNodeWithText("Тёмная тема").assertExists()
        backTo("Ещё")
        compose.onNodeWithTag("dalveter-hub-more").assertIsDisplayed()
        backTo("Карта")
        backTo("Главная")
        tab("Ещё").performClick()
        tab("Главная").performClick()
        tab("Главная").assertIsSelected()
    }

    @Test fun outingSegmentsNavigateToRealJournalAndBackToHub() {
        enterHome()
        tab("Выезд").performClick().assertIsSelected()
        val root = hasTestTag("dalveter-hub-outing")
        compose.waitUntil(15_000) { compose.onAllNodes(root).fetchSemanticsNodes().size == 1 }
        val planned = compose.onNodeWithTag("dalveter-outing-segment-planned")
        val active = compose.onNodeWithTag("dalveter-outing-segment-active")
        val history = compose.onNodeWithTag("dalveter-outing-segment-history")
        planned.assertIsSelected()
        hubAction("dalveter-hub-outing", "Мои планы").assertExists()
        compose.onNode(hasText("Дневник выезда") and hasAnyAncestor(root)).assertDoesNotExist()
        active.performScrollTo().performClick().assertIsSelected()
        planned.assertIsNotSelected()
        compose.onNode(hasText("Мои планы") and hasAnyAncestor(root)).assertDoesNotExist()
        hubAction("dalveter-hub-outing", "Дневник выезда").performClick()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText("Выезды, наблюдения и воспоминания").fetchSemanticsNodes().isNotEmpty()
        }
        tab("Выезд").assertIsSelected()
        compose.onNode(root).assertDoesNotExist()
        backTo("Выезд")
        compose.onNode(root).assertIsDisplayed()
        // The hub may intentionally restore its selected segment; choose History explicitly.
        history.performScrollTo().performClick().assertIsSelected()
        hubAction("dalveter-hub-outing", "История и статистика").performClick()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText("Выезды, наблюдения и воспоминания").fetchSemanticsNodes().isNotEmpty()
        }
        tab("Выезд").assertIsSelected()
        backTo("Выезд")
        compose.onNode(root).assertIsDisplayed()
        backTo("Главная")
    }

    @Test fun homeMenuOpensOnTapAndBackReturnsToHome() {
        enterHome()
        val openMenuButton = compose.onNodeWithContentDescription("Открыть меню")
        val close = compose.onNodeWithContentDescription("Закрыть меню")
        close.assertIsNotDisplayed()
        openMenuButton.assertIsDisplayed().performClick()
        close.assertIsDisplayed().assertHeightIsAtLeast(androidx.compose.ui.unit.Dp(48f))
        compose.onNodeWithText("Все разделы").assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        close.assertIsNotDisplayed()
        tab("Главная").assertIsSelected()
    }

    @Test fun homeMenuShowsGroupedNavigationToolsAndSystemSections() {
        enterHome()
        compose.onNodeWithContentDescription("Открыть меню").performClick()
        compose.onNodeWithText("Все разделы").assertIsDisplayed()
        val inDrawer = hasAnyAncestor(hasTestTag("home-drawer"))
        val nav = compose.onNode(hasText("Навигация") and inDrawer).assertIsDisplayed()
        val tools = compose.onNode(hasText("Инструменты") and inDrawer).assertIsDisplayed()
        val system = compose.onNode(hasText("Системное") and inDrawer).assertIsDisplayed()
        val navY = nav.fetchSemanticsNode().positionInRoot.y
        val toolsY = tools.fetchSemanticsNode().positionInRoot.y
        val systemY = system.fetchSemanticsNode().positionInRoot.y
        assertTrue("Navigation group must precede tools", navY < toolsY)
        assertTrue("Tools group must precede system", toolsY < systemY)
        compose.onNode(hasText("Настройки") and inDrawer).performScrollTo().assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithContentDescription("Закрыть меню").assertIsNotDisplayed()
        tab("Главная").assertIsSelected()
    }

    @Test fun startupProfileAndReturn() {
        enterHome()
        capture("home")
        tab("Ещё").performClick().assertIsSelected()
        hubAction("dalveter-hub-more", "Личный профиль").performClick()
        tab("Ещё").assertIsSelected()
        compose.onNodeWithText("Тёмная тема").assertExists()
        capture("profile")
        compose.onNodeWithText("Данные и доступ").performScrollTo().performClick()
        compose.onNodeWithText("Геолокация и карта").assertExists()
        compose.onNodeWithText("Закрыть").performClick()
        compose.onNodeWithText("Тёмная тема").performScrollTo().assertIsOff().performClick()
        // The production UI updates only after the asynchronous disk write is confirmed.
        compose.waitUntil(10000) {
            compose.onAllNodes(hasText("Тёмная тема") and isOn())
                .fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText("Тёмная тема").assertIsOn()
        compose.runOnIdle {
            org.junit.Assert.assertTrue(
                "Dark theme must be persisted, not just displayed",
                ru.dikora.app.data.LocalStore(compose.activity).isDarkTheme
            )
        }
        capture("profile-night")
        tab("Главная").performClick().assertIsSelected()
        compose.waitForIdle()
        capture("home-night")
        tab("Карта").performClick()
        settleAndCapture("places-night")
    }

    private fun settleAndCapture(name: String) {
        compose.waitForIdle()
        if (System.getProperty("dalveter.previewDir") != null) { Thread.sleep(800); compose.waitForIdle() }
        capture(name)
    }

    private fun openDrawerAndTap(label: String) {
        compose.onNodeWithContentDescription("Открыть меню").performClick()
        val inDrawer = compose.onAllNodes(
            hasText(label) and hasAnyAncestor(hasTestTag("home-drawer"))
        )
        compose.waitUntil(10_000) { inDrawer.fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        inDrawer.onFirst().performClick()
    }

    /** Visual Quality V3 (§13): Places screen. */
    @Test fun screenshotPlaces() {
        enterHome()
        tab("Карта").performClick()
        settleAndCapture("places")
    }

    /** §26 BEFORE/AFTER: measure mode toggled on (control visible, no points yet).
     *  Robolectric may render the starter overview when the bundled basemap is unavailable;
     *  in that case capture the honest fallback state instead of failing the suite. */
    @Test fun screenshotPlacesMeasureMode() {
        enterHome()
        tab("Карта").performClick()
        val toggled = awaitMeasureControl()
        if (!toggled) {
            settleAndCapture("places-measure-unavailable")
            return
        }
        compose.onNodeWithContentDescription("Измерить расстояние").performClick()
        settleAndCapture("places-measure-mode")
    }

    /** §26: several measure taps; readout shows chain length when taps land on the map. */
    @Test fun screenshotPlacesMeasurePoints() {
        enterHome()
        tab("Карта").performClick()
        val toggled = awaitMeasureControl()
        if (!toggled) {
            settleAndCapture("places-measure-unavailable")
            return
        }
        compose.onNodeWithContentDescription("Измерить расстояние").performClick()
        compose.waitForIdle()
        compose.onRoot().performTouchInput {
            click(center + Offset(-80f, -140f))
        }
        compose.waitForIdle()
        compose.onRoot().performTouchInput {
            click(center + Offset(60f, -40f))
        }
        compose.waitForIdle()
        compose.onRoot().performTouchInput {
            click(center + Offset(10f, 120f))
        }
        settleAndCapture("places-measure-points")
    }

    /** Waits for the measure toggle; false = map surface not shown (starter overview). */
    private fun awaitMeasureControl(): Boolean {
        compose.waitForIdle()
        return try {
            compose.waitUntil(12000) {
                compose.onAllNodesWithContentDescription("Измерить расстояние")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            true
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            false
        }
    }

    /** §26: hourly section with TemperatureChart + WindIndicatorCard. */
    @Test fun screenshotWeatherHourly() {
        enterHome()
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("home-cta-weather").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("home-cta-weather").performClick()
        compose.waitForIdle()
        compose.waitUntil(10000) {
            compose.onAllNodes(hasText("Почасовая")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodes(hasText("Почасовая")).onFirst().performClick()
        settleAndCapture("weather-hourly")
    }

    /** §13: Knowledge / Encyclopedia screen via bottom tab. */
    @Test fun screenshotEncyclopedia() {
        enterHome()
        tab("Инструменты").performClick()
        hubAction("dalveter-hub-tools", "Справочник").performClick()
        compose.waitUntil(15_000) {
            compose.onAllNodes(hasTestTag("knowledge-catalogue-search") and hasClickAction()).fetchSemanticsNodes().size == 1
        }
        settleAndCapture("encyclopedia")
    }

    /** §13: Journal via drawer. */
    @Test fun screenshotJournal() {
        enterHome()
        openDrawerAndTap("Дневник")
        settleAndCapture("journal")
    }

    /** §13: Weather via home primary shortcut. */
    @Test fun screenshotWeather() {
        enterHome()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("home-cta-weather").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("home-cta-weather").performClick()
        settleAndCapture("weather")
    }

    /** §13: Equipment via drawer tools group. */
    @Test fun screenshotGear() {
        enterHome()
        openDrawerAndTap("Снаряжение")
        settleAndCapture("gear")
    }

    /** §13: Settings via drawer system group. */
    @Test fun screenshotSettings() {
        enterHome()
        openDrawerAndTap("Настройки")
        settleAndCapture("settings")
    }
}
