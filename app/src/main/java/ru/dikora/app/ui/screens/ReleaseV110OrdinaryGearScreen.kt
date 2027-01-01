package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.gear.*
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterSpacing

private const val UNCERTAIN_GEAR = "Сохранение не подтверждено. Запись могла измениться. Проверьте обновлённый каталог перед повтором."
private data class OrdinaryGearEditor(val original: GearItem?, val kitIds: Set<String>)

private fun ordinary(item: GearItem) =
    item.category != GearCategory.WEAPON_GEAR && item.category != GearCategory.OPTICS

private fun canonicalHiddenFields(item: GearItem): Boolean =
    item.brand == item.brand?.trim()?.takeIf(String::isNotEmpty) &&
        item.model == item.model?.trim()?.takeIf(String::isNotEmpty) &&
        item.description == item.description.trim() && item.notes == item.notes.trim() &&
        (item.purchasedAt == null || item.purchasedAt > 0L)

/** Small local inventory inside Preparation; existing records and kits are never recreated. */
@Composable
internal fun ReleaseV110OrdinaryGearScreen(
    repository: GearRepository,
    busy: MutableState<Boolean>,
    notice: MutableState<String?>,
    onDraftDirtyChanged: (Boolean) -> Unit = {},
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<GearSnapshot?>(null) }
    var reading by remember { mutableStateOf(true) }
    // Never restore/replay an uncommitted editor after process or screen recreation.
    var editor by remember { mutableStateOf<OrdinaryGearEditor?>(null) }
    var name by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var discardConfirm by remember { mutableStateOf(false) }
    val latestDirtyCallback by rememberUpdatedState(onDraftDirtyChanged)
    DisposableEffect(Unit) { onDispose { latestDirtyCallback(false) } }
    fun dirty(): Boolean = editor?.let { current ->
        name != current.original?.name.orEmpty() || quantity != (current.original?.quantity?.toString() ?: "1")
    } == true
    fun notifyDirty() { latestDirtyCallback(dirty()) }
    fun closeEditor() {
        editor = null; name = ""; quantity = "1"; discardConfirm = false
        latestDirtyCallback(false)
    }
    val uncertain = notice.value == UNCERTAIN_GEAR

    suspend fun readSnapshot(): GearSnapshot? = try {
        (withContext(Dispatchers.IO) { repository.load() } as? GearLoadResult.Success)?.snapshot
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    LaunchedEffect(repository) {
        snapshot = readSnapshot()
        reading = false
    }

    fun open(item: GearItem?) {
        val current = snapshot ?: return
        if (busy.value || reading || editor != null) return
        if (item != null && (!ordinary(item) || !canonicalHiddenFields(item))) return
        editor = OrdinaryGearEditor(item, current.kits.filter { item != null && item.id in it.itemIds }.mapTo(mutableSetOf()) { it.id })
        name = item?.name.orEmpty()
        quantity = item?.quantity?.toString() ?: "1"
        discardConfirm = false
        notifyDirty()
    }

    fun back() {
        if (busy.value) return
        if (discardConfirm) { discardConfirm = false; return }
        if (editor == null) onBack()
        else if (dirty()) discardConfirm = true
        else closeEditor()
    }
    BackHandler { back() }

    val parsed = quantity.toIntOrNull()?.takeIf { it >= 0 }
    val nameValid = name.isNotBlank() && name.length <= 120 && name.none { it.isISOControl() }

    fun save() {
        val request = editor ?: return
        val count = quantity.toIntOrNull()?.takeIf { it >= 0 } ?: return
        if (busy.value || reading || snapshot == null || !nameValid || discardConfirm) return
        val old = request.original
        if (old != null && (!ordinary(old) || !canonicalHiddenFields(old))) return
        val draft = GearDraft(
            id = old?.id, name = name, category = old?.category ?: GearCategory.OTHER,
            direction = old?.direction ?: GearDirection.UNIVERSAL,
            photoFileName = old?.photoFileName, brand = old?.brand.orEmpty(), model = old?.model.orEmpty(),
            purchasedAt = old?.purchasedAt, condition = old?.condition ?: GearCondition.GOOD,
            cost = old?.cost, quantity = count, description = old?.description.orEmpty(),
            notes = old?.notes.orEmpty(), expectedUpdatedAt = old?.updatedAt,
            expectedKitIds = old?.let { request.kitIds }, care = old?.care,
        )
        // Synchronous before launching IO. Every root/back callback reads this live state.
        busy.value = true
        notice.value = UNCERTAIN_GEAR
        closeEditor()
        scope.launch {
            try {
                val receipt = try {
                    repository.saveItem(draft, request.kitIds, newPhotoUri = null, expectedItem = old).getOrNull()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                val observed = readSnapshot()
                snapshot = observed
                val confirmed = receipt != null && observed != null && observed.items.singleOrNull { it.id == receipt.item.id } == receipt.item &&
                    observed.kits.filter { receipt.item.id in it.itemIds }.map { it.id }.toSet() == request.kitIds
                if (confirmed) notice.value = "Сохранено."
                // If not confirmed: preserve uncertainty, render actual re-read if available,
                // or disable editing until explicit refresh. Never retry a write automatically.
            } finally {
                busy.value = false
            }
        }
    }

    if (editor != null) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(DalveterSpacing.screenHorizontal)
                .testTag("v110-gear-editor"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (editor?.original == null) "Новый предмет" else "Изменить предмет",
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() })
            OutlinedTextField(name, { if (!busy.value && editor != null && !discardConfirm) { name = it; notifyDirty() } },
                enabled = !busy.value && !discardConfirm, singleLine = true,
                label = { Text("Название") }, modifier = Modifier.fillMaxWidth().testTag("v110-gear-name"))
            OutlinedTextField(quantity, { if (!busy.value && editor != null && !discardConfirm) { quantity = it; notifyDirty() } },
                enabled = !busy.value && !discardConfirm, singleLine = true,
                label = { Text("Количество") }, modifier = Modifier.fillMaxWidth().testTag("v110-gear-quantity"))
            Button(onClick = ::save, enabled = !busy.value && !discardConfirm && nameValid && parsed != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v110-gear-save")) { Text("Сохранить") }
            OutlinedButton(onClick = ::back, enabled = !busy.value,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v110-gear-cancel")) { Text("Отмена") }
        }
    } else {
        LazyColumn(
            Modifier.fillMaxSize().testTag("v110-gear-list"),
            contentPadding = PaddingValues(horizontal = DalveterSpacing.screenHorizontal, vertical = DalveterSpacing.md),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedButton(onClick = ::back, enabled = !busy.value,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v110-gear-back")) { Text("К подготовке") }
                ru.dikora.app.ui.theme.DalveterSectionHeader("Снаряжение", Modifier.padding(top = 12.dp))
            }
            if (busy.value) item { CircularProgressIndicator(modifier = Modifier.testTag("v110-gear-busy")) }
            if (!busy.value) notice.value?.let { message ->
                item { Text(message, color = if (uncertain) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("v110-gear-notice")) }
            }
            if (reading) item { Text("Чтение каталога…") }
            else if (snapshot == null) item {
                Text("Не удалось прочитать каталог. Исходные данные не изменены.")
                OutlinedButton(onClick = {
                    if (busy.value || reading) return@OutlinedButton
                    reading = true
                    scope.launch { snapshot = readSnapshot(); reading = false }
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v110-gear-refresh")) { Text("Обновить список") }
            }
            snapshot?.let { current ->
                item {
                    Button(onClick = { open(null) }, enabled = !busy.value && !reading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v110-gear-add")) { Text("Добавить") }
                }
                val shown = current.items.filter(::ordinary)
                if (shown.isEmpty()) item { ru.dikora.app.ui.theme.DalveterNoticeCard(text = "Пока нет обычных предметов снаряжения.") }
                items(shown, key = { it.id }) { item ->
                    DalveterEditorialCard {
                        Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Количество: ${item.quantity}")
                        if (canonicalHiddenFields(item)) {
                            OutlinedButton(onClick = { open(item) }, enabled = !busy.value && !reading,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v110-gear-item-${item.id}")) { Text("Изменить") }
                        } else {
                            Text("Для записи с прежним форматом доступен только просмотр.")
                        }
                    }
                }
            }
        }
    }
    if (discardConfirm && editor != null) {
        AlertDialog(
            onDismissRequest = { discardConfirm = false },
            modifier = Modifier.testTag("v110-gear-discard-dialog"),
            title = { Text("Отменить изменения?") },
            text = { Text("Несохранённое название и количество будут потеряны.") },
            confirmButton = {
                TextButton(onClick = { if (!busy.value) closeEditor() }, enabled = !busy.value,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("v110-gear-discard-confirm")) { Text("Отменить изменения") }
            },
            dismissButton = {
                TextButton(onClick = { discardConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("v110-gear-discard-continue")) { Text("Продолжить редактирование") }
            },
        )
    }
}
