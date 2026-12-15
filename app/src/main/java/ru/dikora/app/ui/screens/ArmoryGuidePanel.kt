package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.armory.*

@Composable
internal fun ArmoryGuidePanel() {
    val clipboard = LocalClipboardManager.current
    var topic by remember { mutableStateOf(ArmoryGuideTopic.ALL) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptySet<ArmorySafetyCheck>()) }
    Text("ARMORY · безопасность и знания", style = MaterialTheme.typography.titleLarge)
    Text("Материалы для общего ознакомления. Справочник составлен 14.12.2026. Содержимое официальных страниц может изменяться; действующую редакцию норм проверяйте самостоятельно.")
    OutlinedTextField(query, { query = it.take(120) }, label = { Text("Поиск по справочнику") },
        singleLine = true, modifier = Modifier.fillMaxWidth())
    ArmoryGuideTopic.entries.forEach { option ->
        FilterChip(selected = topic == option, onClick = { topic = option }, label = { Text(option.label) })
    }
    val articles = searchArmoryGuide(query,topic)
    Text("Материалов: ${articles.size}")
    if (articles.isEmpty()) Text("Ничего не найдено. Измените запрос.")
    articles.forEach { article ->
        HorizontalDivider()
        Text(article.title, style = MaterialTheme.typography.titleMedium)
        Text(article.text)
        article.source?.let { url ->
            Text(url, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(url)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Копировать официальный адрес")
            }
        }
    }
    HorizontalDivider()
    Text("Личная проверка безопасности", style = MaterialTheme.typography.titleMedium)
    val (done,total) = armorySafetyReview(selected)
    Text("Отмечено: $done/$total")
    ArmorySafetyCheck.entries.forEach { item ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Checkbox(checked = item in selected, onCheckedChange = { yes ->
                selected = if (yes) selected + item else selected - item
            })
            Text(item.label, modifier = Modifier.weight(1f))
        }
    }
    OutlinedButton(onClick = { selected = emptySet() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Сбросить отметки") }
    Text("Отметки временные, не сохраняются как подтверждение соответствия закону и не гарантируют безопасность. Личные документы здесь не открываются.", style = MaterialTheme.typography.bodySmall)
}
