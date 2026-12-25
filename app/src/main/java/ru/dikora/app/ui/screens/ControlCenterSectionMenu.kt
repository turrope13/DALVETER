package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.core.ControlSection
import ru.dikora.app.ui.theme.DikoraFilterChip
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings

@Composable
internal fun rememberControlCenterSectionKey(): MutableState<String> =
    rememberSaveable { mutableStateOf(ControlSection.ALL.name) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ControlCenterSectionMenu(section: ControlSection, onSelect: (ControlSection) -> Unit) {
    val compact = LocalDalveterAppearanceSettings.current.density == AppearanceDensity.COMPACT
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
    ) {
        ControlSection.entries.forEach { option ->
            DikoraFilterChip(
                selected = section == option,
                onClick = { onSelect(option) },
                label = { Text(option.label) },
            )
        }
    }
}
