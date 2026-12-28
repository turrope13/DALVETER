package ru.dikora.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.backup.RestoreOperationJournal
import ru.dikora.app.data.backup.RestoreStartupDecision
import ru.dikora.app.data.backup.RestoreStartupAssessment
import ru.dikora.app.data.backup.RestoreStartupPolicy
import ru.dikora.app.data.safety.SafetyRecoveryProjectionState
import ru.dikora.app.ui.theme.DikoraTheme
import ru.dikora.app.ui.screens.LocalSafetyRecoveryUi
import ru.dikora.app.ui.screens.SafetyRecoveryReadOnlyHost
import ru.dikora.app.ui.screens.SafetyRecoveryStatusPanel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SafetyRecoveryReadOnlyHost {
            val recovery = LocalSafetyRecoveryUi.current
            val scope = rememberCoroutineScope()
            var assessment by remember { mutableStateOf<RestoreStartupAssessment?>(null) }
            val decision = assessment?.decision
            var lastBlocked by remember { mutableStateOf(false) }
            var attempt by remember { mutableIntStateOf(0) }
            var aborting by remember { mutableStateOf(false) }
            var recoveryError by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(attempt) {
                assessment = null
                val checked = withContext(Dispatchers.IO) {
                    RestoreStartupPolicy.inspect(RestoreOperationJournal(applicationContext.filesDir))
                }
                lastBlocked = checked.decision != RestoreStartupDecision.NO_PENDING_OPERATION
                assessment = checked
                recovery?.refresh?.invoke()
            }
            if (decision == RestoreStartupDecision.NO_PENDING_OPERATION) {
                DikoraApp()
            } else {
                // The blocked gate is stronger evidence than any asynchronous optimistic UI observation.
                val warning = when (decision) {
                    RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupDecision.RECOVERY_REQUIRED ->
                        SafetyRecoveryProjectionState.PENDING
                    RestoreStartupDecision.JOURNAL_UNREADABLE -> SafetyRecoveryProjectionState.AMBIGUOUS
                    null -> if (lastBlocked || recovery?.state == SafetyRecoveryProjectionState.PENDING ||
                        recovery?.state == SafetyRecoveryProjectionState.AMBIGUOUS) SafetyRecoveryProjectionState.AMBIGUOUS else null
                    RestoreStartupDecision.NO_PENDING_OPERATION -> null
                }
                DikoraTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                                .verticalScroll(rememberScrollState()).padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (decision == null) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(16.dp))
                                Text("Проверка состояния данных…")
                                warning?.let {
                                    Spacer(Modifier.height(12.dp))
                                    SafetyRecoveryStatusPanel(it, null, scrollWithinPanel = false)
                                }
                            } else {
                                Text("Защита данных", style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.height(12.dp))
                                Text(when (decision) {
                                    RestoreStartupDecision.PREPARATION_INTERRUPTED -> "Обнаружена незавершённая подготовка восстановления."
                                    RestoreStartupDecision.RECOVERY_REQUIRED -> "Обнаружена незавершённая операция восстановления."
                                    else -> assessment?.problem?.userMessage ?: "Не удалось прочитать журнал восстановления."
                                })
                                Spacer(Modifier.height(12.dp))
                                Text(if (decision == RestoreStartupDecision.PREPARATION_INTERRUPTED)
                                    "Можно отменить подготовку, если её состояние не изменилось. Файлы и записи пользователя не будут удалены."
                                else "Обычный запуск приостановлен. Данные не удалены этим экраном. Автоматический откат пока недоступен.")
                                warning?.let {
                                    Spacer(Modifier.height(12.dp))
                                    SafetyRecoveryStatusPanel(it, null, scrollWithinPanel = false)
                                }
                                recoveryError?.let {
                                    Spacer(Modifier.height(12.dp))
                                    Text(it, color = MaterialTheme.colorScheme.error)
                                }
                                Spacer(Modifier.height(20.dp))
                                if (decision == RestoreStartupDecision.PREPARATION_INTERRUPTED) {
                                    Button(enabled = !aborting, onClick = {
                                        val observed = assessment ?: return@Button
                                        aborting = true
                                        recoveryError = null
                                        scope.launch {
                                            try {
                                                withContext(Dispatchers.IO) {
                                                    RestoreStartupPolicy.abortInterruptedPreparation(
                                                        RestoreOperationJournal(applicationContext.filesDir), observed)
                                                }
                                                attempt++
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (_: Exception) {
                                                recoveryError = "Отмена не подтверждена. Состояние могло измениться. Повтори проверку."
                                                attempt++
                                            } finally {
                                                aborting = false
                                            }
                                        }
                                    }) { Text(if (aborting) "Проверка…" else "Отменить подготовку") }
                                    Spacer(Modifier.height(8.dp))
                                }
                                OutlinedButton(enabled = !aborting, onClick = { recoveryError = null; attempt++ }) { Text("Повторить проверку") }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}
