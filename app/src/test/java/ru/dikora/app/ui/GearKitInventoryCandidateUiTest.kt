package ru.dikora.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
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

    private fun item(id: String, name: String) = GearItem(id, name, GearCategory.CAMPING, GearDirection.UNIVERSAL,
        null, null, null, null, GearCondition.GOOD, null, 2, "", "", 1L, 1L)
}
