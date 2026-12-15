package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.armory.*
import java.time.LocalDate
import java.util.UUID

/** A local date register, not a registry of weapons or a legal eligibility check. */
@Composable
internal fun ArmoryDocumentsPanel(isAuthorized: () -> Boolean) {
    val context = LocalContext.current
    val store = remember(context) { AndroidArmoryDocuments(context) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var snapshot by remember { mutableStateOf<ArmorySnapshot?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    var editing by remember { mutableStateOf<UUID?>(null) }
    var kind by remember { mutableStateOf(ArmoryDocumentKind.PERMIT) }
    var end by remember { mutableStateOf("") }
    var reviewed by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ArmoryDocument?>(null) }
    var page by remember { mutableIntStateOf(0) }
    var horizon by remember { mutableIntStateOf(30) }
    var filter by remember { mutableStateOf(ArmoryFilter.ALL) }

    fun clearDraft() {
        editing = null; end = ""; reviewed = false; kind = ArmoryDocumentKind.PERMIT
    }
    fun reload() {
        if (busy || !isAuthorized()) return
        busy = true; snapshot = null; error = null; clearDraft()
        scope.launch {
            try { snapshot = withContext(Dispatchers.IO) { store.load() }; today = LocalDate.now(); page = 0 }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = "Не удалось открыть защищённый список. Записи не сбрасываются. Проверьте устройство и повторите чтение." }
            finally { busy = false }
        }
    }
    fun commit(records: List<ArmoryDocument>) {
        val before = snapshot ?: return
        if (busy || !isAuthorized()) return
        busy = true; error = null
        scope.launch {
            try {
                snapshot = withContext(Dispatchers.IO) { store.save(records, before.revision) }
                clearDraft(); today = LocalDate.now(); page = 0
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                snapshot = null
                error = "Запись не подтверждена. Перечитайте защищённый список; повреждённые записи не заменяются."
            } finally { busy = false }
        }
    }
    Text("DALVETER ARMORY · документы", style = MaterialTheme.typography.titleLarge)
    Text("Личный список дат. Не заменяет документы и не подтверждает право на охоту. Сроки вводятся самостоятельно. Горизонт 7, 30 или 90 дней — фильтр просмотра, не юридический срок.")
    OutlinedButton(onClick = { reload() }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(if (busy) "Операция…" else "Открыть / обновить список")
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    snapshot?.let { data ->
        val overview = armoryOverview(data.records,today,horizon)
        Text("Записей: ${overview.total}/64 · дата устройства: $today")
        Text("Дата прошла: ${overview.passed} · ближайшие $horizon дн.: ${overview.near}")
        Text("Дата неизвестна: ${overview.unknown} · требуют сверки: ${overview.unreviewed}")
        Text("Горизонт просмотра", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(7,30,90).forEach { days -> FilterChip(selected = horizon == days, onClick = { horizon = days; page = 0 }, label = { Text("$days дн.") }) }
        }
        ArmoryFilter.entries.forEach { option -> FilterChip(selected = filter == option, onClick = { filter = option; page = 0 }, label = { Text(option.label) }) }
        val ordered = filterArmoryDocuments(data.records,today,horizon,filter)
        val pageIndex = page.coerceIn(0, ((ordered.size - 1).coerceAtLeast(0))/8)
        if (ordered.isEmpty()) Text("Нет записей по этому фильтру.")
        else Text("Показано по фильтру: ${ordered.size}")
        ordered.drop(pageIndex * 8).take(8).forEach { doc ->
            val status = armoryDocumentStatus(doc,today)
            HorizontalDivider()
            Text("${doc.kind.label} · ${doc.id.toString().takeLast(8)}", style = MaterialTheme.typography.titleSmall)
            Text("Дата окончания: ${doc.endDate ?: "не указана"}")
            Text(when(status.deadline) {
                ArmoryDeadline.UNKNOWN -> "Срок неизвестен — проверьте документ."
                ArmoryDeadline.PASSED -> "Указанная дата прошла."
                ArmoryDeadline.TODAY -> "Указанная дата — сегодня."
                ArmoryDeadline.SOON -> "До указанной даты: ${status.days} дн."
                ArmoryDeadline.LATER -> "До указанной даты: ${status.days} дн."
            })
            Text("Личная сверка: ${doc.reviewedOn ?: "не отмечена"}" + if(status.reviewToday) " · сегодня" else " · требуется актуальная сверка")
            OutlinedButton(onClick = {
                editing = doc.id; kind = doc.kind; end = doc.endDate?.toString().orEmpty(); reviewed = false
            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Редактировать") }
            TextButton(onClick = { pendingDelete = doc }, enabled = !busy) { Text("Удалить запись") }
        }
        if (ordered.size > 8) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = { page = pageIndex - 1 }, enabled = !busy && pageIndex > 0) { Text("Назад") }
            OutlinedButton(onClick = { page = pageIndex + 1 }, enabled = !busy && (pageIndex + 1) * 8 < ordered.size) { Text("Далее") }
        }
        HorizontalDivider()
        Text(if (editing == null) "Новая запись" else "Редактирование записи", style = MaterialTheme.typography.titleMedium)
        ArmoryDocumentKind.entries.forEach { option ->
            FilterChip(selected = kind == option, onClick = { kind = option; reviewed = false }, label = { Text(option.label) }, enabled = !busy)
        }
        OutlinedTextField(end, { end = it.take(10); reviewed = false }, label = { Text("Дата окончания (ГГГГ-ММ-ДД)") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
        Text("Если дата неизвестна, оставьте поле пустым.", style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = reviewed, onCheckedChange = { reviewed = it }, enabled = !busy)
            Text("Я сверил эти сведения с документом сегодня", modifier = Modifier.weight(1f))
        }
        val date = parseArmoryDate(end)
        val valid = end.isBlank() || date != null
        val old = editing?.let { id -> data.records.singleOrNull { it.id == id } }
        Button(onClick = {
            val currentDay = LocalDate.now()
            val doc = ArmoryDocument(old?.id ?: UUID.randomUUID(),kind,date,
                if (reviewed) currentDay else if (old != null && old.kind == kind && old.endDate == date) old.reviewedOn else null)
            commit(if (old == null) data.records + doc else data.records.map { if(it.id==old.id) doc else it })
        }, enabled = !busy && valid && (old != null || data.records.size < 64), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Сохранить защищённую запись")
        }
        if (!valid) Text("Некорректная дата.", color = MaterialTheme.colorScheme.error)
        if (editing != null) OutlinedButton(onClick = { clearDraft() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Отменить редактирование") }
        OutlinedButton(onClick = { snapshot = null; clearDraft(); pendingDelete = null }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Закрыть список") }
    }
    pendingDelete?.let { doc ->
        AlertDialog(onDismissRequest = { pendingDelete = null }, properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn), title = { Text("Удалить личную запись?") },
            text = { Text("Это удалит только запись DALVETER, не официальный документ.") },
            confirmButton = { TextButton(onClick = {
                pendingDelete = null; snapshot?.let { commit(it.records.filterNot { r -> r.id == doc.id }) }
            }, enabled = !busy) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Отмена") } })
    }
    HorizontalDivider()
    Text("Сверка с официальными источниками", style = MaterialTheme.typography.titleMedium)
    listOf("ГИС ФПКО Росгвардии" to "https://fpko.rosguard.gov.ru/",
        "Госуслуги" to "https://www.gosuslugi.ru/", "Правовые акты РФ" to "https://pravo.gov.ru/").forEach { (label,url) ->
        Text(label); Text(url, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(url)) }, modifier = Modifier.fillMaxWidth()) { Text("Копировать адрес") }
    }
    Text("Данные хранятся локально в зашифрованном файле с ключом Android Keystore. Не хранятся номера документов, адреса, фото или данные оружия. При уходе приложения в фон личный список закрывается. Для экрана запрашивается системная защита от снимков. Вход защищён системной проверкой учётных данных Android; это ограничение интерфейса, не привязка ключа шифрования к проверке личности. Биометрии, облачной синхронизации и фоновых уведомлений пока нет. Для переносимой копии используйте отдельный раздел ARMORY. При удалении приложения или потере ключа записи могут стать недоступны.", style = MaterialTheme.typography.bodySmall)
}
