package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.planner.PlannerPreparationNotice

@Composable
internal fun PlannerPreparationFeedback(
    notice: PlannerPreparationNotice,
    canClearFilters: Boolean,
    updating: Boolean,
    canRetry: Boolean,
    onClearFilters: () -> Unit,
    onRetry: () -> Unit,
    onAllPlans: () -> Unit,
) {
    if (notice == PlannerPreparationNotice.RESULTS) return
    val title = when (notice) {
        PlannerPreparationNotice.FILTERED_OUT -> "Фильтры скрывают планы с незавершённой подготовкой"
        PlannerPreparationNotice.UNAVAILABLE ->
            if (updating) "Читаем сохранённые планы и отметки" else "Не удалось оценить подготовку"
        PlannerPreparationNotice.VERIFIED_EMPTY -> "Незавершённых подготовок нет"
        PlannerPreparationNotice.RESULTS -> return
    }
    val help = when (notice) {
        PlannerPreparationNotice.FILTERED_OUT -> "Сбрось поиск и фильтры, чтобы увидеть эти планы."
        PlannerPreparationNotice.UNAVAILABLE -> "Список может быть неполным. Повторное чтение не изменит сохранённые планы."
        PlannerPreparationNotice.VERIFIED_EMPTY -> "Здесь появятся планы с открытыми задачами или неподготовленным снаряжением."
        PlannerPreparationNotice.RESULTS -> return
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics {
            heading()
            liveRegion = LiveRegionMode.Polite
        })
        Text(help, style = MaterialTheme.typography.bodyMedium)
        if (notice == PlannerPreparationNotice.UNAVAILABLE) {
            TextButton(onClick = onRetry, enabled = canRetry && !updating, modifier = Modifier.fillMaxWidth()) {
                Text("Повторить чтение")
            }
        }
        if (canClearFilters && notice != PlannerPreparationNotice.VERIFIED_EMPTY) {
            TextButton(onClick = onClearFilters, modifier = Modifier.fillMaxWidth()) { Text("Сбросить поиск и фильтры") }
        }
        if (notice == PlannerPreparationNotice.VERIFIED_EMPTY) {
            TextButton(onClick = onAllPlans, modifier = Modifier.fillMaxWidth()) { Text("Показать все планы") }
        }
    }
}
