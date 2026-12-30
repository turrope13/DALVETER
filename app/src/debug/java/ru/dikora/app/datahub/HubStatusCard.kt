package ru.dikora.app.datahub

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

internal enum class HubPhase(val label: String) {
    LOCAL("Локальная база"), CHECKING("Идёт проверка"), AVAILABLE("Обновление доступно"),
    SUCCESS("База обновлена"), UNAVAILABLE("Пакет недоступен"), FALLBACK("Резервная версия")
}

@Composable
internal fun HubStatusCard(
    status: HubStatus, enabled: Boolean = true, deferred: Int? = null,
    phase: HubPhase = if (status.warning == null) HubPhase.LOCAL else HubPhase.FALLBACK,
    preview: HubPreview? = null, onCheck: () -> Unit
) {
    var expanded by rememberSaveable(status.version, preview?.version) { mutableStateOf(false) }
    var shown by remember(status.version, preview?.version) { mutableIntStateOf(4) }
    val action = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    val colors = MaterialTheme.colorScheme
    val details = preview?.changes ?: status.details
    Card(colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = MaterialTheme.shapes.small, color = when (phase) {
                HubPhase.FALLBACK, HubPhase.UNAVAILABLE -> colors.errorContainer
                else -> colors.secondaryContainer
            }) {
                Text(phase.label, Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.labelLarge)
            }
            Text("База · версия ${status.version}", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            Text(status.checked?.let { "Пакет проверен $it" } ?: "Обновления ещё не проверялись",
                style = MaterialTheme.typography.bodyMedium)
            Text(if (preview == null) status.changes else
                "Версия ${preview.version} · " + details.joinToString(limit = 3) { it.title })
            status.warning?.let { Text(it, color = colors.error) }
            if (phase == HubPhase.UNAVAILABLE) Text("Нет файла или проверка не пройдена. База сохранена.")
            if (deferred != null && deferred > 0) Text("На проверке у редактора · $deferred")
            if (phase == HubPhase.CHECKING) LinearProgressIndicator(Modifier.fillMaxWidth())
            Button(onClick = onCheck, enabled = enabled && phase != HubPhase.CHECKING, modifier = action) {
                Text(if (preview == null) "Проверить обновления" else "Установить версию ${preview.version}")
            }
            TextButton(onClick = { expanded = !expanded }, modifier = action) {
                Text(if (expanded) "Скрыть сведения" else "Источник и ограничения")
            }
            if (expanded) {
                Text("Только локальные материалы. Справка не разрешает охоту или рыбалку.")
                if (deferred != null && deferred > 0) Text("Неподтверждённые изменения не установлены.")
                if (preview == null) status.dates?.let { row ->
                    Text("Даты материала «${row.title}»", style = MaterialTheme.typography.titleSmall)
                    Text("Опубликовано ${row.published}")
                    Text("Источник проверен ${row.checked}")
                    Text("Действует с ${row.effective}")
                }
                if (details.isEmpty()) Text(status.source?.let { "Источник · $it" } ?: "Источники указаны в карточках")
                details.take(shown).forEach {
                    Text(it.title, style = MaterialTheme.typography.titleSmall)
                    Text("Источник · ${it.url}", style = MaterialTheme.typography.bodyMedium)
                }
                if (details.size > shown) TextButton(onClick = { shown += 4 }, modifier = action) {
                    Text("Показать ещё")
                }
            }
        }
    }
}

/** Only a local byte supplier. An explicit second action applies the exact reviewed bytes. */
@Composable
internal fun LocalHubPanel(catalog: HubCatalog, deferred: Int? = null, pending: () -> HubPacket?) = key(catalog) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<HubStatus?>(null) }
    var candidate by remember { mutableStateOf<Pair<HubPacket, HubPreview>?>(null) }
    var phase by remember { mutableStateOf(HubPhase.CHECKING) }
    LaunchedEffect(catalog) {
        val current = withContext(Dispatchers.IO) { catalog.status() }
        status = current
        phase = if (current.warning == null) HubPhase.LOCAL else HubPhase.FALLBACK
    }
    val current = status
    if (current == null) {
        Text("Загрузка базы")
    } else {
        HubStatusCard(current, deferred = deferred, phase = phase, preview = candidate?.second) {
            if (phase != HubPhase.CHECKING) {
                val selected = candidate
                candidate = null
                phase = HubPhase.CHECKING
                scope.launch {
                    try {
                        if (selected == null) {
                            candidate = withContext(Dispatchers.IO) {
                                val input = pending() ?: return@withContext null
                                val copy = input.frozenCopy()
                                copy to catalog.preview(copy)
                            }
                            phase = if (candidate == null) HubPhase.UNAVAILABLE else HubPhase.AVAILABLE
                        } else {
                            status = withContext(Dispatchers.IO) {
                                val worker = coroutineContext
                                catalog.install(selected.first) { worker.ensureActive() }
                                catalog.status()
                            }
                            phase = HubPhase.SUCCESS
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        phase = HubPhase.UNAVAILABLE
                    }
                }
            }
        }
    }
}

private fun HubPacket.frozenCopy(): HubPacket {
    require(manifest.size in 1..2048 && payload.size in 1..4194304 && signature.size in 1..80)
    return HubPacket(manifest.copyOf(), payload.copyOf(), signature.copyOf())
}
