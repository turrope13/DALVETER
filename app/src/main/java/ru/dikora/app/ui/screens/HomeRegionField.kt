package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.profile.FishingOfficialSources
import ru.dikora.app.data.profile.HomeRegionCatalog
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

@Composable
internal fun HomeRegionField(
    selectedId: String?, enabled: Boolean, onSelect: (String?) -> Unit, onboarding: Boolean = false,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val current = HomeRegionCatalog.find(selectedId)
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val controlShape = RoundedCornerShape(DalveterRadius.control)
    Column(verticalArrangement = Arrangement.spacedBy(DalveterSpacing.xs)) {
        Text(
            text = "Мой регион",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (onboarding) MaterialTheme.colorScheme.onBackground else tokens.ink,
        )
        OutlinedButton(
            onClick = { open = true },
            enabled = enabled,
            shape = controlShape,
            border = BorderStroke(DalveterStroke.contour, surfaces.cardContour),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = surfaces.cardSubtle,
                contentColor = tokens.ink,
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).testTag("home-region-picker"),
        ) {
            Text(
                text = current?.name ?: "Выбрать регион",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (onboarding) {
            Text(
                text = "Можно указать позже в профиле. Геолокация не нужна.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!onboarding) FishingSourcesField(current?.id)
    }
    if (open) {
        var query by rememberSaveable { mutableStateOf("") }
        val results = remember(query) { HomeRegionCatalog.search(query) }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Выберите свой регион") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(80) },
                        label = { Text("Поиск региона") },
                        singleLine = true,
                        shape = controlShape,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (results.isEmpty()) Text("Регионы не найдены")
                    else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                        items(results, key = { it.id }) { region ->
                            TextButton(
                                onClick = { open = false; onSelect(region.id) },
                                enabled = enabled,
                                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).testTag("home-region-${region.id}"),
                            ) {
                                Text(if (region.id == selectedId) "${region.name} · выбран" else region.name, Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            },
            dismissButton = {
                if (current != null) TextButton(onClick = { open = false; onSelect(null) }, enabled = enabled) {
                    Text("Не указывать регион")
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Закрыть") } },
        )
    }
}

@Composable
private fun FishingSourcesField(regionId: String?) {
    var expanded by rememberSaveable(regionId) { mutableStateOf(false) }
    var linkFailed by remember(regionId) { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    OutlinedButton(
        onClick = { expanded = !expanded; linkFailed = false },
        shape = RoundedCornerShape(DalveterRadius.control),
        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.accentText),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget),
    ) {
        Text(
            text = if (expanded) "Скрыть официальные источники" else "Официальные источники по рыболовству",
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start,
            fontWeight = FontWeight.SemiBold,
        )
    }
    if (expanded) {
        Text(
            text = "Приложение не определяет правила для конкретного водоёма. Перед выездом проверьте актуальные требования в официальных источниках.",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.mutedInk,
        )
        FishingOfficialSources.forRegion(regionId).forEach { source ->
            TextButton(
                onClick = {
                    linkFailed = try {
                        uriHandler.openUri(source.url)
                        false
                    } catch (_: IllegalArgumentException) {
                        true
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget),
            ) {
                Text(source.label, Modifier.fillMaxWidth())
            }
        }
        if (linkFailed) {
            Text("Не удалось открыть ссылку. Проверьте, установлен ли браузер.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
