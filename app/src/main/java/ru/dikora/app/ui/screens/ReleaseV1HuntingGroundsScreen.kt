package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.grounds.HuntingGround
import ru.dikora.app.data.grounds.HuntingGroundCatalog
import ru.dikora.app.data.grounds.HuntingGroundCoordinates
import ru.dikora.app.data.grounds.HuntingGroundPrice

/** Local operator directory; does not transmit searches or load any remote page on rendering. */
@Composable
internal fun ReleaseV1HuntingGroundsScreen(
    onOpenMap: ((String, HuntingGroundCoordinates) -> Unit)? = null,
) {
    val context = LocalContext.current.applicationContext
    val catalog = remember(context) { runCatching { HuntingGroundCatalog.load(context) }.getOrNull() }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = catalog?.entries?.firstOrNull { it.id == selectedId }
    BackHandler(enabled = selected != null) { selectedId = null }
    if (catalog == null) {
        Text("Справочник угодий сейчас недоступен. Данные не удалось прочитать.",
            modifier = Modifier.padding(16.dp))
        return
    }
    if (selected != null) {
        GroundDetails(selected, onBack = { selectedId = null }, onOpenMap = onOpenMap)
        return
    }
    val matches = remember(catalog, query) { catalog.search(query) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Угодья и хозяйства", style = MaterialTheme.typography.headlineSmall)
        Text("Начальный каталог: ${catalog.entries.size} хозяйств. Не является полным реестром.",
            style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
            value = query, onValueChange = { query = it.take(100) },
            label = { Text("Название или регион") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("v1-grounds-search"),
        )
        if (matches.isEmpty()) {
            Text("Нет совпадений в каталоге. Это не означает, что в регионе нет хозяйств.")
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(matches, key = { it.id }) { ground ->
                    Card(Modifier.fillMaxWidth().testTag("v1-ground-${ground.id}").clickable(role = Role.Button) {
                        selectedId = ground.id
                    }) {
                        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(ground.name, style = MaterialTheme.typography.titleMedium)
                            Text(ground.region, style = MaterialTheme.typography.bodyMedium)
                            val price = ground.prices.firstOrNull { it.qualifier != "HISTORICAL" }
                            Text(if (price != null) "${price.label}: ${priceText(price)} · уточнить" else "Актуальная цена не подтверждена",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroundDetails(
    ground: HuntingGround,
    onBack: () -> Unit,
    onOpenMap: ((String, HuntingGroundCoordinates) -> Unit)?,
) {
    val uriHandler = LocalUriHandler.current
    var linkFailed by remember { mutableStateOf(false) }
    fun openLink(url: String) {
        linkFailed = runCatching { uriHandler.openUri(url) }.isFailure
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp).testTag("v1-ground-back")) {
            Text("Назад к списку")
        }
        Text(ground.name, style = MaterialTheme.typography.headlineSmall)
        Text(ground.region, style = MaterialTheme.typography.titleMedium)
        Text(ground.locality)
        Text(ground.operator, style = MaterialTheme.typography.bodySmall)
        Text("Данные опубликованы хозяйством. Статус угодий в государственном реестре не подтверждён. Перед выездом уточните разрешения, границы и условия.",
            style = MaterialTheme.typography.bodySmall)
        Text("Проверено: ${ground.checkedAt}", style = MaterialTheme.typography.bodySmall)
        val point = ground.coordinates
        if (point != null) {
            Text("Офис, не граница угодья. Координаты опубликованы в контактах хозяйства.",
                style = MaterialTheme.typography.bodySmall)
        } else {
            Text("Точные координаты не подтверждены. Уточните место у хозяйства.",
                style = MaterialTheme.typography.bodySmall)
        }
        Text("Ориентировочные цены", style = MaterialTheme.typography.titleMedium)
        Text("Это не предложение о продаже и не окончательная стоимость. Возможны сборы, доплаты и изменение условий.",
            style = MaterialTheme.typography.bodySmall)
        if (ground.prices.isEmpty()) Text("Цены не опубликованы.")
        ground.prices.forEach { price ->
            Text(price.label, style = MaterialTheme.typography.titleSmall)
            Text(priceText(price))
            Text("${price.period} · проверено ${price.checkedAt}", style = MaterialTheme.typography.bodySmall)
        }
        Text("Контакты", style = MaterialTheme.typography.titleMedium)
        ground.contacts.forEach {
            SelectionContainer { Text(if (it.kind == "phone") "Телефон: ${it.value}" else "Электронная почта: ${it.value}") }
        }
        if (point != null && onOpenMap != null) {
            TextButton(
                onClick = { onOpenMap(ground.name, point) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("v1-ground-open-map"),
            ) { Text("Показать офис на карте") }
        }
        Text("Источники", style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { openLink(ground.website) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Открыть сайт хозяйства")
        }
        ground.sourceUrls.filter { it != ground.website }.forEachIndexed { index, url ->
            TextButton(onClick = { openLink(url) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Источник ${index + 2}: ${java.net.URI(url).host}")
            }
        }
        if (linkFailed) Text("Не удалось открыть источник. Проверьте браузер и подключение.")
        Spacer(Modifier.height(16.dp))
    }
}

private fun priceText(price: HuntingGroundPrice): String {
    val amount = price.amountRub.toString().reversed().chunked(3).joinToString(" ").reversed()
    val prefix = when (price.qualifier) {
        "FROM" -> "от "
        "HISTORICAL" -> "Архивная цена: "
        else -> ""
    }
    return "$prefix$amount ₽ / ${price.unit}"
}
