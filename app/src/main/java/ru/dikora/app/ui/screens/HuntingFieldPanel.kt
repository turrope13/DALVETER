package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.core.*
import ru.dikora.app.data.weather.*
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun HuntingFieldPanel() {
    var tool by rememberSaveable { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    var checks by rememberSaveable { mutableIntStateOf(0) }
    var temperature by rememberSaveable { mutableStateOf("") }
    var wind by rememberSaveable { mutableStateOf("") }
    var pressureBefore by rememberSaveable { mutableStateOf("") }
    var pressureNow by rememberSaveable { mutableStateOf("") }
    var elapsed by rememberSaveable { mutableStateOf("") }
    // Coordinates are not retained in saved instance state or transmitted by this panel.
    var latitude by remember { mutableStateOf("") }
    var longitude by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var sunLat by remember { mutableStateOf("") }
    var sunLon by remember { mutableStateOf("") }
    var sunDate by rememberSaveable { mutableStateOf("") }
    var sunOffset by rememberSaveable { mutableStateOf("") }
    fun number(text: String): Double? = text.trim().replace(',', '.').takeIf { it.matches(Regex("[+-]?[0-9]{1,6}(?:[.][0-9]{1,6})?")) }?.toDoubleOrNull()
    listOf("prep" to "Подготовка охотника", "cold" to "Охлаждение ветром", "pressure" to "Изменение давления", "rescue" to "Координаты для спасателей", "daylight" to "Световой день и сумерки", "sources" to "Официальные источники", "device" to "Датчики и запас заряда", "plus-code" to "Код местоположения", "barometer" to "Барометр и высота", "gpx-preview" to "Просмотр GPX-треков", "armory" to "ARMORY · документы", "armory-backup" to "ARMORY · резервная копия", "armory-guide" to "ARMORY · безопасность и знания").forEach { (id, label) ->
        OutlinedButton(onClick = { tool = if (tool == id) "" else id },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(if (tool == id) "Скрыть · $label" else label)
        }
    }
    when (tool) {
        "device" -> FieldDevicePanel()
        "plus-code" -> FieldPlusCodePanel()
        "barometer" -> FieldBarometerPanel()
        "gpx-preview" -> TrackGpxPreviewPanel()
        "armory" -> ArmoryPrivateDocuments()
        "armory-backup" -> ArmoryBackupPanel()
        "armory-guide" -> ArmoryGuidePanel()
        "prep" -> {
            val items = HuntingPreparationItem.entries
            val selected = items.filterIndexed { i, _ -> checks and (1 shl i) != 0 }.toSet()
            val review = reviewHuntingPreparation(selected)
            Text("Документы и ограничения: ${review.checkedLegal}/${review.totalLegal}")
            Text("Подготовка и безопасность: ${review.checkedSafety}/${review.totalSafety}")
            items.forEachIndexed { index, item ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = item in selected, onCheckedChange = { yes ->
                        checks = if (yes) checks or (1 shl index) else checks and (1 shl index).inv()
                    })
                    Text(item.label, modifier = Modifier.weight(1f))
                }
            }
            Text("Это личная проверка, а не разрешение на охоту. Сверяйте действующие акты региона и сведения уполномоченного органа.", style = MaterialTheme.typography.bodySmall)
            Text("Официальный портал: pravo.gov.ru. Отметки относятся только к текущей проверке; перед новым выездом сбросьте их.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { checks = 0 }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Сбросить отметки") }
        }
        "cold" -> {
            FieldNumericInput(temperature, { temperature = it }, "Температура воздуха, °C")
            FieldNumericInput(wind, { wind = it }, "Скорость ветра, м/с")
            val t = number(temperature); val v = number(wind)
            val value = if (t != null && v != null) huntingWindChill(t, v) else null
            Text(value?.let { String.format(Locale.getDefault(), "Оценка охлаждения: %.1f °C", it) }
                ?: "Диапазон: −70…+10 °C, ветер более 1,34 и до 50 м/с.", style = MaterialTheme.typography.titleSmall)
            Text("Модель NWS не определяет безопасное время пребывания на холоде; не учитывает мокрую одежду и индивидуальные особенности.", style = MaterialTheme.typography.bodySmall)
        }
        "pressure" -> {
            FieldNumericInput(pressureBefore, { pressureBefore = it }, "Предыдущее давление, гПа")
            FieldNumericInput(pressureNow, { pressureNow = it }, "Текущее давление, гПа")
            FieldNumericInput(elapsed, { elapsed = it }, "Прошло, минут")
            val a = number(pressureBefore); val b = number(pressureNow); val minutes = elapsed.toIntOrNull()
            val change = if (a != null && b != null && minutes != null) fieldPressureChange(a, b, minutes) else null
            if (change != null) {
                val label = when (change.direction) {
                    PressureDirection.RISING -> "Рост"
                    PressureDirection.FALLING -> "Падение"
                    PressureDirection.LITTLE_CHANGE -> "Изменение менее 1 гПа"
                }
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(String.format(Locale.getDefault(), "%+.1f гПа · %+.2f гПа/ч", change.differenceHpa, change.perHourHpa))
            } else Text("Введите 300–1100 гПа и интервал 15–1440 мин.")
            Text("Сравнивайте измерения одного типа на одинаковой высоте. Это наблюдение, не прогноз.", style = MaterialTheme.typography.bodySmall)
        }
        "daylight" -> {
            FieldNumericInput(sunLat, { sunLat = it }, "Широта, десятичные градусы")
            FieldNumericInput(sunLon, { sunLon = it }, "Долгота, десятичные градусы")
            FieldNumericInput(sunDate, { sunDate = it }, "Дата в регионе (ГГГГ-ММ-ДД)")
            FieldNumericInput(sunOffset, { sunOffset = it }, "Часовой пояс региона: UTC+… (2–12)")
            val p = (CoordinateValidator.parse(sunLat, sunLon) as? CoordinateInputResult.Valid)?.coordinates
            val date = runCatching { LocalDate.parse(sunDate) }.getOrNull()?.takeIf { it.year in 1900..2100 }
            val zone = sunOffset.trim().toIntOrNull()?.takeIf { it in 2..12 }?.let { ZoneOffset.ofHours(it) }
            val solarDate = if (p != null && date != null && zone != null) solarDateForCivilDay(date, p.longitude, zone) else null
            if (solarDate != null && p != null && zone != null) {
                val solar = estimateSolarDay(solarDate, p.latitude, p.longitude)
                val twilight = estimateCivilTwilight(solarDate, p.latitude, p.longitude)
                val format = DateTimeFormatter.ofPattern("dd.MM HH:mm XXX", Locale.ROOT)
                fun interval(value: SolarDayEstimate?): String = when (value?.kind) {
                    DaylightKind.NORMAL -> "${value.sunrise?.atOffset(zone)?.format(format) ?: "—"} — ${value.sunset?.atOffset(zone)?.format(format) ?: "—"}"
                    DaylightKind.CONTINUOUS_DAY -> "Непрерывный световой период по модели"
                    DaylightKind.CONTINUOUS_NIGHT -> "Нет светового периода по модели"
                    DaylightKind.NEAR_POLAR_TRANSITION -> "Неопределённость около полярного перехода"
                    null -> "Нет расчёта"
                }
                Text("Восход / закат: ${interval(solar)}")
                Text("Границы гражданских сумерек: ${interval(twilight)}")
                solar?.daylightMinutes()?.let { Text("Световой день: ${it / 60} ч ${it % 60} мин") }
            } else Text("Укажите координаты, дату и часовой пояс именно выбранного региона.")
            Text("Приближённый расчёт без интернета для планирования возвращения. Не учитывает рельеф, облачность и лес; не определяет разрешённое время охоты.", style = MaterialTheme.typography.bodySmall)
        }
        "sources" -> {
            var query by rememberSaveable { mutableStateOf("") }
            var selectedId by rememberSaveable { mutableStateOf("") }
            var reviewedDate by rememberSaveable { mutableStateOf("") }
            Text("Справочник адресов, не база действующих норм. Добавлены 7 регионов и федеральные ресурсы; остальные регионы пока не включены.")
            Text("Адреса отобраны 14.12.2026. Сведения о сроках и ограничениях необходимо сверять перед выездом.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(query, { query = it.take(100) }, label = { Text("Поиск по региону или ведомству") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            val rows = filterHuntingSources(query)
            if (rows.isEmpty()) Text("Регион не найден. Очистите поиск и используйте федеральные источники.")
            for (source in rows) {
                Text(source.region, style = MaterialTheme.typography.labelLarge)
                Text(source.label, style = MaterialTheme.typography.titleSmall)
                Text(source.url, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(source.url)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Копировать ссылку")
                }
                OutlinedButton(onClick = {
                    if (selectedId != source.id) { selectedId = source.id; reviewedDate = "" }
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(if (selectedId == source.id) "Выбран для проверки" else "Отметить источник для проверки")
                }
            }
            val selected = huntingSources.singleOrNull { it.id == selectedId }
            if (selected != null) {
                Text("Личная проверка: ${selected.region} · ${selected.label}", style = MaterialTheme.typography.titleSmall)
                FieldNumericInput(reviewedDate, { reviewedDate = it }, "Дата проверки (ГГГГ-ММ-ДД)")
                Text(when (documentReviewStatus(reviewedDate, LocalDate.now())) {
                    DocumentReviewStatus.NOT_RECORDED -> "Дата не указана."
                    DocumentReviewStatus.INVALID_DATE -> "Дата некорректна или находится в будущем."
                    DocumentReviewStatus.REVIEW_TODAY -> "По вашим данным, проверка отмечена сегодня."
                    DocumentReviewStatus.REVIEW_AGAIN -> "Дата проверки прошла. Проверьте документы повторно."
                })
                Text("Дата сравнивается с часами устройства. Отметка не подтверждает законность охоты, действительность разрешения или содержание сайта; хранится только в состоянии экрана.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { selectedId = ""; reviewedDate = "" }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Сбросить отметку") }
            }
        }
        "rescue" -> {
            Text("При опасности звоните 112, если доступна связь. Сообщите ориентиры, число людей и состояние здоровья.", style = MaterialTheme.typography.bodyMedium)
            FieldNumericInput(latitude, { latitude = it }, "Широта, десятичные градусы")
            FieldNumericInput(longitude, { longitude = it }, "Долгота, десятичные градусы")
            FieldNumericInput(age, { age = it }, "Возраст координат, мин (необязательно)")
            val p = (CoordinateValidator.parse(latitude, longitude) as? CoordinateInputResult.Valid)?.coordinates
            val minutes = age.toIntOrNull()
            val brief = if (p != null && (age.isBlank() || minutes != null)) fieldRescueBrief(p.latitude, p.longitude, minutes) else null
            if (brief != null) Text(brief)
            OutlinedButton(onClick = { brief?.let { clipboard.setText(AnnotatedString(it)) } }, enabled = brief != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Копировать карточку") }
            Text("Координаты вводятся вручную. Ничего не отправляется автоматически. Копирование не является вызовом помощи.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
