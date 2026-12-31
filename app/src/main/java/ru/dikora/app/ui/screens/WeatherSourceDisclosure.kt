package ru.dikora.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import ru.dikora.app.data.weather.WeatherForecastPoint
import ru.dikora.app.data.weather.WeatherConditionClassifier
import ru.dikora.app.data.weather.WeatherConditionIcon
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

/** Compact visible attribution, full unmodified receipt and explicit license navigation on tap. */
@Composable
internal fun WeatherSourceDisclosure(
    summary: String,
    fullText: String,
    tag: String,
    foreground: Color,
    isMet: Boolean,
    modifier: Modifier = Modifier,
    summaryStyle: TextStyle? = null,
) {
    var open by rememberSaveable(fullText) { mutableStateOf(false) }
    var linkError by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp)
        .clickable(role = Role.Button, onClickLabel = "Источник и лицензия") { open = true }
        .testTag(tag).clearAndSetSemantics {
            text = AnnotatedString(fullText)
            role = Role.Button
            onClick(label = "Источник и лицензия") { open = true; true }
        }.padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(summary, modifier = Modifier.weight(1f), color = foreground, style = summaryStyle ?: MaterialTheme.typography.labelSmall)
        Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = null, tint = foreground, modifier = Modifier.size(20.dp))
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false; linkError = false },
        title = { Text("Источник и лицензия") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(fullText, modifier = Modifier.testTag("v163-source-full-details"),
                    style = MaterialTheme.typography.bodyMedium)
                if (isMet) {
                    TextButton(onClick = { linkError = runCatching { uriHandler.openUri("https://api.met.no/") }.isFailure },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v163-source-open-provider")) {
                        Text("MET Norway")
                    }
                    TextButton(onClick = { linkError = runCatching { uriHandler.openUri("https://creativecommons.org/licenses/by/4.0/") }.isFailure },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v163-source-open-license")) {
                        Text("Лицензия CC BY 4.0")
                    }
                }
                if (linkError) Text("Не удалось открыть ссылку.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = { open = false; linkError = false },
                modifier = Modifier.heightIn(min = 48.dp).testTag("v163-source-dismiss")) { Text("Закрыть") }
        },
    )
}

/** Thin, shared decorative weather metric glyphs. Actual values and units are read from text. */
@Composable
internal fun ReferenceWeatherMetricIcon(kind: String, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.6.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round)
        when(kind) {
            "wind" -> {
                listOf(.28f,.50f,.72f).forEachIndexed { index, y ->
                    val p = Path().apply {
                        moveTo(w*.08f,h*y)
                        lineTo(w*(if(index==1) .8f else .59f),h*y)
                        quadraticBezierTo(w*(if(index==1) .98f else .77f),h*y,w*(if(index==1) .91f else .69f),h*(y-.13f))
                    }
                    drawPath(p,tint,style=stroke)
                }
            }
            "precip", "humidity" -> {
                val p = Path().apply {
                    moveTo(w*.5f,h*.08f)
                    cubicTo(w*.36f,h*.28f,w*.19f,h*.46f,w*.19f,h*.63f)
                    cubicTo(w*.19f,h*.85f,w*.37f,h*.94f,w*.5f,h*.94f)
                    cubicTo(w*.69f,h*.94f,w*.81f,h*.79f,w*.81f,h*.63f)
                    cubicTo(w*.81f,h*.46f,w*.64f,h*.28f,w*.5f,h*.08f);close()
                }
                drawPath(p,tint,style=stroke)
                if (kind == "humidity") {
                    drawLine(tint, Offset(w*.34f,h*.73f),Offset(w*.65f,h*.44f),strokeWidth=sw*.66f,cap=StrokeCap.Round)
                    drawCircle(tint,radius=w*.06f,center=Offset(w*.39f,h*.48f),style=Stroke(width=sw*.62f))
                    drawCircle(tint,radius=w*.06f,center=Offset(w*.61f,h*.7f),style=Stroke(width=sw*.62f))
                }
            }
            "pressure" -> {
                drawArc(tint,140f,260f,false,Offset(w*.1f,h*.12f),Size(w*.8f,h*.8f),style=stroke)
                drawLine(tint,Offset(w*.5f,h*.52f),Offset(w*.70f,h*.31f),strokeWidth=sw,cap=StrokeCap.Round)
                drawCircle(tint,1.3.dp.toPx(),Offset(w*.5f,h*.52f))
            }
        }
    }
}

/** Original frontal condition glyphs are pre-rendered lossless assets, only for confirmed metrics. */
@Composable
internal fun ReferenceWeatherConditionGlyph(point: WeatherForecastPoint, modifier: Modifier = Modifier) {
    val condition = WeatherConditionClassifier.classify(point)
    if (!condition.confirmedByMetrics) return
    val glyph = when (condition.icon) {
        WeatherConditionIcon.CLOUDY -> "cloudy"
        WeatherConditionIcon.CLEAR -> "clear"
        WeatherConditionIcon.PARTLY_CLOUDY -> "partly_cloudy"
        WeatherConditionIcon.PRECIPITATION, WeatherConditionIcon.RAIN, WeatherConditionIcon.SNOW -> "precipitation"
        WeatherConditionIcon.WINDY -> "windy"
        WeatherConditionIcon.UNKNOWN -> return
    }
    ru.dikora.app.ui.theme.DikoraAssetImage(
        assetPath = "images/dalveter/weather/v178/$glyph.webp",
        contentDescription = condition.label,
        modifier = modifier,
        shape = RoundedCornerShape(0.dp),
        maxEdge = 192,
    )
}
