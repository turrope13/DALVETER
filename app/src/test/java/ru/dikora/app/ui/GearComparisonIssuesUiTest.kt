package ru.dikora.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearKitIssue
import ru.dikora.app.data.gear.GearKitIssueCause
import ru.dikora.app.ui.screens.GearComparisonIssues
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h720dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GearComparisonIssuesUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun comparisonShowsNamedCombinedCauseAndAccessibleRecoveryAtDoubleTextSize() {
        val kit = GearKit("target-kit", "Полевой", (1..10).map { "local-$it" }, false)
        val rows = mutableStateOf(listOf(GearKitIssue(1,"Налобный фонарь",
            listOf(GearKitIssueCause.OUT_OF_STOCK,GearKitIssueCause.REPAIR))) +
            (2..10).map { GearKitIssue(it,null,listOf(GearKitIssueCause.UNCONFIRMED)) })
        var openedId: String? = null
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        GearComparisonIssues("Первый комплект", kit, rows.value) { openedId = it.id }
                    }
                }
            }
        }

        val heading = hasText("Первый комплект: что проверить") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        compose.onNode(heading).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("№1 · Налобный фонарь: Нет в наличии; Требуется ремонт").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("№10 · Недоступная запись: Запись недоступна").assertDoesNotExist()
        val next = compose.onNodeWithContentDescription("Первый комплект: следующая страница замечаний")
        next.performScrollTo().performClick()
        compose.onNode(hasText("Страница 2 из 2") and SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("№10 · Недоступная запись: Запись недоступна").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("local-10", substring = true).assertDoesNotExist()

        compose.runOnIdle { rows.value = rows.value.take(1) }
        compose.onNodeWithText("№1 · Налобный фонарь: Нет в наличии; Требуется ремонт").performScrollTo().assertIsDisplayed()
        next.assertDoesNotExist()
        compose.onNodeWithContentDescription("Первый комплект: открыть комплект «Полевой» в редакторе").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("target-kit", openedId); rows.value = emptyList() }
        compose.onNode(heading).assertDoesNotExist()
    }
}
