package ru.dikora.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import kotlinx.coroutines.launch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DalveterV2DecorativeMotif
import ru.dikora.app.ui.theme.dalveterV2PanelChrome
import ru.dikora.app.ui.theme.resolveDalveterV2Presentation
import ru.dikora.app.data.appearance.AppearanceCardShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.isDalveterPremiumAppearance
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import ru.dikora.app.data.CoordinateDisplayFormat
import ru.dikora.app.data.PlaceCoordinateFormatter
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.core.*
import ru.dikora.app.data.map.OfflineGeodesy
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FieldCalculatorsPanel(planningOnly: Boolean = false) {
    var tool by rememberSaveable { mutableStateOf("") }
    val savedForms = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val premium = isDalveterPremiumAppearance(LocalDalveterAppearanceSettings.current)
    val colors = MaterialTheme.colorScheme
    val tools = listOf(
        Triple("travel", "Время движения", R.drawable.dv_phosphor_path_bold),
        Triple("bearing", "Расстояние и азимут", R.drawable.dv_phosphor_compass_bold),
        Triple("scale", "Масштаб карты", R.drawable.dv_tabler_ruler),
        Triple("coordinates", "Форматы координат", R.drawable.dv_phosphor_map_pin_bold),
        Triple("plus-code", "Код местоположения", R.drawable.dv_phosphor_map_pin_bold),
        Triple("gps-recording", "Запись GPS-трека", R.drawable.dv_phosphor_path_bold),
        Triple("gpx-preview", "Просмотр GPX-треков", R.drawable.dv_phosphor_path_bold),
        Triple("destination", "Точка по азимуту", R.drawable.dv_phosphor_navigation_arrow_bold),
        Triple("fuel", "Расход топлива", R.drawable.dv_phosphor_gas_can_bold),
        Triple("range", "Запас хода", R.drawable.dv_phosphor_gas_can_bold),
        Triple("power", "Запас энергии", R.drawable.dv_phosphor_battery_high_bold),
        Triple("supplies", "Запасы воды и продуктов", R.drawable.dv_phosphor_drop_bold),
        Triple("budget", "Бюджет поездки", R.drawable.dv_tabler_calculator)
    ).filter { !planningOnly || it.first in setOf("travel", "fuel", "range", "power", "supplies", "budget") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        tools.forEach { (id, label, icon) ->
            val expanded = tool == id
            val header = remember(id) { BringIntoViewRequester() }
            OutlinedButton(
                onClick = { tool = if (expanded) "" else id },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .bringIntoViewRequester(header)
                    .semantics { stateDescription = if (expanded) "Развёрнуто" else "Свёрнуто" },
                shape = DikoraTokens.controlRadius,
                colors = if (expanded) ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) else if (premium) ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.surfaceContainerHigh,
                    contentColor = colors.onSurface
                ) else ButtonDefaults.outlinedButtonColors(),
                // This is a genuine control, not a decorative card: preserve a
                // visible functional outline and a stronger selected boundary.
                border = if (premium) BorderStroke(1.dp, if (expanded) colors.primary else colors.outlineVariant)
                    else ButtonDefaults.outlinedButtonBorder(enabled = true)
            ) {
                if (premium) {
                    Box(
                        Modifier.size(32.dp).background(
                            if (expanded) colors.surface else colors.primaryContainer,
                            RoundedCornerShape(10.dp)
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        DalveterAssetIcon(icon, modifier = Modifier.size(24.dp),
                            tint = if (expanded) colors.primary else colors.onPrimaryContainer)
                    }
                    Spacer(Modifier.width(8.dp))
                } else {
                    DalveterAssetIcon(icon, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Text(label, modifier = Modifier.weight(1f))
                if (premium) {
                    Box(
                        Modifier.size(24.dp).background(
                            if (expanded) colors.surface else colors.surfaceContainerHighest,
                            CircleShape
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null, modifier = Modifier.size(20.dp),
                            tint = if (expanded) colors.primary else colors.onSurfaceVariant)
                    }
                } else {
                    Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
                }
            }
            if (expanded) {
                savedForms.SaveableStateProvider(id) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (id) {
                            "travel" -> FieldTravelCalculator()
                            "bearing" -> FieldBearingCalculator()
                            "scale" -> FieldScaleCalculator()
                            "coordinates" -> FieldCoordinateConverter()
                            "plus-code" -> FieldPlusCodePanel()
                            "gps-recording" -> TrackRecordingPanel()
                            "gpx-preview" -> TrackGpxPreviewPanel()
                            "destination" -> FieldDestinationCalculator()
                            "fuel" -> FieldFuelCalculator()
                            "range" -> FieldFuelRangeCalculator()
                            "power" -> FieldPowerCalculator()
                            "supplies" -> FieldSuppliesCalculator()
                            "budget" -> FieldBudgetCalculator()
                        }
                        TextButton(
                            onClick = {
                                focus.clearFocus()
                                tool = ""
                                scope.launch {
                                    // Let the expanded body leave layout before scrolling to its header.
                                    withFrameNanos { }
                                    header.bringIntoView()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("Свернуть: $label") }
                    }
                }
            }
        }
        Text("Расчёты автономные и ориентировочные. Не учитывают проходимость, рельеф, погоду и препятствия.",
            modifier = if (premium) Modifier.fillMaxWidth() else Modifier,
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun FieldNumericInput(value: String, onChange: (String) -> Unit, label: String, wrapLabel: Boolean = false) {
    FieldLabeledInput(value, { onChange(it.take(20)) }, label, wrapLabel)
}

@Composable
internal fun FieldCoordinateInput(value: String, onChange: (String) -> Unit, label: String, wrapLabel: Boolean = false) {
    FieldLabeledInput(value, { onChange(CoordinateValidator.boundedEditorInput(it)) }, label, wrapLabel)
}

@Composable
private fun FieldLabeledInput(value: String, onChange: (String) -> Unit, label: String, wrapLabel: Boolean) {
    if (wrapLabel && LocalDensity.current.fontScale >= 1.3f) {
        Column(Modifier.fillMaxWidth()) {
            Text(label, modifier = Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(value, onChange, singleLine = true,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label })
        }
    } else {
        OutlinedTextField(value, onChange, label = { Text(label) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun FieldTravelCalculator() {
    var distance by rememberSaveable { mutableStateOf("") }
    var speed by rememberSaveable { mutableStateOf("") }
    var breaks by rememberSaveable { mutableStateOf("0") }
    var available by rememberSaveable { mutableStateOf("") }
    var reserve by rememberSaveable { mutableStateOf("0") }
    FieldNumericInput(distance, { distance = it }, "Расстояние по маршруту, км")
    FieldNumericInput(speed, { speed = it }, "Средняя скорость движения, км/ч")
    FieldNumericInput(breaks, { breaks = it }, "Сумма остановок, мин")
    val d = parseFieldDecimal(distance)
    val v = parseFieldDecimal(speed)
    val b = breaks.toIntOrNull()
    val estimate = if (d != null && v != null && b != null) estimateFieldTravel(d, v, b) else null
    fun duration(minutes: Long) = "${minutes / 60} ч ${minutes % 60} мин"
    if (estimate != null) {
        Text("Движение: ${duration(estimate.movingMinutes)}")
        Text("Всего: ${duration(estimate.totalMinutes)}", style = MaterialTheme.typography.titleMedium)
        Text("Запас времени на возвращение", style = MaterialTheme.typography.titleSmall)
        FieldNumericInput(available, { available = it }, "Доступно до контрольного времени, мин")
        FieldNumericInput(reserve, { reserve = it }, "Дополнительный резерв, мин")
        val budget = reserve.toIntOrNull()?.let { compareFieldReturnBudget(estimate, available.toIntOrNull(), it) }
        if (budget != null) {
            Text("С учётом резерва: ${duration(budget.requiredMinutes)}")
            Text(if (budget.shortfallMinutes > 0) "Расчётный дефицит: ${duration(budget.shortfallMinutes)}" else "Расчётный остаток: ${duration(budget.spareMinutes)}",
                color = if (budget.shortfallMinutes > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        } else Text("Введите доступное время (0–525 600 мин) и резерв (0–10 080 мин). Неизвестное время не считается нулём.", style = MaterialTheme.typography.bodySmall)
        Text("Сравнение по введённым данным; не подтверждает безопасное возвращение и не меняет контрольное время SAFETY.", style = MaterialTheme.typography.bodySmall)
    } else Text("Укажите расстояние 0–10 000 км, скорость 0,01–300 км/ч и остановки 0–10 080 мин.", style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun FieldBearingCalculator() {
    var latA by rememberSaveable { mutableStateOf("") }
    var lonA by rememberSaveable { mutableStateOf("") }
    var latB by rememberSaveable { mutableStateOf("") }
    var lonB by rememberSaveable { mutableStateOf("") }
    FieldCoordinateInput(latA, { latA = it }, "Широта точки A")
    FieldCoordinateInput(lonA, { lonA = it }, "Долгота точки A")
    FieldCoordinateInput(latB, { latB = it }, "Широта точки B")
    FieldCoordinateInput(lonB, { lonB = it }, "Долгота точки B")
    val from = (CoordinateValidator.parse(latA, lonA) as? CoordinateInputResult.Valid)?.coordinates
    val to = (CoordinateValidator.parse(latB, lonB) as? CoordinateInputResult.Valid)?.coordinates
    val forward = if (from != null && to != null) OfflineGeodesy.leg(from, to) else null
    val back = if (from != null && to != null) OfflineGeodesy.leg(to, from) else null
    fun bearing(value: Double?) = value?.let { "${it.roundToInt() % 360}° ${OfflineGeodesy.cardinalDirection(it).orEmpty()}" } ?: "не определён"
    if (forward != null) {
        Text(String.format(Locale.getDefault(), "По прямой: %.3f км", forward.meters / 1000), style = MaterialTheme.typography.titleMedium)
        Text("Начальный азимут A → B: ${bearing(forward.bearingDegrees)}")
        Text("Начальный азимут B → A: ${bearing(back?.bearingDegrees)}")
    } else Text("Введите обе пары координат в десятичных градусах.", style = MaterialTheme.typography.bodySmall)
    Text("Приближённый расчёт по сферической модели Земли, без учёта рельефа. Азимут от истинного, а не магнитного севера. Обратный азимут рассчитывается отдельно.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun FieldScaleCalculator() {
    var centimeters by rememberSaveable { mutableStateOf("") }
    var denominator by rememberSaveable { mutableStateOf("50000") }
    FieldNumericInput(centimeters, { centimeters = it }, "Измерено на карте, см")
    FieldNumericInput(denominator, { denominator = it }, "Масштаб 1 : …")
    val cm = parseFieldDecimal(centimeters)
    val scale = denominator.toLongOrNull()
    val meters = if (cm != null && scale != null) mapScaleDistanceMeters(cm, scale) else null
    if (meters != null) Text("На местности по масштабу: ${meters.toPlainString()} м", style = MaterialTheme.typography.titleMedium)
    else Text("Укажите измеренное расстояние и положительный знаменатель масштаба.", style = MaterialTheme.typography.bodySmall)
}


@Composable
internal fun FieldCoordinateConverter(compactLabels: Boolean = false) {
    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    FieldCoordinateInput(latitude, { latitude = it }, "Широта, десятичные градусы", wrapLabel = compactLabels)
    FieldCoordinateInput(longitude, { longitude = it }, "Долгота, десятичные градусы", wrapLabel = compactLabels)
    val input = CoordinateValidator.parse(latitude, longitude)
    val coordinates = (input as? CoordinateInputResult.Valid)?.coordinates
    if (coordinates == null) {
        if (input is CoordinateInputResult.Invalid) {
            Text(input.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        } else {
            Text("Введите обе координаты. Отрицательные значения соответствуют югу и западу.", style = MaterialTheme.typography.bodySmall)
        }
    } else {
        CoordinateDisplayFormat.entries.forEach { format ->
            val result = PlaceCoordinateFormatter.format(coordinates.latitude, coordinates.longitude, format)
            Text(format.label, style = MaterialTheme.typography.labelLarge)
            Text(result, style = MaterialTheme.typography.bodyLarge)
            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(result)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Копировать: ${format.label}")
            }
        }
        Text("Форматы округляются для отображения. Исходные координаты не изменяются.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun FieldFuelCalculator() {
    var distance by rememberSaveable { mutableStateOf("") }
    var consumption by rememberSaveable { mutableStateOf("") }
    var reserve by rememberSaveable { mutableStateOf("0") }
    FieldNumericInput(distance, { distance = it }, "Полный путь, км")
    FieldNumericInput(consumption, { consumption = it }, "Расход, л/100 км")
    FieldNumericInput(reserve, { reserve = it }, "Дополнительный запас, %")
    val d = parseFieldDecimal(distance)
    val c = parseFieldDecimal(consumption)
    val r = reserve.toIntOrNull()
    val estimate = if (d != null && c != null && r != null) estimateFieldFuel(d, c, r) else null
    if (estimate != null) {
        FieldPassiveV2Result("fuel") {
            Text("Расход: ${estimate.requiredLiters.toPlainString()} л")
            Text("С запасом: ${estimate.withReserveLiters.toPlainString()} л", style = MaterialTheme.typography.titleMedium)
        }
    } else Text("Путь 0–10 000 км, расход больше нуля, запас 0–100%.", style = MaterialTheme.typography.bodySmall)
    Text("Используйте фактический расход. Учитывайте обратный путь, температуру, нагрузку и объезды.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun FieldPowerCalculator() {
    var capacity by rememberSaveable { mutableStateOf("") }
    var useMah by rememberSaveable { mutableStateOf(false) }
    var mah by rememberSaveable { mutableStateOf("") }
    var voltage by rememberSaveable { mutableStateOf("") }
    var watts by rememberSaveable { mutableStateOf("") }
    var percent by rememberSaveable { mutableStateOf("80") }
    OutlinedButton(onClick = { useMah = !useMah }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(if (useMah) "Ввод в мА·ч · перейти к Вт·ч" else "Ввод в Вт·ч · перейти к мА·ч")
    }
    if (useMah) {
        FieldNumericInput(mah, { mah = it }, "Ёмкость, мА·ч")
        FieldNumericInput(voltage, { voltage = it }, "Номинальное напряжение батареи, В")
        Text("Берите номинальное напряжение, указанное для этой ёмкости, а не напряжение USB-выхода.", style = MaterialTheme.typography.bodySmall)
    } else FieldNumericInput(capacity, { capacity = it }, "Ёмкость источника, Вт·ч")
    FieldNumericInput(watts, { watts = it }, "Средняя нагрузка, Вт")
    FieldNumericInput(percent, { percent = it }, "Доступная доля ёмкости, %")
    val c = if (useMah) {
        val m = parseFieldDecimal(mah)
        val v = parseFieldDecimal(voltage)
        if (m != null && v != null) fieldBatteryCapacityWh(m, v) else null
    } else parseFieldDecimal(capacity)
    if (useMah && c != null) Text("Номинальная энергия: ${c.stripTrailingZeros().toPlainString()} Вт·ч")
    val w = parseFieldDecimal(watts)
    val p = percent.toIntOrNull()
    val estimate = if (c != null && w != null && p != null) estimateFieldPower(c, w, p) else null
    if (estimate != null) {
        FieldPassiveV2Result("power") {
            Text("Доступная энергия: ${estimate.usableWh.toPlainString()} Вт·ч")
            Text("Расчётное время: ${estimate.runtimeHours.toPlainString()} ч", style = MaterialTheme.typography.titleMedium)
        }
    } else Text("Введите ёмкость, нагрузку от 0,01 Вт и доступную долю 1–100%.", style = MaterialTheme.typography.bodySmall)
    Text("Это расчёт по вашим данным, не гарантия работы связи. Потери преобразования, холод и старение аккумулятора уменьшают доступную энергию.", style = MaterialTheme.typography.bodySmall)
}

/** Passive computed values only. Keep all original inputs, caveats, errors, and
 * non-V2/low-space/accessibility layouts outside this visual enclosure. */
@Composable
private fun FieldPassiveV2Result(scope: String, content: @Composable () -> Unit) {
    val appearance = LocalDalveterAppearanceSettings.current
    val colors = MaterialTheme.colorScheme
    val configuration = LocalConfiguration.current
    val fontScale = LocalDensity.current.fontScale
    val v2 = resolveDalveterV2Presentation(appearance, colors)
        ?.takeIf { it.strength > 0f && fontScale < 1.3f &&
            configuration.screenWidthDp >= 360 && configuration.screenHeightDp >= 600 }
    if (v2 == null) {
        content()
        return
    }
    val shape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 24.dp else 16.dp)
    val tag = "dv_field_v2_${scope}_result"
    Column(Modifier.fillMaxWidth().dalveterV2PanelChrome(v2, shape).testTag(tag).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        content()
        DalveterV2DecorativeMotif(Modifier.fillMaxWidth().height(12.dp).testTag(tag + "_motif"), appearance, colors)
    }
}

@Composable
private fun FieldDestinationCalculator() {
    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }
    var bearing by rememberSaveable { mutableStateOf("") }
    var distance by rememberSaveable { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    FieldCoordinateInput(latitude, { latitude = it }, "Начальная широта")
    FieldCoordinateInput(longitude, { longitude = it }, "Начальная долгота")
    FieldNumericInput(bearing, { bearing = it }, "Истинный азимут, °")
    FieldNumericInput(distance, { distance = it }, "Расстояние, км")
    val origin = (CoordinateValidator.parse(latitude, longitude) as? CoordinateInputResult.Valid)?.coordinates
    val azimuth = parseFieldDecimal(bearing)?.toDouble()
    val km = parseFieldDecimal(distance)?.toDouble()
    val target = if (origin != null && azimuth != null && km != null) OfflineGeodesy.destination(origin, azimuth, km * 1000) else null
    if (target != null) {
        val signed = String.format(Locale.ROOT, "%.6f, %.6f", target.latitude, target.longitude)
        Text("Расчётная точка: $signed", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(signed)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Копировать координаты") }
    } else Text("Введите координаты, азимут 0–360° и расстояние 0–10 000 км. На полюсах направление не определено.", style = MaterialTheme.typography.bodySmall)
    Text("Сферическая модель Земли, без учёта рельефа и магнитного склонения. Не используйте как единственный способ навигации.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun FieldSuppliesCalculator() {
    var food by rememberSaveable { mutableStateOf(false) }
    var hours by rememberSaveable { mutableStateOf("") }
    var participants by rememberSaveable { mutableStateOf("1") }
    var waterRate by rememberSaveable { mutableStateOf("") }
    var foodRate by rememberSaveable { mutableStateOf("") }
    var waterStock by rememberSaveable { mutableStateOf("") }
    var foodStock by rememberSaveable { mutableStateOf("") }
    var reserve by rememberSaveable { mutableStateOf("0") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FilterChip(selected = !food, onClick = { food = false }, label = { Text("Вода") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp))
        FilterChip(selected = food, onClick = { food = true }, label = { Text("Продукты") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp))
    }
    val unit = if (food) "кг" else "л"
    val rate = if (food) foodRate else waterRate
    val stock = if (food) foodStock else waterStock
    FieldNumericInput(hours, { hours = it }, "Длительность, ч")
    FieldNumericInput(participants, { participants = it }, "Участники")
    FieldNumericInput(rate, { if (food) foodRate = it else waterRate = it }, "Ваша норма на человека в сутки, $unit")
    val stockLimit = 64 // Match parseFieldDecimal; retain one extra character to reject an oversized paste.
    val a = parseFieldDecimal(stock)
    val invalidStock = stock.length > stockLimit || (stock.isNotBlank() && a == null)
    OutlinedTextField(stock, { input ->
        val bounded = input.take(stockLimit + 1)
        if (food) foodStock = bounded else waterStock = bounded
    }, label = { Text("В наличии, $unit (необязательно)") }, singleLine = true,
        isError = invalidStock, modifier = Modifier.fillMaxWidth())
    FieldNumericInput(reserve, { reserve = it }, "Запас, %")
    val h = parseFieldDecimal(hours); val n = participants.toIntOrNull(); val r = parseFieldDecimal(rate)
    val percent = reserve.toIntOrNull()
    val result = if (h != null && n != null && r != null && percent != null && !invalidStock)
        estimateFieldSupplies(h, n, r, a, percent) else null
    if (invalidStock) {
        Text("Проверьте значение «В наличии». Если количество неизвестно, оставьте поле пустым.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    } else if (result != null) {
        Text("По вашим данным: ${result.required.toPlainString()} $unit", style = MaterialTheme.typography.titleMedium)
        result.deficit?.let { deficit ->
            if (deficit.signum() > 0) Text("Не хватает до расчётного количества: ${deficit.toPlainString()} $unit", color = MaterialTheme.colorScheme.error)
            else Text("Остаток сверх расчётного количества: ${result.surplus?.toPlainString()} $unit")
        } ?: Text("Наличие не указано — сравнение невозможно.")
    } else Text("Длительность больше 0 и до 720 ч, 1–100 участников, положительная норма до 1000, запас 0–100%.", style = MaterialTheme.typography.bodySmall)
    Text("Нормы задаёте вы. Расчёт не определяет безопасное количество воды или пищи, не учитывает жару, нагрузки и доступность пополнения.", style = MaterialTheme.typography.bodySmall)
}


@Composable
private fun FieldBudgetCalculator() {
    var budget by rememberSaveable { mutableStateOf("") }
    var transport by rememberSaveable { mutableStateOf("") }
    var food by rememberSaveable { mutableStateOf("") }
    var gear by rememberSaveable { mutableStateOf("") }
    var stay by rememberSaveable { mutableStateOf("") }
    var other by rememberSaveable { mutableStateOf("") }
    var reserve by rememberSaveable { mutableStateOf("0") }
    var participants by rememberSaveable { mutableStateOf("1") }
    Text("Плановые расходы в рублях. Пустая категория считается нулём; суммы не сохраняются в журнале.", style = MaterialTheme.typography.bodySmall)
    FieldBudgetInput(budget, { budget = it }, "Планируемый бюджет, ₽")
    FieldBudgetInput(transport, { transport = it }, "Транспорт, ₽")
    FieldBudgetInput(food, { food = it }, "Продукты, ₽")
    FieldBudgetInput(gear, { gear = it }, "Снаряжение, ₽")
    FieldBudgetInput(stay, { stay = it }, "Проживание, ₽")
    FieldBudgetInput(other, { other = it }, "Прочее, ₽")
    FieldBudgetInput(reserve, { reserve = it }, "Резерв на непредвиденные расходы, %")
    FieldBudgetInput(participants, { participants = it }, "Количество участников")
    val categories = listOf(transport, food, gear, stay, other)
    val tooLong = (categories + listOf(budget, reserve, participants)).any { it.length > FIELD_BUDGET_INPUT_LIMIT }
    val planned = parseFieldMoneyKopecks(budget)
    val costs = categories.map { if (it.isBlank()) 0L else parseFieldMoneyKopecks(it) }
    val reservePercent = reserve.toIntOrNull()
    val people = participants.toIntOrNull()
    val estimate = if (!tooLong && planned != null && costs.all { it != null } && reservePercent != null && people != null)
        estimateFieldGroupBudget(planned, costs.filterNotNull(), reservePercent, people) else null
    if (tooLong) {
        Text("Слишком длинное значение. Проверь вставленные суммы и числа.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error)
    } else if (estimate == null) {
        Text("Введите неотрицательные суммы с точностью до двух знаков после запятой, резерв 0–100% и 1–100 участников.", style = MaterialTheme.typography.bodySmall)
    } else {
        Text("Расходы без резерва: ${formatFieldMoney(estimate.baseKopecks)}")
        Text("Дополнительный резерв: ${formatFieldMoney(estimate.reserveKopecks)}")
        Text("Всего с резервом: ${formatFieldMoney(estimate.totalKopecks)}", style = MaterialTheme.typography.titleMedium)
        Text("Остаток: ${formatFieldMoney(estimate.remainingKopecks)}")
        if (estimate.overrunKopecks > 0) Text("Превышение: ${formatFieldMoney(estimate.overrunKopecks)}", color = MaterialTheme.colorScheme.error)
        if (estimate.higherShareCount == 0) {
            Text("На участника: ${formatFieldMoney(estimate.lowerShareKopecks)}")
        } else {
            Text("Распределение без потери копеек:")
            Text("${estimate.higherShareCount} чел. × ${formatFieldMoney(estimate.higherShareKopecks)}")
            Text("${estimate.participants - estimate.higherShareCount} чел. × ${formatFieldMoney(estimate.lowerShareKopecks)}")
        }
        Text("Резерв не является фактически потраченной суммой.", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { budget = ""; transport = ""; food = ""; gear = ""; stay = ""; other = ""; reserve = "0"; participants = "1" }) { Text("Очистить расчёт") }
    }
}

private const val FIELD_BUDGET_INPUT_LIMIT = 64

@Composable
private fun FieldBudgetInput(value: String, onChange: (String) -> Unit, label: String) {
    // Preserve one extra character as an invalid-length marker instead of calculating a valid prefix.
    OutlinedTextField(value, { onChange(it.take(FIELD_BUDGET_INPUT_LIMIT + 1)) },
        label = { Text(label) }, singleLine = true, isError = value.length > FIELD_BUDGET_INPUT_LIMIT,
        modifier = Modifier.fillMaxWidth())
}

@Composable
private fun FieldFuelRangeCalculator() {
    var stock by rememberSaveable { mutableStateOf("") }
    var rate by rememberSaveable { mutableStateOf("") }
    var reserve by rememberSaveable { mutableStateOf("20") }
    FieldFuelRangeInput(stock, { stock = it }, "Доступное топливо, л")
    FieldFuelRangeInput(rate, { rate = it }, "Фактический расход, л/100 км")
    FieldFuelRangeInput(reserve, { reserve = it }, "Дополнительный запас, %")
    val available = parseFieldDecimal(stock)
    val consumption = parseFieldDecimal(rate)
    val percent = reserve.takeIf { it.length in 1..3 && it.all { c -> c in '0'..'9' } }?.toIntOrNull()
    val estimate = if (available != null && consumption != null && percent != null)
        estimateFieldFuelRange(available, consumption, percent) else null
    if (estimate == null) {
        Text("Введите запас 0–10 000 л, расход 0,01–1 000 л/100 км и резерв 0–100%.",
            style = MaterialTheme.typography.bodySmall)
    } else {
        Text("Без резерва: ${estimate.withoutReserveKm.toPlainString()} км")
        Text("С резервом: ${estimate.withReserveKm.toPlainString()} км",
            style = MaterialTheme.typography.titleMedium)
    }
    Text("Резерв добавляется к расчётному расходу на весь путь. Это ориентир, а не гарантия запаса хода. Учитывайте обратный путь, холод, рельеф, нагрузку и объезды.",
        style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun FieldFuelRangeInput(value: String, onChange: (String) -> Unit, label: String) {
    // At most one character beyond the parser limit: an oversized paste remains invalid.
    OutlinedTextField(value = value, onValueChange = { onChange(it.take(65)) },
        label = { Text(label) }, singleLine = true, isError = value.length > 64,
        modifier = Modifier.fillMaxWidth())
    if (value.length > 64) Text("Слишком длинное значение. Введите число заново.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}
