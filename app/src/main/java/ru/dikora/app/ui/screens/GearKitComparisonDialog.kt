package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.gear.*

@Composable
internal fun GearKitComparisonDialog(kits: List<GearKit>, items: List<GearItem>,
    onOpenKit: (GearKit) -> Unit, onDismiss: () -> Unit) {
    val options = remember(kits) {
        kits.groupBy { it.id }.values.mapNotNull { rows -> rows.singleOrNull()?.takeIf { it.id.isNotBlank() } }
    }
    var leftId by rememberSaveable { mutableStateOf(options.getOrNull(0)?.id) }
    var rightId by rememberSaveable { mutableStateOf(options.getOrNull(1)?.id) }
    val left = options.singleOrNull { it.id == leftId }
    val right = options.singleOrNull { it.id == rightId }
    val result = remember(left, right, items) {
        if (left != null && right != null && left.id != right.id) compareGearKits(left, right, items) else null
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Сравнение комплектов") }, text = {
        Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Сравниваются записи инвентаря, а не вес или стоимость покупок на конкретный выезд.", style = MaterialTheme.typography.bodySmall)
            if (options.size < kits.size) Text("Неоднозначные комплекты исключены.", color = MaterialTheme.colorScheme.error)
            KitComparisonPicker("Первый комплект", left, options.filter { it.id != rightId }) { leftId = it }
            KitComparisonPicker("Второй комплект", right, options.filter { it.id != leftId }) { rightId = it }
            if (result == null || left == null || right == null) {
                Text("Выберите два разных доступных комплекта.")
            } else {
                GearComparisonSide(left.name, result.left)
                val leftIssues = remember(left, result) { gearKitIssueRows(left, result.left, result.names) }
                GearComparisonIssues("Первый комплект", left, leftIssues, onOpenKit)
                HorizontalDivider()
                GearComparisonSide(right.name, result.right)
                val rightIssues = remember(right, result) { gearKitIssueRows(right, result.right, result.names) }
                GearComparisonIssues("Второй комплект", right, rightIssues, onOpenKit)
                HorizontalDivider()
                GearComparisonNames("Общие позиции", result.sharedIds, result.names)
                GearComparisonNames("Только в первом", result.leftOnlyIds, result.names)
                GearComparisonNames("Только во втором", result.rightOnlyIds, result.names)
                Text("Состояние и остатки указаны по сохранённым данным. Сравнение не подтверждает готовность к поездке.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } })
}

@Composable
private fun KitComparisonPicker(label: String, selected: GearKit?, options: List<GearKit>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = options.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            Text("$label: ${selected?.name ?: "выбрать"}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { kit -> DropdownMenuItem(text = { Text(kit.name) }, onClick = { onSelect(kit.id); expanded = false }) }
        }
    }
}

@Composable
private fun GearComparisonSide(name: String, review: GearKitReview) {
    Text(name, style = MaterialTheme.typography.titleSmall)
    Text("Позиций в комплекте: ${review.values.positions + review.unresolvedIds.size}; единиц в наличии по известным записям: ${review.values.units}")
    Text("Недоступные записи: ${review.unresolvedIds.size}; нет в наличии: ${review.outOfStockIds.size}; ремонт: ${review.repairIds.size}; износ: ${review.wornIds.size}")
    Text(if (review.values.pricedPositions == 0) "Сохранённых стоимостей нет" else "Сумма сохранённых стоимостей: ${formatGearRecordedValue(review.values.knownCost)}")
    if (review.values.completeCost == null) Text("Сумма неполная: без стоимости ${review.values.unknownCostIds.size} поз.; недоступны ${review.unresolvedIds.size} поз.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun GearComparisonNames(label: String, ids: Set<String>, names: Map<String, String>) {
    Text("$label · ${ids.size}", style = MaterialTheme.typography.titleSmall)
    if (ids.isEmpty()) Text("Нет", style = MaterialTheme.typography.bodySmall)
    else {
        var expanded by remember(ids) { mutableStateOf(false) }
        val sorted = remember(ids, names) { ids.sortedWith(compareBy<String> { names[it].orEmpty() }.thenBy { it }) }
        sorted.take(if (expanded) sorted.size else 12).forEach { id -> Text(names[id] ?: "Недоступная запись · ${id.take(12)}", style = MaterialTheme.typography.bodySmall) }
        if (ids.size > 12) TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Свернуть" else "Показать ещё ${ids.size - 12}") }
    }
}
