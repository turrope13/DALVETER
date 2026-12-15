package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ru.dikora.app.data.core.PerformanceMonitor
import ru.dikora.app.data.core.diagnosticReport

/** Explicit local snapshot; no continuous sampling, sharing, or automatic storage writes. */
@Composable
internal fun OfflinePerformancePanel() {
    var report by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth()) {
        Text("Производительность", style = MaterialTheme.typography.titleSmall)
        Text("Локальная диагностика текущего сеанса. Названия операций скрыты.",
            style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { report = PerformanceMonitor.session.diagnosticReport() },
            modifier = Modifier.fillMaxWidth()) { Text(if (report == null) "Показать отчёт" else "Обновить отчёт") }
        report?.let {
            Text(it, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { report = null }, modifier = Modifier.fillMaxWidth()) {
                Text("Скрыть отчёт")
            }
        }
    }
}
