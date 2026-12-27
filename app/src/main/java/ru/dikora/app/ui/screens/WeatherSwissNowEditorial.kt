package ru.dikora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherForecastPoint
import ru.dikora.app.ui.theme.DikoraAssetImage

/** Decorative bundled reference, never a photo of current conditions. */
@Composable
internal fun WeatherSwissNowHero(chrome: WeatherSwissCanonicalChrome) {
    Column(Modifier.fillMaxWidth().background(chrome.canvas)) {
        DikoraAssetImage(
            assetPath = "images/weather_hero.jpg", contentDescription = null,
            modifier = Modifier.fillMaxWidth().height(155.dp).testTag("weather-swiss-now-editorial-photo"),
            shape = RoundedCornerShape(0.dp), maxEdge = 640,
        )
        Text("Иллюстрация · не текущая погода",
            modifier = Modifier.fillMaxWidth().testTag("weather-swiss-now-editorial-caption")
                .padding(horizontal = 18.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = chrome.muted, textAlign = TextAlign.Center)
    }
}

private data class NowMetric(val tag: String, val label: String, val value: String, val full: String)

/** Presents only the already-selected, current sample and its existing stored forecast.
 * All selection, freshness, source, permission, and receipt decisions stay in WeatherScreen.
 * The pilot uses its own timestamp formatter and a separate tag namespace. */
@Composable
internal fun WeatherSwissNowEditorial(
    point: WeatherForecastPoint,
    forecast: WeatherForecast,
    now: Long,
    chrome: WeatherSwissCanonicalChrome,
    number: (Double?) -> String,
    timestamp: (Long) -> String,
    onOpenHours: (() -> Unit)? = null,
    onOpenDays: (() -> Unit)? = null,
    tagPrefix: String = "weather-swiss-now-",
) {
    Column(Modifier.fillMaxWidth().background(chrome.canvas)) {
        Column(Modifier.fillMaxWidth().testTag(tagPrefix + "summary"),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(timestamp(point.time), color = chrome.muted, style = MaterialTheme.typography.labelSmall)
            val temperature = point.temperatureC
            val cloud = point.cloudCoverPercent
            if (temperature != null || cloud != null) {
                val tempLabel = temperature?.let { "${number(it)} °C" }
                // Long legitimate numeric values receive their own full-width allocation.
                // No value or sign is invented by the layout.
                if (tempLabel != null && cloud != null && tempLabel.length <= 6) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) { WeatherSwissNowTemperature(tempLabel, chrome) }
                        Column(Modifier.weight(1f)) { WeatherSwissNowCloud(cloud, chrome) }
                    }
                } else {
                    tempLabel?.let { WeatherSwissNowTemperature(it, chrome) }
                    cloud?.let { WeatherSwissNowCloud(it, chrome) }
                }
            }
        }

        val metrics = buildList {
            point.windSpeedMps?.let {
                val value = "${number(it)} м/с" + (point.windDirectionDegrees?.let { a -> " · $a°" } ?: "")
                add(NowMetric("wind","ВЕТЕР",value,"Ветер: $value"))
            }
            point.humidityPercent?.let { add(NowMetric("humidity","ВЛАЖНОСТЬ","$it%","Влажность: $it%")) }
            point.pressureHpa?.let {
                val value="${number(it)} гПа"
                add(NowMetric("pressure","ДАВЛЕНИЕ",value,"Давление: $value"))
            }
        }
        if(metrics.isNotEmpty()){
            WeatherSwissNowDivider(chrome)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).testTag(tagPrefix + "metrics"),
                horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                metrics.forEach { metric ->
                    Box(Modifier.weight(1f).fillMaxHeight().heightIn(min=64.dp).testTag(tagPrefix+metric.tag),
                        contentAlignment=Alignment.Center) {
                        Column(Modifier.fillMaxWidth().clearAndSetSemantics { text=AnnotatedString(metric.full) },
                            horizontalAlignment=Alignment.CenterHorizontally) {
                            Text(metric.label, color=chrome.muted, style=MaterialTheme.typography.labelSmall,
                                fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
                            Text(metric.value, color=chrome.ink,style=MaterialTheme.typography.titleLarge.copy(fontSize=18.sp),
                                fontWeight=FontWeight.Black,textAlign=TextAlign.Center)
                        }
                    }
                }
            }
        }

        // Every other known field from the existing forecast card remains visible,
        // with the same units; omitted fields stay omitted.
        val detail = buildList {
            point.feelsLikeC?.let { add("Ощущается как: ${number(it)} °C") }
            point.precipitationProbabilityPercent?.let { add("Вероятность осадков: $it%") }
            point.precipitationMm?.let { add("Осадки: ${number(it)} мм") }
            point.precipitationNext6hMm?.let { add(weatherSixHourPrecipitationLabel(it)) }
            if(point.windSpeedMps==null)point.windDirectionDegrees?.let{add("Направление ветра: $it°")}
            point.windGustMps?.let { add("Порывы: ${number(it)} м/с") }
            point.visibilityKm?.let { add("Видимость: ${number(it)} км") }
            point.sunriseAt?.let { add("Восход: ${timestamp(it)}") }
            point.sunsetAt?.let { add("Закат: ${timestamp(it)}") }
        }
        if(detail.isNotEmpty()){
            WeatherSwissNowDivider(chrome)
            detail.forEach{Text(it,Modifier.fillMaxWidth().padding(vertical=3.dp),
                color=chrome.ink,style=MaterialTheme.typography.bodyMedium)}
        }

        // Read-only previews from the same confirmed forecast. Only existing future
        // timestamps and actual values are displayed; a missing field is not zero.
        val hours=forecast.hourly.asSequence().filter{it.time>=now}
            .mapNotNull{p->weatherSwissPreviewValue(p,number)?.let{p to it}}.take(5).toList()
        if(hours.isNotEmpty()){
            WeatherSwissNowDivider(chrome)
            WeatherSwissNowLabel("ПО ЧАСАМ",chrome)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).testTag(tagPrefix+"hours"),
                horizontalArrangement=Arrangement.spacedBy(4.dp)){
                hours.forEachIndexed{i,(p,value)->
                    val full=timestamp(p.time)
                    Column(Modifier.weight(1f).fillMaxHeight().heightIn(min=68.dp).testTag(tagPrefix+"hour-$i")
                        .semantics{contentDescription=full},horizontalAlignment=Alignment.CenterHorizontally){
                        Text(full.substringAfter(" · ",full),Modifier.fillMaxWidth(),color=chrome.muted,
                            style=MaterialTheme.typography.labelSmall,textAlign=TextAlign.Center)
                        Spacer(Modifier.height(6.dp))
                        Text(value,Modifier.fillMaxWidth(),color=chrome.ink,
                            style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
                    }
                }
            }
            onOpenHours?.let{TextButton(onClick=it,modifier=Modifier.align(Alignment.End)){Text("Все часы",color=chrome.functionalRed)}}
        }
        val days=forecast.daily.asSequence().filter{it.time>=now}
            .mapNotNull{p->weatherSwissPreviewValue(p,number)?.let{p to it}}.take(1).toList()
        if(days.isNotEmpty()){
            WeatherSwissNowDivider(chrome)
            WeatherSwissNowLabel("ПРОГНОЗ НА ДНИ",chrome)
            Column(Modifier.fillMaxWidth().testTag(tagPrefix+"days")){
                days.forEachIndexed{i,(p,value)->
                    val full=timestamp(p.time)
                    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).testTag(tagPrefix+"day-$i")
                        .semantics{contentDescription=full},verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.SpaceBetween){
                        Text(full.substringBefore(" · "),color=chrome.ink,style=MaterialTheme.typography.titleMedium,
                            fontWeight=FontWeight.Bold)
                        Text(value,color=chrome.ink,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                    }
                }
            }
            onOpenDays?.let{TextButton(onClick=it,modifier=Modifier.align(Alignment.End)){Text("Все дни",color=chrome.functionalRed)}}
        }
    }
}

@Composable
private fun WeatherSwissNowTemperature(label:String,chrome:WeatherSwissCanonicalChrome) {
    Text(label,Modifier.fillMaxWidth(),color=chrome.ink,
        style=MaterialTheme.typography.headlineLarge.copy(fontSize=54.sp,lineHeight=60.sp),fontWeight=FontWeight.Black)
    Text("Температура",style=MaterialTheme.typography.bodySmall,color=chrome.muted)
}

@Composable
private fun WeatherSwissNowCloud(percent:Int,chrome:WeatherSwissCanonicalChrome) {
    // The source supplies a cloud percentage, not a condition description.
    Text("Облачность: $percent%",Modifier.fillMaxWidth(),color=chrome.ink,
        style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
}

@Composable
private fun WeatherSwissNowLabel(label:String,chrome:WeatherSwissCanonicalChrome) {
    Text(label,Modifier.padding(top=10.dp,bottom=6.dp),color=chrome.functionalRed,
        style=MaterialTheme.typography.labelLarge.copy(letterSpacing=.6.sp),fontWeight=FontWeight.ExtraBold)
}

@Composable
private fun WeatherSwissNowDivider(chrome:WeatherSwissCanonicalChrome) {
    Box(Modifier.fillMaxWidth().padding(vertical=4.dp).height(1.dp).background(chrome.rule))
}

private fun weatherSwissPreviewValue(p:WeatherForecastPoint,number:(Double?)->String):String? =
    p.temperatureC?.let{"${number(it)} °C"}
        ?: p.windSpeedMps?.let{"Ветер: ${number(it)} м/с"}
        ?: p.humidityPercent?.let{"Влажность: $it%"}
        ?: p.pressureHpa?.let{"Давление: ${number(it)} гПа"}
        ?: p.cloudCoverPercent?.let{"Облачность: $it%"}
        ?: p.precipitationProbabilityPercent?.let{"Осадки: $it%"}
        ?: p.precipitationMm?.let{"Осадки: ${number(it)} мм"}
        ?: p.windGustMps?.let{"Порывы: ${number(it)} м/с"}
        ?: p.visibilityKm?.let{"Видимость: ${number(it)} км"}
        ?: p.feelsLikeC?.let{"Ощущается: ${number(it)} °C"}
        ?: p.precipitationNext6hMm?.let{"6 ч: ${weatherSixHourPrecipitationAmount(it)} мм"}
