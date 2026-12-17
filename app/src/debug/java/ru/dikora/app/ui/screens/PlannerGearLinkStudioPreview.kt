package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.ui.theme.DikoraTheme

@Preview(name = "Planner kits / light", widthDp = 360, locale = "ru")
@Composable
private fun PlannerGearLinkEditorPreview() = PlannerGearLinkPreviewState(false)

@Preview(name = "Planner kits / dark / 200%", widthDp = 360, locale = "ru", fontScale = 2f)
@Composable
private fun PlannerGearLinkEditorLargePreview() = PlannerGearLinkPreviewState(true)

@Composable
private fun PlannerGearLinkPreviewState(dark: Boolean) {
    DikoraTheme(darkTheme = dark) {
        Surface {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                PlannerKitLinkEditor(
                    kits = listOf(
                        GearKit("preview-hike", "Поход выходного дня", listOf("preview-lamp"), false),
                        GearKit("preview-camp", "Летний лагерь", emptyList(), false)
                    ),
                    selectedKitIds = listOf("preview-hike", "preview-unavailable"),
                    catalogReady = true,
                    saving = false,
                    onSelectionChanged = {}
                )
            }
        }
    }
}
