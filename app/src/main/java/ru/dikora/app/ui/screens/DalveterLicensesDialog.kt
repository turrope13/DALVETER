package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import ru.dikora.app.ui.theme.DikoraSecondaryButton

private val licenseTitles = linkedMapOf(
    "manrope-ofl.txt" to "Manrope",
    "inter-ofl.txt" to "Inter",
    "golos_text_ofl.txt" to "Golos Text",
    "open-location-code-notice.txt" to "Open Location Code — авторство",
    "open-location-code-apache-2.0.txt" to "Open Location Code — лицензия",
    "sol-mit.txt" to "Sol",
    "llama-cpp-b4445-mit.txt" to "llama.cpp b4445",
    "tabler_icons_3_34_1.txt" to "Tabler Icons 3.34.1",
    "tabler_icons_3_62_0.txt" to "Tabler Icons 3.62.0",
    "phosphor_icons_2_1_1.txt" to "Phosphor Icons 2.1.1",
    "meteocons_2_0_0.txt" to "Meteocons 2.0.0",
    "material_icons_0_14_15.txt" to "Material Design Icons — лицензия",
    "material_icons_0_14_15_attribution.txt" to "Material Design Icons — авторство",
    "map_renderer_licenses_notice.txt" to "Карты — компоненты и авторство",
    "mapsforge_0_25_0_gpl.txt" to "Mapsforge 0.25.0 — GPL",
    "mapsforge_0_25_0_lgpl.txt" to "Mapsforge 0.25.0 — LGPL",
    "androidsvg_1_4_apache.txt" to "AndroidSVG 1.4 — Apache",
    "natural-earth-physical-world-110m-v1.json" to "Natural Earth 1:110m — обзорная карта и авторство"
)

@Composable
internal fun DalveterLicensesDialog(onDismiss: () -> Unit) {
    val assets = LocalContext.current.applicationContext.assets
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var available by remember { mutableStateOf<List<String>?>(null) }
    var listError by remember { mutableStateOf(false) }
    var body by remember(selected) { mutableStateOf<String?>(null) }
    var readError by remember(selected) { mutableStateOf(false) }
    LaunchedEffect(assets) {
        try {
            available = withContext(Dispatchers.IO) { assets.list("licenses").orEmpty().filter { it in licenseTitles }.sortedBy { licenseTitles[it] } }
        } catch (_: IOException) {
            listError = true
        }
    }
    LaunchedEffect(selected, available) {
        val file = selected ?: return@LaunchedEffect
        val names = available ?: return@LaunchedEffect
        if (file !in names) {
            readError = true
            return@LaunchedEffect
        }
        try {
            body = withContext(Dispatchers.IO) {
                assets.open("licenses/" + file).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        } catch (_: IOException) {
            readError = true
        }
    }
    ReferenceDialog(
        onDismissRequest = onDismiss,
        title = { Text(selected?.let { licenseTitles[it] } ?: "Лицензии и авторство") },
        text = {
            key(selected) {
                Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val names = available
                    when {
                        listError -> Text("Не удалось прочитать список лицензий.")
                        names == null -> Text("Читаем локальные ресурсы…")
                        selected == null -> {
                            ReferenceNotice("Тексты лицензий открытых компонентов, включённых в приложение.")
                            if (names.isEmpty()) ReferenceEmpty("Файлы лицензий не найдены.")
                            names.forEach { file ->
                                DikoraSecondaryButton(onClick = { selected = file }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                    Text(licenseTitles.getValue(file))
                                }
                            }
                        }
                        readError -> Text("Не удалось прочитать файл лицензии.")
                        body == null -> Text("Читаем текст лицензии…")
                        else -> androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(body.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = onDismiss) { Text("Закрыть") } },
        dismissButton = { if (selected != null) TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { selected = null }) { Text("К списку") } }
    )
}
