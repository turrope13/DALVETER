package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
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
    var mchsCredits by rememberSaveable { mutableStateOf(false) }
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
    var group by rememberSaveable { mutableStateOf<CreditGroup?>(null) }
    val current = group
    var entries by remember(current) { mutableStateOf<List<Credit>?>(null) }
    var loadError by remember(current) { mutableStateOf(false) }
    LaunchedEffect(current) {
        if (current != null) {
            try {
                entries = withContext(Dispatchers.IO) { assets.loadCredits(current) }
            } catch (_: IOException) {
                loadError = true
            } catch (_: org.json.JSONException) {
                loadError = true
            }
        }
    }
    val back: () -> Unit = {
        when {
            selected != null -> selected = null
            mchsCredits -> mchsCredits = false
            current != null -> group = null
            else -> onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = back,
        title = { Text(selected?.let { licenseTitles[it] } ?: current?.title
            ?: if (mchsCredits) "Лента МЧС" else "Лицензии и авторство",
            style = MaterialTheme.typography.titleMedium) },
        text = {
            key(current, selected, mchsCredits) {
                val area = Modifier.fillMaxWidth().heightIn(max = 440.dp)
                when {
                    selected != null -> Column(area.verticalScroll(rememberScrollState())) {
                        when {
                            readError -> Text("Не удалось прочитать файл лицензии.")
                            body == null -> Text("Читаем текст лицензии…")
                            else -> androidx.compose.foundation.text.selection.SelectionContainer {
                                Text(body.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    mchsCredits -> Column(area.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("МЧС России · официальные сообщения (RSS)", style = MaterialTheme.typography.titleSmall)
                        Text("Заголовки и даты публикаций приводятся с указанием ведомства и ссылкой на оригинал. Лента не заменяет экстренные оповещения.", style = MaterialTheme.typography.bodySmall)
                        CreditLink("Центральная RSS-лента", "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/rss")
                        CreditLink("RSS Главного управления МЧС России по Республике Татарстан", "https://16.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/rss")
                        CreditLink("RSS Главного управления МЧС России по Московской области", "https://50.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/rss")
                        CreditLink("Условия использования МЧС России", "https://mchs.gov.ru/chek-listy/informaciya-o-sayte/ob-ispolzovanii-informacii-sayta-i-obrabotke-personalnyh-dannyh")
                        CreditLink("CC BY 4.0", "https://creativecommons.org/licenses/by/4.0/")
                    }
                    current == null -> Column(area.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CreditGroup.entries.forEach { category ->
                            DikoraSecondaryButton(onClick = { group = category },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .testTag("credits-${category.name}")) { Text(category.title) }
                        }
                        DikoraSecondaryButton(onClick = { mchsCredits = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("credits-mchs-news")) { Text("Лента МЧС") }
                    }
                    else -> LazyColumn(area.testTag("credit-list"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (listError || loadError) item { Text("Не удалось прочитать часть источников.") }
                        if (!loadError && entries == null) item { Text("Читаем локальные ресурсы…") }
                        items(available.orEmpty().filter { licenseGroup(it) == current }) { file ->
                            DikoraSecondaryButton(onClick = { selected = file },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text(licenseTitles.getValue(file))
                            }
                        }
                        if (current.title == "Погода и астрономия") item {
                            Column {
                                Text("Ощущаемая температура · расчёт охлаждения ветром", style = MaterialTheme.typography.titleSmall)
                                Text("Знак ≈ означает локальную оценку по температуре воздуха и ветру на высоте 10 м. Показатель рассчитывается только для подходящих холодных условий; это не измерение и не исходное поле прогноза.", style = MaterialTheme.typography.bodySmall)
                                CreditLink("Формула (Environment and Climate Change Canada)", "https://climate.weather.gc.ca/glossary_e.html")
                                CreditLink("Границы применимости (NOAA NWS)", "https://www.weather.gov/safety/cold-faqs")
                                HorizontalDivider()
                            }
                        }
                        items(entries.orEmpty()) { entry ->
                            Column {
                                Text(entry.title, style = MaterialTheme.typography.titleSmall)
                                Text(entry.note, style = MaterialTheme.typography.bodySmall)
                                CreditLink("Источник", entry.url)
                                CreditLink(entry.licenseLabel, entry.license)
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = onDismiss) { Text("Закрыть") } },
        dismissButton = {
            if (current != null || mchsCredits) TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = back) {
                Text(if (selected != null) "К списку" else "Назад")
            }
        }
    )
}

@Composable
private fun CreditLink(label: String, url: String) {
    if (!url.startsWith("https://")) return
    val handler = LocalUriHandler.current
    var failed by remember(url) { mutableStateOf(false) }
    TextButton(onClick = { failed = runCatching { handler.openUri(url) }.isFailure },
        modifier = Modifier.heightIn(min = 48.dp)) {
        Text("$label · ${android.net.Uri.parse(url).host}")
    }
    if (failed) androidx.compose.foundation.text.selection.SelectionContainer { Text(url) }
}
