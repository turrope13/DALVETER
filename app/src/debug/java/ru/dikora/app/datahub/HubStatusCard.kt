package ru.dikora.app.datahub

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun HubStatusCard(status: HubStatus, enabled: Boolean = true, deferred: Int? = null, onCheck: () -> Unit) {
    var expanded by rememberSaveable(status.version) { mutableStateOf(false) }
    val action = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    Card {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("База · версия ${status.version}", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            Text(status.checked?.let { "Пакет проверен $it" } ?: "Обновления ещё не проверялись")
            Text(status.changes)
            status.warning?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (deferred != null && deferred > 0) Text("На проверке у редактора · $deferred")
            Button(onClick = onCheck, enabled = enabled, modifier = action) {
                Text("Проверить обновления")
            }
            TextButton(onClick = { expanded = !expanded }, modifier = action) {
                Text(if (expanded) "Скрыть сведения" else "Источник и ограничения")
            }
            if (expanded) {
                Text("Только локальные материалы. Справка не разрешает охоту или рыбалку.")
                status.dates?.let { row ->
                    Text("Даты материала «${row.title}»", style = MaterialTheme.typography.titleSmall)
                    Text("Опубликовано ${row.published}")
                    Text("Источник проверен ${row.checked}")
                    Text("Действует с ${row.effective}")
                }
                Text(status.source?.let { "Источник · $it" } ?: "Источники указаны в карточках")
            }
        }
    }
}

/** Integrator supplies only local, bounded bytes. No network permissions or jobs here. */
@Composable
internal fun LocalHubPanel(catalog: HubCatalog, deferred: Int? = null, pending: () -> HubPacket?) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var status by remember(catalog) { mutableStateOf<HubStatus?>(null) }
    var message by remember(catalog) { mutableStateOf("") }
    var busy by remember(catalog) { mutableStateOf(false) }
    LaunchedEffect(catalog) { status = withContext(Dispatchers.IO) { catalog.status() } }
    Column {
        if (message.isNotEmpty()) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        status?.let { current ->
            HubStatusCard(current, enabled = !busy, deferred = deferred) {
                busy = true
                message = "Проверяем локальный пакет…"
                scope.launch {
                    try {
                        val updated = withContext(Dispatchers.IO) {
                            val packet = pending() ?: return@withContext null
                            val worker = coroutineContext
                            catalog.install(packet) { worker.ensureActive() }
                            catalog.status()
                        }
                        if (updated != null) status = updated
                        message = if (updated == null) "Нет локального пакета" else "База обновлена"
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        message = "Не удалось применить пакет. Проверьте версию и источник."
                    } finally {
                        busy = false
                    }
                }
            }
        }
    }
}
