package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.planner.*
import ru.dikora.app.ui.theme.DikoraTokens

@Composable
internal fun PlannerInsightsPanel(plan: PlannerPlan, conflicts: Int?, details: TripScheduleInsight? = null, expanded: Boolean = false) {
    val resources = remember(plan.durationMinutes, plan.resourceProfile) { tripResourceInsights(plan.durationMinutes, plan.resourceProfile) }
    val deficits = resources.orEmpty().filter { it.state == TripResourceState.DEFICIT }
    val unknown = resources.orEmpty().count { it.state == TripResourceState.TARGET_UNKNOWN || it.state == TripResourceState.STOCK_UNKNOWN || it.partialTarget }
    if (!expanded && (conflicts ?: 0) == 0 && deficits.isEmpty() && resources.orEmpty().none { it.partialTarget }) return
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().padding(top = 8.dp), shape = DikoraTokens.controlRadius, color = colors.surfaceVariant) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Подсказки по плану", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (conflicts != null && conflicts > 0) {
                Text("Пересечения по времени: $conflicts", color = colors.error, style = MaterialTheme.typography.bodyMedium)
                details?.samples?.forEach { Text(it.title, style = MaterialTheme.typography.bodySmall) }
                if (details != null && conflicts > details.samples.size) Text("Ещё: ${conflicts - details.samples.size}", style = MaterialTheme.typography.bodySmall)
            } else if (expanded) Text(if (conflicts == 0) "Пересечений активных планов не найдено" else "Пересечения не оцениваются для этого плана", style = MaterialTheme.typography.bodySmall)
            deficits.forEach { insight ->
                Text("${insight.kind.label}: не хватает ${if (insight.partialTarget) "как минимум " else ""}${insight.deficit?.stripTrailingZeros()?.toPlainString()} ${insight.kind.units}", color = colors.error, style = MaterialTheme.typography.bodySmall)
            }
            if (resources.orEmpty().any { it.partialTarget }) Text("Бюджет рассчитан частично: укажите обе статьи расходов (0, если расходов нет).", style = MaterialTheme.typography.bodySmall)
            if (expanded) {
                if (resources == null) Text("Ресурсы не рассчитаны", style = MaterialTheme.typography.bodySmall)
                else if (unknown > 0) Text("Не хватает данных для сверки: $unknown из 3", style = MaterialTheme.typography.bodySmall)
                else if (deficits.isEmpty()) Text("Указанные расчётные цели покрыты", style = MaterialTheme.typography.bodySmall)
                Text("Сверка расписания и ваших норм, не оценка безопасности выезда.", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
