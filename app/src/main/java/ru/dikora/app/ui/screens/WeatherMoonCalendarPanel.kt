package ru.dikora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.R
import ru.dikora.app.data.weather.ApproxMoonPhase
import ru.dikora.app.data.weather.WeatherMoonDay
import ru.dikora.app.data.weather.weatherMoonCalendar
import ru.dikora.app.ui.theme.DalveterAssetIcon
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val lunarGreen = Color(0xFF103524)
private val lunarGold = Color(0xFFF9E6C7)
private val lunarMuted = Color(0xFFDCE9E1)

@Composable
private fun MoonPhaseGlyph(phase: ApproxMoonPhase?, modifier: Modifier, tint: Color) {
    val icon = when (phase) {
        ApproxMoonPhase.NEW -> R.drawable.dv_weather_moon_new
        ApproxMoonPhase.WAXING_CRESCENT -> R.drawable.dv_weather_moon_waxing_crescent
        ApproxMoonPhase.FIRST_QUARTER -> R.drawable.dv_weather_moon_first_quarter
        ApproxMoonPhase.WAXING_GIBBOUS -> R.drawable.dv_weather_moon_waxing_gibbous
        ApproxMoonPhase.FULL -> R.drawable.dv_weather_moon_full
        ApproxMoonPhase.WANING_GIBBOUS -> R.drawable.dv_weather_moon_waning_gibbous
        ApproxMoonPhase.LAST_QUARTER -> R.drawable.dv_weather_moon_last_quarter
        ApproxMoonPhase.WANING_CRESCENT -> R.drawable.dv_weather_moon_waning_crescent
        null -> null
    }
    if (icon != null) DalveterAssetIcon(icon, modifier, tint = tint)
    else Box(modifier, contentAlignment = Alignment.Center) { Text("—", color = tint) }
}

@Composable
private fun MoonAction(label: String, enabled: Boolean, click: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = click, enabled = enabled, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
        Text(label, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun WeatherMoonCalendarPanel(
    now: Instant, zone: ZoneId, selectedDate: LocalDate, phase: ApproxMoonPhase?, illuminated: Double?,
    zones: List<Pair<String, String>>, selectedZone: Int, onZone: (Int) -> Unit, onDate: (LocalDate) -> Unit,
) {
    val today = now.atZone(zone).toLocalDate()
    val currentMonth = YearMonth.from(today)
    val month = YearMonth.from(selectedDate)
    val minMonth = currentMonth.minusMonths(12)
    val maxMonth = currentMonth.plusMonths(12)
    val calendar = remember(month, zone, now) { weatherMoonCalendar(month, zone, now) }
    var chooseZone by remember { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf(false) }
    val monthName = remember(month) {
        val ru = Locale("ru", "RU")
        month.format(DateTimeFormatter.ofPattern("LLLL yyyy", ru)).replaceFirstChar { it.titlecase(ru) }
    }
    fun shiftMonth(amount: Long) {
        val target = month.plusMonths(amount)
        if (target in minMonth..maxMonth) onDate(target.atDay(minOf(selectedDate.dayOfMonth, target.lengthOfMonth())))
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { chooseZone = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(18.dp)) { Text("Часовой пояс · " + zones[selectedZone].second) }
            DropdownMenu(expanded = chooseZone, onDismissRequest = { chooseZone = false }) {
                zones.forEachIndexed { index, item ->
                    DropdownMenuItem(text = { Text(item.second) }, onClick = { chooseZone = false; onZone(index) })
                }
            }
        }
        // The illustration is a phase symbol, not an observation or an ephemeris.
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF09271B), lunarGreen, Color(0xFF1F4A35))))
            .padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Дата · $selectedDate", style = MaterialTheme.typography.labelLarge, color = lunarMuted)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 260.dp || LocalDensity.current.fontScale >= 1.3f
                val label: @Composable ColumnScope.() -> Unit = {
                    Text("Фаза Луны: ${phase?.label ?: "не рассчитана"}", style = MaterialTheme.typography.titleLarge,
                        color = Color.White, fontWeight = FontWeight.Bold)
                    Text(illuminated?.let { "Освещённость диска · около ${(it*100.0).toInt()} %" } ?: "Освещённость · —",
                        style = MaterialTheme.typography.bodyMedium, color = lunarMuted)
                }
                if (stacked) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoonPhaseGlyph(phase, Modifier.size(66.dp), lunarGold)
                    label()
                } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(80.dp).background(Color.White.copy(alpha=.09f), CircleShape), contentAlignment=Alignment.Center) {
                        MoonPhaseGlyph(phase, Modifier.size(62.dp), lunarGold)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp), content = label)
                }
            }
            Text("Приблизительная фаза", style = MaterialTheme.typography.labelSmall, color = lunarMuted)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stacked = maxWidth < 300.dp || LocalDensity.current.fontScale >= 1.3f
            val previous = selectedDate.minusDays(1)
            val next = selectedDate.plusDays(1)
            val canPrevious = YearMonth.from(previous) >= minMonth
            val canNext = YearMonth.from(next) <= maxMonth
            if (stacked) Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                MoonAction("−1 день", canPrevious, { onDate(previous) }, Modifier.fillMaxWidth())
                MoonAction("Сегодня", true, { onDate(today) }, Modifier.fillMaxWidth())
                MoonAction("+1 день", canNext, { onDate(next) }, Modifier.fillMaxWidth())
            } else Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MoonAction("−1 день", canPrevious, { onDate(previous) }, Modifier.weight(1f))
                MoonAction("Сегодня", true, { onDate(today) }, Modifier.weight(1f))
                MoonAction("+1 день", canNext, { onDate(next) }, Modifier.weight(1f))
            }
        }
        Text("Календарь фаз", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
        Card(shape = RoundedCornerShape(22.dp), modifier=Modifier.fillMaxWidth(),
            colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(6.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val stacked = maxWidth < 300.dp || LocalDensity.current.fontScale >= 1.3f
                    val prev: @Composable (Modifier) -> Unit = { m -> MoonAction("‹", month > minMonth, { shiftMonth(-1) },
                        m.testTag("weather-moon-prev-month").semantics { contentDescription = "Предыдущий месяц" }) }
                    val next: @Composable (Modifier) -> Unit = { m -> MoonAction("›", month < maxMonth, { shiftMonth(1) },
                        m.testTag("weather-moon-next-month").semantics { contentDescription = "Следующий месяц" }) }
                    val title: @Composable (Modifier) -> Unit = { m -> Text(monthName, modifier=m.testTag("weather-moon-month-title"),
                        textAlign=TextAlign.Center, fontWeight=FontWeight.Bold, style=MaterialTheme.typography.titleMedium) }
                    if (stacked) Column(Modifier.fillMaxWidth(), horizontalAlignment=Alignment.CenterHorizontally) {
                        title(Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            prev(Modifier.weight(1f)); next(Modifier.weight(1f))
                        }
                    } else Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                        prev(Modifier.size(48.dp)); title(Modifier.weight(1f)); next(Modifier.size(48.dp))
                    }
                }
                if (calendar == null) Text("Нет расчёта для этого месяца", Modifier.padding(8.dp))
                else BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val grid = maxWidth >= 336.dp && LocalDensity.current.fontScale <= 1.15f
                    if (grid) Column(Modifier.fillMaxWidth().testTag("weather-moon-calendar-grid")) {
                        Row(Modifier.fillMaxWidth()) {
                            listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach { label ->
                                Text(label, Modifier.weight(1f).padding(vertical=4.dp), textAlign=TextAlign.Center,
                                    style=MaterialTheme.typography.labelSmall, color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        calendar.weeks.forEach { week ->
                            Row(Modifier.fillMaxWidth()) {
                                week.forEach { day ->
                                    if (day == null) Spacer(Modifier.weight(1f).height(58.dp))
                                    else MoonCalendarDay(day, selectedDate, false, onDate, Modifier.weight(1f))
                                }
                            }
                        }
                    } else Column(Modifier.fillMaxWidth().testTag("weather-moon-calendar-list"),
                        verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        calendar.weeks.flatten().filterNotNull().forEach { day ->
                            MoonCalendarDay(day, selectedDate, true, onDate, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        TextButton(onClick = { note = !note }, modifier = Modifier.heightIn(min=48.dp)) {
            Text(if (note) "Скрыть примечание о точности" else "О точности расчёта")
        }
        if (note) Text("Приближённый расчёт по среднему синодическому обращению Луны, не эфемерида. Не используйте для решений о безопасности.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MoonCalendarDay(day: WeatherMoonDay, selectedDate: LocalDate, list: Boolean,
    onDate: (LocalDate) -> Unit, modifier: Modifier) {
    val isSelected = day.date == selectedDate
    val round = RoundedCornerShape(if (list) 13.dp else 11.dp)
    val fill = if (isSelected) lunarGreen else MaterialTheme.colorScheme.surface
    val ink = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
    val glyph = if (isSelected) lunarGold else MaterialTheme.colorScheme.onSurface
    val cell = modifier.heightIn(min=if (list) 48.dp else 58.dp)
        .clip(round).background(fill)
        .then(if (day.today && !isSelected) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, round) else Modifier)
        .clickable { onDate(day.date) }
        .testTag("weather-moon-day-${day.date}")
        .semantics {
            selected = isSelected
            contentDescription = "${day.date}, ${day.phase?.label ?: "фаза не рассчитана"}" +
                (day.illuminatedPercent?.let { ", около $it %" } ?: "") + if (day.today) ", сегодня" else ""
        }
    if (list) Row(cell.padding(horizontal=10.dp, vertical=8.dp), verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        MoonPhaseGlyph(day.phase, Modifier.size(27.dp), glyph)
        Column(Modifier.weight(1f)) {
            Text("${day.date.dayOfMonth}", color=ink, fontWeight=FontWeight.Bold)
            Text(day.phase?.label ?: "—", color=ink, style=MaterialTheme.typography.bodyMedium)
        }
        day.illuminatedPercent?.let { Text("$it%", color=ink, style=MaterialTheme.typography.labelMedium) }
    } else Column(cell.padding(vertical=3.dp), horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.Center) {
        Text("${day.date.dayOfMonth}", style=MaterialTheme.typography.labelMedium, color=ink,
            fontWeight=if (day.today || isSelected) FontWeight.Bold else FontWeight.Normal)
        MoonPhaseGlyph(day.phase, Modifier.size(20.dp), glyph)
    }
}
