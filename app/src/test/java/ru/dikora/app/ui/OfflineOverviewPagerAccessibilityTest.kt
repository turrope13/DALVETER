package ru.dikora.app.ui
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.core.offlinePage
import ru.dikora.app.ui.screens.OverviewPager
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h760dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OfflineOverviewPagerAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun sectionNamesDistinguishControlsAndEachPageChangesIndependentlyAtDoubleFont() {
        val favoritePage = mutableIntStateOf(0)
        val placePage = mutableIntStateOf(0)
        val favoriteCalls = mutableListOf<Int>()
        val placeCalls = mutableListOf<Int>()
        val records = (1..9).toList()
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.width(300.dp)) {
                        OverviewPager("Избранное", offlinePage(records, favoritePage.intValue)) {
                            favoriteCalls += it
                            favoritePage.intValue = it
                        }
                        OverviewPager("Сохранённые места", offlinePage(records, placePage.intValue)) {
                            placeCalls += it
                            placePage.intValue = it
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("Избранное · 9").assertIsDisplayed()
        compose.onNodeWithText("Сохранённые места · 9").assertIsDisplayed()
        val live = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        val favoritePrev = compose.onNodeWithContentDescription("Избранное: предыдущая страница")
        val favoriteNext = compose.onNodeWithContentDescription("Избранное: следующая страница")
        val placePrev = compose.onNodeWithContentDescription("Сохранённые места: предыдущая страница")
        val placeNext = compose.onNodeWithContentDescription("Сохранённые места: следующая страница")
        favoriteNext.assertIsDisplayed().assertIsEnabled()
        placeNext.assertIsDisplayed().assertIsEnabled()
        favoritePrev.assertIsNotEnabled()
        placePrev.assertIsNotEnabled()
        compose.onNodeWithContentDescription("Избранное: страница 1 из 2").assert(live)
        compose.onNodeWithContentDescription("Сохранённые места: страница 1 из 2").assert(live)
        favoriteNext.performClick().assertIsNotEnabled()
        favoritePrev.assertIsEnabled()
        placePrev.assertIsNotEnabled()
        compose.onNodeWithContentDescription("Избранное: страница 2 из 2").assert(live)
        compose.onNodeWithContentDescription("Сохранённые места: страница 1 из 2").assert(live)
        placeNext.performClick().assertIsNotEnabled()
        favoritePrev.performClick()
        compose.onNodeWithContentDescription("Избранное: страница 1 из 2").assert(live)
        compose.onNodeWithContentDescription("Сохранённые места: страница 2 из 2").assert(live)
        compose.onAllNodes(live).assertCountEquals(2)
        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        compose.onNodeWithText("Избранное · 9").assert(heading)
        compose.onNodeWithText("Сохранённые места · 9").assert(heading)
        compose.runOnIdle {
            assertEquals(listOf(1, 0), favoriteCalls)
            assertEquals(listOf(1), placeCalls)
        }
    }
}
