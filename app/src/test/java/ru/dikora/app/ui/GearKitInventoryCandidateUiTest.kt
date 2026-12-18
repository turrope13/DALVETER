package ru.dikora.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.*
import ru.dikora.app.ui.screens.GearKitInventoryCandidateRow
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GearKitInventoryCandidateUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun filteredCandidateDoesNotHideRepairWhenPositiveStockQuantityChanges() {
        val headlamp = item("known-id", "Налобный фонарь")
        val filteredOut = item("other-id", "Карта")
        val rows = mutableStateOf(listOf(headlamp, filteredOut))
        val picked = mutableStateOf(emptySet<String>())
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Column {
                    filterGear(rows.value, query = "фонарь").forEach { item ->
                        GearKitInventoryCandidateRow(item, item.id in picked.value) {
                            picked.value = if (it) picked.value + item.id else picked.value - item.id
                        }
                    }
                }
            }
        }
        compose.onNodeWithText(headlamp.name).assertExists()
        compose.onNodeWithText(filteredOut.name).assertDoesNotExist()
        compose.onNode(isToggleable()).performClick().assertIsOn()
        compose.runOnIdle {
            assertEquals(setOf(headlamp.id), picked.value)
            rows.value = listOf(headlamp.copy(quantity = 3, condition = GearCondition.REPAIR), filteredOut)
        }
        compose.onNodeWithText(GearCondition.REPAIR.label, substring = true).assertExists()
        compose.onNodeWithText("Учтено: 3 шт.", substring = true).assertExists()
        compose.onNode(isToggleable()).assertIsOn().performClick().assertIsOff()
        compose.runOnIdle { assertEquals(emptySet<String>(), picked.value) }
    }

    @Test fun eachCandidateExposesOneNamedCheckboxWithStateAtDoubleTextSize() {
        val named = item("inventory-a", "Налобный фонарь")
        val other = item("inventory-b", "Карта")
        val picked = showSelectableRows(named, other)
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
        val toggle = compose.onNode(hasText(named.name) and isToggleable() and role)
        toggle.assertExists().assertIsOff().performClick().assertIsOn()
        compose.onAllNodes(isToggleable(), useUnmergedTree = true).assertCountEquals(2)
        compose.onNode(hasText(other.name) and isToggleable() and role).assertIsOff()
        compose.runOnIdle { assertEquals(setOf(named.id), picked.value) }
    }

    @Test fun tappingTheItemLabelSelectsItsInventoryId() {
        val named = item("inventory-a", "Налобный фонарь")
        val other = item("inventory-b", "Карта")
        val picked = showSelectableRows(named, other)
        compose.onNodeWithText(named.name, useUnmergedTree = true).performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(setOf(named.id), picked.value) }
    }

    private fun showSelectableRows(vararg rows: GearItem): androidx.compose.runtime.MutableState<Set<String>> {
        val picked = mutableStateOf(emptySet<String>())
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column {
                        rows.forEach { item ->
                            GearKitInventoryCandidateRow(item, item.id in picked.value) {
                                picked.value = if (it) picked.value + item.id else picked.value - item.id
                            }
                        }
                    }
                }
            }
        }
        return picked
    }

    private fun item(id: String, name: String) = GearItem(id, name, GearCategory.CAMPING, GearDirection.UNIVERSAL,
        null, null, null, null, GearCondition.GOOD, null, 2, "", "", 1L, 1L)
}
