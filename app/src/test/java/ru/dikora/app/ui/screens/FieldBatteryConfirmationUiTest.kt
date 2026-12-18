package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.core.FieldBatteryForecast
import ru.dikora.app.data.core.fieldManualBatteryForecast
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h720dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FieldBatteryConfirmationUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun labelIsTheOnlyCheckboxAndInvalidMeasurementsCannotBeConfirmed() {
        val ending = mutableStateOf(82)
        val checked = mutableStateOf(false)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    FieldBatteryConfirmation(
                        enabled = fieldManualBatteryForecast(80, ending.value, 60, 0, true)
                            is FieldBatteryForecast.Available,
                        confirmed = checked.value,
                        onConfirm = { checked.value = it },
                    )
                }
            }
        }
        val checkbox = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
        val named = compose.onNode(checkbox and hasText("Весь интервал без зарядки, с сопоставимой нагрузкой"))
        compose.onAllNodes(checkbox).assertCountEquals(1)
        named.assertIsDisplayed().assertIsNotEnabled().assertIsOff()
        compose.runOnIdle { ending.value = 75 }
        named.assertIsEnabled().performClick().assertIsOn()
        compose.runOnIdle { ending.value = 79 }
        named.assertIsNotEnabled().assertIsOff()
    }
}
