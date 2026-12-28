package ru.dikora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.safety.SafetyRecoveryProjection
import ru.dikora.app.data.safety.SafetyRecoveryProjectionState
import ru.dikora.app.data.safety.SafetyRecoveryRefreshHolder
import ru.dikora.app.data.safety.SafetyRecoveryRefreshObservation
import ru.dikora.app.data.safety.SafetyRecoveryRefreshTicket
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.dvTestTag

/** Passive coarse state and a read-only refresh signal. No generation, plan or operation access. */
internal class SafetyRecoveryUiObservation(
    val state: SafetyRecoveryProjectionState,
    val refresh: () -> Unit
)

/** Direct component previews/fixtures have no host, not a fabricated recovery state. */
internal val LocalSafetyRecoveryUi = staticCompositionLocalOf<SafetyRecoveryUiObservation?> { null }

/** Activity-composition lifetime; neither saved nor persisted. Does not start reconciliation,
 * request notifications/permissions, open Safety data or change the startup gate. */
@Composable
internal fun SafetyRecoveryReadOnlyHost(
    // A suspend-only presentation scheduler; it does not own or replace the producer.
    awaitPresentationDeadline: suspend () -> Unit = { delay(5_000L) },
    content: @Composable () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val producer = remember(context) { SafetyRecoveryProjection(context) }
    val holder = remember(context) { SafetyRecoveryRefreshHolder() }
    val scope = rememberCoroutineScope()
    val awaitDeadline = rememberUpdatedState(awaitPresentationDeadline)
    var state by remember(holder) { mutableStateOf(holder.state()) }
    val request: () -> Unit = remember(holder, producer, scope) {
        {
            val first = holder.requestRefresh()
            state = holder.state()
            if (first != null) scope.launch {
                var ticket: SafetyRecoveryRefreshTicket? = first
                while (ticket != null) {
                    val active = requireNotNull(ticket)
                    // Independent main-scope presentation deadline. Start it before dispatching
                    // IO; even a blocked synchronous producer cannot postpone the warning.
                    // Expiry retains the holder's active ticket and never launches another read.
                    val deadline = launch(start = CoroutineStart.UNDISPATCHED) {
                        awaitDeadline.value.invoke()
                        holder.expirePresentation(active)
                        state = holder.state()
                    }
                    val observation = try {
                        withContext(Dispatchers.IO) { producer.observeForHolder() }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // An actual observation failure is distinct from a presentation deadline.
                        SafetyRecoveryRefreshObservation.fromProjection(SafetyRecoveryProjectionState.AMBIGUOUS)
                    } finally {
                        deadline.cancel()
                    }
                    ticket = holder.complete(active, observation)
                    state = holder.state()
                }
            }
            Unit
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, request) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { request() }
    }
    CompositionLocalProvider(LocalSafetyRecoveryUi provides SafetyRecoveryUiObservation(state, request)) {
        content()
    }
}

/** Noninteractive status; actual reminder state and 112 are independent. */
@Composable
internal fun SafetyRecoveryStatusPanel(
    state: SafetyRecoveryProjectionState,
    swiss: DalveterSwissTokens?,
    scrollWithinPanel: Boolean = true
) {
    val (title, body) = when (state) {
        SafetyRecoveryProjectionState.PENDING, SafetyRecoveryProjectionState.AMBIGUOUS ->
            "Напоминания не подтверждены" to "Не рассчитывайте на уведомление, пока проверка не завершена."
        SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT ->
            "Нет сохранённой записи о незавершённой проверке" to null
        SafetyRecoveryProjectionState.RESOLVED_RECORD ->
            "Запись о проверке подтверждена" to "Доставка уведомлений не подтверждена."
        SafetyRecoveryProjectionState.CHECKING -> "Проверяем состояние напоминаний…" to null
    }
    val panel = (swiss?.panel ?: MaterialTheme.colorScheme.surface).copy(alpha = 1f)
    val ink = (swiss?.ink ?: MaterialTheme.colorScheme.onSurface).copy(alpha = 1f)
    val height = (LocalConfiguration.current.screenHeightDp * 0.29f).dp
    val tag = if (state == SafetyRecoveryProjectionState.CHECKING) "safety-recovery-checking" else "safety-recovery-status"
    // Startup protection already owns a vertical scroll container; avoid nested scrolling.
    val frame = Modifier.fillMaxWidth().padding(horizontal = if (scrollWithinPanel) 18.dp else 0.dp)
    val surface = if (scrollWithinPanel) frame.heightIn(max = height).background(panel)
        .verticalScroll(rememberScrollState()) else frame.background(panel)
    Column(
        surface
            .semantics { liveRegion = LiveRegionMode.Polite }.dvTestTag(tag).padding(12.dp)
    ) {
        Text(title, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold, color = ink)
        if (body != null) Text(body, style = MaterialTheme.typography.bodySmall, color = ink,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}
