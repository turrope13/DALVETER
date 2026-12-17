package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.planner.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun PlannerResourcePanel(plan: PlannerPlan, saving: Boolean, onSave: (TripResourceProfile?, TripResourceProfile?) -> Unit) {
    val stored = plan.resourceProfile
    val initial = stored ?: TripResourceProfile()
    val baseline = remember(stored) { stored?.toString().orEmpty() }
    var expanded by rememberSaveable(plan.id) { mutableStateOf(false) }
    var participants by rememberPlannerResourceInput(plan.id, baseline, initial.participants.toString())
    var water by rememberPlannerResourceInput(plan.id, baseline, initial.waterRate?.toPlainString().orEmpty())
    var food by rememberPlannerResourceInput(plan.id, baseline, initial.foodRate?.toPlainString().orEmpty())
    var cost by rememberPlannerResourceInput(plan.id, baseline, initial.costRate?.toPlainString().orEmpty())
    var reserve by rememberPlannerResourceInput(plan.id, baseline, initial.reservePercent.toString())
    var waterStock by rememberPlannerResourceInput(plan.id, baseline, initial.waterStock?.toPlainString().orEmpty())
    var foodStock by rememberPlannerResourceInput(plan.id, baseline, initial.foodStock?.toPlainString().orEmpty())
    var budgetStock by rememberPlannerResourceInput(plan.id, baseline, initial.budgetStock?.toPlainString().orEmpty())
    var fixedCost by rememberPlannerResourceInput(plan.id, baseline, initial.fixedCost?.toPlainString().orEmpty())
    val end = plannedExpeditionEnd(plan.startsAt, plan.durationMinutes)
    val endLabel = end?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT)) }
    Text("Плановое окончание: ${endLabel ?: "не рассчитано"}", style = MaterialTheme.typography.bodySmall)
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Скрыть расчёт ресурсов" else "Рассчитать ресурсы группы") }
    Text(if (stored == null) "Параметры ресурсов не сохранены" else "Параметры ресурсов сохранены в плане", style = MaterialTheme.typography.bodySmall)
    if (expanded) {
        val participantIssue = resourceIntegerIssue(participants, 1..1000)
        val reserveIssue = resourceIntegerIssue(reserve, 0..100)
        val waterIssue = resourceDecimalIssue(water)
        val foodIssue = resourceDecimalIssue(food)
        val costIssue = resourceDecimalIssue(cost)
        val fixedCostIssue = resourceDecimalIssue(fixedCost)
        val waterStockIssue = resourceDecimalIssue(waterStock)
        val foodStockIssue = resourceDecimalIssue(foodStock)
        val budgetStockIssue = resourceDecimalIssue(budgetStock)
        val invalidCount = listOf(participantIssue, reserveIssue, waterIssue, foodIssue, costIssue,
            fixedCostIssue, waterStockIssue, foodStockIssue, budgetStockIssue).count { it != null }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Расчёт по вашим нормам на человека за 24 часа. Не является рекомендацией по безопасному запасу воды или питания.", style = MaterialTheme.typography.bodySmall)
            Text("Пустое необязательное поле означает, что значение неизвестно. Если известно, что значение равно нулю, введите 0.",
                style = MaterialTheme.typography.bodySmall)
            if (invalidCount > 0) {
                val savedStatus = if (stored != null) " Сохранённые параметры плана не изменены." else " Параметры ещё не сохранены."
                Text("Исправьте поля: $invalidCount.$savedStatus", color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite })
            }
            ResourceNumberInput("Участников (1–1000)", participants, participantIssue) { participants = it }
            ResourceNumberInput("Вода, л/чел./сутки", water, waterIssue) { water = it }
            ResourceNumberInput("Еда, кг/чел./сутки", food, foodIssue) { food = it }
            ResourceNumberInput("Расходы, ₽/чел./сутки", cost, costIssue) { cost = it }
            ResourceNumberInput("Резерв, % (0–100)", reserve, reserveIssue) { reserve = it }
            ResourceNumberInput("Разовые расходы группы, ₽", fixedCost, fixedCostIssue) { fixedCost = it }
            // Keep stock inputs visible even when the target is unknown or another field is invalid.
            val profile = parseTripResourceProfile(participants, water, food, cost, reserve, waterStock, foodStock, budgetStock, fixedCost)
            val result = profile?.let { estimateTripProfile(plan.durationMinutes, it) }
            val percent = profile?.reservePercent
            if (profile == null && invalidCount == 0) {
                Text("Не удалось проверить параметры ресурсов.", color = MaterialTheme.colorScheme.error)
            } else if (profile != null && result == null) {
                Text("Расчёт недоступен: проверьте продолжительность плана.", color = MaterialTheme.colorScheme.error)
            } else if (result != null) {
                if (profile != stored) Text("Предварительный расчёт. Эти изменения ещё не сохранены.",
                    style = MaterialTheme.typography.bodySmall)
                Text("Человеко-суток: ${result.participantDays.toPlainString()}", style = MaterialTheme.typography.titleSmall)
                Text("Вода: ${result.waterLiters?.toPlainString()?.plus(" л") ?: "норма не задана"}")
                Text("Еда: ${result.foodKilograms?.toPlainString()?.plus(" кг") ?: "норма не задана"}")
                Text("${if (profile?.budgetIsPartial == true) "Известная часть расходов" else "Расходы"}: ${result.budget?.toPlainString()?.plus(" ₽") ?: "норма не задана"}")
                Text("Резерв $percent% включён в указанные нормы и расходы. Если часть расходов не задана, итог неполный.", style = MaterialTheme.typography.bodySmall)
            }
            Text("Сверка с имеющимися запасами", style = MaterialTheme.typography.titleSmall)
            ExpeditionStockField("Вода", "л", waterStock, { waterStock = it }, result?.waterLiters, waterStockIssue)
            ExpeditionStockField("Еда", "кг", foodStock, { foodStock = it }, result?.foodKilograms, foodStockIssue)
            ExpeditionStockField("Бюджет", "₽", budgetStock, { budgetStock = it }, result?.budget, budgetStockIssue,
                profile?.budgetIsPartial == true)
            Button(onClick = { onSave(profile, stored) }, enabled = profile != null && profile != stored && !saving, modifier = Modifier.fillMaxWidth()) { Text("Сохранить параметры ресурсов") }
            if (stored != null) {
                var confirmReset by remember(plan.id, stored) { mutableStateOf(false) }
                TextButton(onClick = { confirmReset = true }, enabled = !saving) { Text("Удалить сохранённые параметры") }
                if (confirmReset) AlertDialog(onDismissRequest = { confirmReset = false }, title = { Text("Удалить параметры ресурсов?") },
                    text = { Text("План и снаряжение останутся без изменений.") },
                    confirmButton = { TextButton(enabled = !saving, onClick = { confirmReset = false; onSave(null, stored) }) { Text("Удалить") } },
                    dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Отмена") } })
            }
            Text("Несохранённые изменения могут быть потеряны при закрытии экрана. Расчёт не изменяет список снаряжения.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Restore bounded draft text only for the same plan and saved profile. Input keys alone
 * are not checked when rememberSaveable restores a value from the saved-state registry. */
@Composable
private fun rememberPlannerResourceInput(planId: String, baseline: String, initial: String): MutableState<String> =
    rememberSaveable(planId, baseline, stateSaver = listSaver<String, String>(
        save = { listOf(planId, baseline, boundedExpeditionInput(it)) },
        restore = { row ->
            row.getOrNull(2)?.takeIf {
                row.size == 3 && row[0] == planId && row[1] == baseline && it.length <= MAX_RESOURCE_INPUT_LENGTH + 1
            } ?: initial // A MutableState saver may wrap null rather than invoke the initializer.
        }),
    ) { mutableStateOf(initial) }

private fun resourceIntegerIssue(raw: String, bounds: IntRange): String? {
    if (raw.length > MAX_RESOURCE_INPUT_LENGTH) return "Не более $MAX_RESOURCE_INPUT_LENGTH символов."
    val value = raw.trim().toIntOrNull()
    return if (value == null || value !in bounds) "Введите целое число от ${bounds.first} до ${bounds.last}." else null
}

private fun resourceDecimalIssue(raw: String): String? = when {
    raw.length > MAX_RESOURCE_INPUT_LENGTH -> "Не более $MAX_RESOURCE_INPUT_LENGTH символов."
    raw.isBlank() -> null
    parseExpeditionRate(raw) == null -> "Введите число от 0 до 1 000 000, не более четырёх знаков после запятой или точки."
    else -> null
}

@Composable
private fun ResourceNumberInput(label: String, raw: String, issue: String?, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = raw,
        onValueChange = { onChange(boundedExpeditionInput(it)) },
        label = { Text(label) },
        singleLine = true,
        isError = issue != null,
        supportingText = if (issue != null) { { Text(issue) } } else null,
        modifier = Modifier.fillMaxWidth().semantics { if (issue != null) error(issue) }
    )
}

@Composable
private fun ExpeditionStockField(
    label: String, units: String, raw: String, onChange: (String) -> Unit,
    target: java.math.BigDecimal?, issue: String?, partialTarget: Boolean = false
) {
    ResourceNumberInput("$label: в наличии, $units", raw, issue, onChange)
    if (issue != null) return
    val amount = parseExpeditionRate(raw)
    val comparison = compareExpeditionStock(target, amount)
    when {
        raw.isBlank() -> Text("Наличие не указано", style = MaterialTheme.typography.bodySmall)
        amount == null -> Text("Проверьте количество", color = MaterialTheme.colorScheme.error)
        comparison == null -> Text("Расчётная цель не задана или неверна", style = MaterialTheme.typography.bodySmall)
        comparison.deficit.signum() > 0 -> Text("До расчётной цели не хватает ${if (partialTarget) "как минимум " else ""}${comparison.deficit.stripTrailingZeros().toPlainString()} $units", color = MaterialTheme.colorScheme.error)
        partialTarget -> Text("Известная часть покрыта. Полный бюджет не подтверждён: укажите обе статьи расходов.", style = MaterialTheme.typography.bodySmall)
        comparison.surplus.signum() > 0 -> Text("Сверх расчётной цели: ${comparison.surplus.stripTrailingZeros().toPlainString()} $units")
        else -> Text("Совпадает с расчётной целью")
    }
}
