package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.gear.*
import java.math.BigDecimal
import java.time.LocalDate

@Composable
internal fun GearPackCalculatorDialog(kit: GearKit, items: List<GearItem>, unresolvedKitCount: Int = 0, reviewThrough: LocalDate? = null, initialParticipants: Int? = null, onDismiss: () -> Unit) {
    var quantities by remember(kit.id) { mutableStateOf(emptyMap<String, String>()) }
    var weights by remember(kit.id) { mutableStateOf(emptyMap<String, String>()) }
    var weightLimit by remember(kit.id) { mutableStateOf("") }
    var participants by remember(kit.id, initialParticipants) { mutableStateOf(initialParticipants?.takeIf { it in 1..1000 }?.toString().orEmpty()) }
    var groupLimit by remember(kit.id) { mutableStateOf("") }
    val ids = kit.itemIds.distinct()
    var packedCounts by remember(kit.id, ids) { mutableStateOf(emptyMap<String, String>()) }
    val positionNumbers = remember(ids) { packingPositionNumbers(ids) }
    val grouped = remember(items) { items.distinct().groupBy { it.id } }
    fun weightText(id: String): String = weights[id] ?: grouped[id]?.singleOrNull()?.takeIf { id.isNotBlank() && it.quantity >= 0 }?.care?.unitGrams?.toString().orEmpty()
    val today = LocalDate.now()
    val horizon = maxOf(today, reviewThrough ?: today)
    val parsed = ids.associateWith { id ->
        val quantity = parseGearUnsignedInput(quantities[id] ?: "1", 6, 100_000)?.toInt()
        val rawWeight = weightText(id)
        val weight = parseGearUnsignedInput(rawWeight, 9, 100_000_000)
        if (quantity == null || (rawWeight.isNotEmpty() && weight == null)) null else GearPackInput(quantity, weight)
    }
    val estimate = if (parsed.values.any { it == null }) null
        else estimateGearPack(kit, items, parsed.mapValues { it.value!! })
    val linesById = estimate?.lines?.associateBy { it.id }.orEmpty()
    val packing = estimate?.let { current ->
        reviewGearPackingProgress(current, packedCounts.filterKeys { it in linesById }, unresolvedKitCount)
    }
    val limit = parseGearUnsignedInput(weightLimit, 9, 100_000_000)
    val review = estimate?.let { if (weightLimit.isEmpty() || limit != null) reviewGearPacking(it, limit, unresolvedKitCount) else null }
    fun kg(grams: Long) = BigDecimal.valueOf(grams, 3).stripTrailingZeros().toPlainString() + " кг"
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Вес и комплектность · ${kit.name}") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Введите количество для поездки и вес одной единицы в граммах. Пустой вес неизвестен, а не равен нулю. Сохранённый вес подставляется автоматически. Изменения здесь временные.", style = MaterialTheme.typography.bodySmall)
                if (unresolvedKitCount > 0) Text("Недоступных или неоднозначных комплектов: $unresolvedKitCount. Итог неполный.", color = MaterialTheme.colorScheme.error)
                OutlinedTextField(weightLimit, { weightLimit = it.take(10) }, label = { Text("Предел веса всего комплекта, г (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                estimate?.let {
                    Text("Текущий известный вес: ${kg(it.knownGrams)} · ${it.units} шт.", style = MaterialTheme.typography.titleSmall)
                    if (it.completeGrams == null || unresolvedKitCount > 0) Text("Итог пока неполный", style = MaterialTheme.typography.bodySmall)
                }
                packing?.let { progress ->
                    HorizontalDivider()
                    Text("Контроль упаковки", style = MaterialTheme.typography.titleSmall)
                    Text("Отмечайте фактически уложенное количество. Отметки действуют до закрытия окна и не списывают остатки.", style = MaterialTheme.typography.bodySmall)
                    Text("Подтверждено: ${progress.packedUnits} из ${estimate?.units ?: 0L} шт. · Осталось подтвердить: ${progress.remainingUnits} шт.")
                    Text("Известный вес уложенного: ${kg(progress.knownPackedGrams)}")
                    if (packedCounts.isNotEmpty()) TextButton(onClick = { packedCounts = emptyMap() }) { Text("Сбросить все отметки") }
                    if (progress.completePackedGrams == null) Text("Полный вес уложенного не рассчитан.", style = MaterialTheme.typography.bodySmall)
                    if (progress.invalidIds.isNotEmpty()) Text("Проверьте отметки упаковки: ${progress.invalidIds.size} поз. Они не включены в подтверждённое количество.", color = MaterialTheme.colorScheme.error)
                    when {
                        progress.allPacked -> Text("Все запланированные единицы уложены.", style = MaterialTheme.typography.titleSmall)
                        unresolvedKitCount > 0 -> Text("Комплектность не подтверждена: есть недоступные комплекты.", color = MaterialTheme.colorScheme.error)
                        progress.remainingUnits > 0 -> Text("Ещё нужно уложить или проверить:", style = MaterialTheme.typography.titleSmall)
                        else -> Unit
                    }
                    progress.remainingById.forEach { (id, count) ->
                        val line = linesById[id]
                        Text("Позиция №${positionNumbers.getValue(id)} · ${line?.name ?: "Недоступная позиция"} · $count шт.", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                }
                if (ids.isEmpty()) Text("Комплект пуст.")
                Text("Проверка дат по $horizon включительно (календарь устройства).", style = MaterialTheme.typography.bodySmall)
                ids.forEach { id ->
                    val matches = grouped[id].orEmpty()
                    val item = matches.singleOrNull()?.takeIf { id.isNotBlank() && it.quantity >= 0 }
                    Text("№${positionNumbers.getValue(id)} · ${item?.name ?: "Недоступная позиция"}", style = MaterialTheme.typography.titleSmall)
                    Text(if (item == null) "Нет однозначной записи инвентаря" else "В наличии: ${item.quantity} · ${item.condition.label}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(quantities[id] ?: "1", { quantities = quantities + (id to it.take(7)) },
                        label = { Text("Взять, шт.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(weightText(id), { weights = weights + (id to it.take(10)) },
                        label = { Text("Вес одной единицы, г") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (item != null && parsed[id]?.quantity?.let { it > 0 } == true) {
                        val care = item.care
                        if (gearDueStatus(care.expiresOn, today, horizon).requiresReview()) Text("Проверить срок годности: ${care.expiresOn}", color = MaterialTheme.colorScheme.error)
                        if (gearDueStatus(care.serviceOn, today, horizon).requiresReview()) Text("Проверить обслуживание: ${care.serviceOn}", color = MaterialTheme.colorScheme.error)
                        if (care.expiresOn == null || care.serviceOn == null) Text("Не указано: " + listOfNotNull("срок годности".takeIf { care.expiresOn == null }, "обслуживание".takeIf { care.serviceOn == null }).joinToString(), style = MaterialTheme.typography.bodySmall)
                    }
                    linesById[id]?.shortage?.takeIf { it > 0 }?.let {
                        Text("Не хватает: $it шт.", color = MaterialTheme.colorScheme.error)
                    }
                    val requested = parsed[id]?.quantity
                    val packedText = packedCounts[id] ?: "0"
                    if ((requested ?: 0) > 0 || packedText != "0") {
                        val invalidPacked = packing?.invalidIds?.contains(id) == true
                        val positionLabel = "№${positionNumbers.getValue(id)} · " + (item?.name ?: "Недоступная позиция")
                        OutlinedTextField(packedText, { packedCounts = packedCounts + (id to it.take(7)) },
                            label = { Text("Уложено, шт. · $positionLabel") },
                            singleLine = true, isError = invalidPacked, modifier = Modifier.fillMaxWidth())
                        if (invalidPacked) Text("Введите целое число от 0 до запланированного количества в пределах известного остатка. При неизвестном остатке можно подтвердить только 0.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        if (requested != null && requested > 0 && item != null && item.quantity >= requested && packedText != requested.toString()) {
                            TextButton(onClick = { packedCounts = packedCounts + (id to requested.toString()) }) {
                                Text("Уложено всё: $positionLabel · $requested шт.")
                            }
                        }
                        if (packedText != "0") TextButton(onClick = { packedCounts = packedCounts - id }) {
                            Text("Снять отметку: $positionLabel")
                        }
                    }
                    HorizontalDivider()
                }
                if (estimate == null) Text("Проверьте количество и вес.", color = MaterialTheme.colorScheme.error)
                else {
                    Text("Единиц к упаковке: ${estimate.units}")
                    Text("Известный вес: ${kg(estimate.knownGrams)}")
                    Text("Полный вес: ${estimate.completeGrams?.takeIf { unresolvedKitCount == 0 }?.let(::kg) ?: "не рассчитан"}")
                    Text("Нехватка по известным остаткам: ${estimate.shortageUnits} шт.")
                    Text("Позиций без полного набора данных: ${estimate.unresolvedPositions}")
                    if (review == null) Text("Проверьте предел веса.", color = MaterialTheme.colorScheme.error)
                    else {
                        val status = when (review.limitStatus) {
                            GearWeightLimitStatus.NOT_SET -> "Не задан"
                            GearWeightLimitStatus.UNKNOWN -> "Недостаточно данных"
                            GearWeightLimitStatus.EXCEEDED -> "Превышен минимум на ${kg(review.knownExcessGrams ?: 0)}"
                            GearWeightLimitStatus.WITHIN_LIMIT -> "Остаток до предела: ${kg(review.remainingGrams ?: 0)}"
                        }
                        Text("Предел комплекта: $status", color = if (review.limitStatus == GearWeightLimitStatus.EXCEEDED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        Text("Требуют ремонта: ${review.repairPositions}; изношены: ${review.wornPositions}", color = if (review.repairPositions > 0 || review.wornPositions > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        Text("Неизвестный остаток: ${review.unknownInventoryPositions}; неизвестный вес: ${review.unknownWeightPositions}; нехватка: ${review.shortagePositions} поз.")
                        if (review.heaviestKnown.isNotEmpty()) {
                            Text("Самые тяжёлые из рассчитанных", style = MaterialTheme.typography.titleSmall)
                            review.heaviestKnown.forEach { line -> Text("${line.name} · ${kg((line.unitGrams ?: 0) * line.requested)}") }
                        }
                    }
                    HorizontalDivider()
                    Text("Нагрузка на группу", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(participants, { participants = it.take(5) },
                        label = { Text("Участники (1–1000)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(groupLimit, { groupLimit = it.take(10) },
                        label = { Text("Предел на одного, г (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    val people = parseGearUnsignedInput(participants, 4, 1000)?.toInt()
                    val perPerson = parseGearUnsignedInput(groupLimit, 9, 100_000_000)
                    val group = if (people != null && (groupLimit.isEmpty() || perPerson != null))
                        estimateGearGroupLoad(estimate.knownGrams, estimate.completeGrams?.takeIf { unresolvedKitCount == 0 }, people, perPerson) else null
                    if (group == null) {
                        Text("Введите количество участников и, при необходимости, выбранный предел веса.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val averageLabel = if (group.completeAverageGramsRoundedUp == null) "Известная часть, в среднем на участника" else "Средний вес на участника"
                        Text("$averageLabel: ${kg(group.knownAverageGramsRoundedUp)} (округлено вверх)", style = MaterialTheme.typography.titleSmall)
                        group.capacityGrams?.let { Text("Суммарный выбранный предел: ${kg(it)}") }
                        val groupStatus = when (group.status) {
                            GearGroupLimitStatus.NOT_SET -> "Общий предел не задан"
                            GearGroupLimitStatus.UNKNOWN -> "Недостаточно данных для сравнения с пределом"
                            GearGroupLimitStatus.EXCEEDED -> "Известный вес превышает предел минимум на ${kg(group.knownExcessGrams ?: 0)}"
                            GearGroupLimitStatus.TOTAL_WITHIN_LIMIT -> "По общей массе остаток: ${kg(group.remainingGrams ?: 0)}"
                        }
                        Text(groupStatus, color = if (group.status == GearGroupLimitStatus.EXCEEDED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    }
                    Text("Учитываются только позиции комплекта, не весь груз поездки. Среднее не распределяет отдельные предметы и не подтверждает допустимость нагрузки.", style = MaterialTheme.typography.bodySmall)
                    val details = reviewPackingDetails(estimate)
                    if (details.shortages.isNotEmpty() || details.unknownStock.isNotEmpty() || details.unknownWeight.isNotEmpty() || details.conditionIssues.isNotEmpty()) {
                        Text("Что проверить перед выездом", style = MaterialTheme.typography.titleSmall)
                        if (details.shortages.isNotEmpty()) Text("Не хватает:", color = MaterialTheme.colorScheme.error)
                        details.shortages.forEach { line -> Text("${line.name} · ещё ${line.shortage} шт.") }
                        if (details.unknownStock.isNotEmpty()) Text("Неизвестный остаток: ${details.unknownStock.joinToString { "№" + positionNumbers.getValue(it.id) + " · " + it.name }}")
                        if (details.unknownWeight.isNotEmpty()) Text("Без веса: ${details.unknownWeight.joinToString { it.name }}")
                        if (details.conditionIssues.isNotEmpty()) Text("Проверить состояние: ${details.conditionIssues.joinToString { it.name + " · " + it.condition?.label.orEmpty() }}")
                    }
                    Text("Проверка количества и веса не подтверждает исправность и безопасность комплекта.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }, confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } })
}
