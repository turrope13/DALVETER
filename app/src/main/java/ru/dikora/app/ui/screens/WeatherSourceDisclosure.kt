package ru.dikora.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

/** Original frontal condition glyph; it is displayed only for provider-confirmed metrics. */
@Composable
internal fun ReferenceWeatherConditionGlyph(point: WeatherForecastPoint, modifier: Modifier = Modifier) {
    val condition = WeatherConditionClassifier.classify(point)
    if (!condition.confirmedByMetrics) return
    val semantic = modifier.semantics { contentDescription = condition.label }
    if (condition.icon == WeatherConditionIcon.WINDY) {
        ReferenceWeatherMetricIcon("wind", Color(0xFFF9F7F1), semantic)
        return
    }
    Canvas(semantic) {
        val w = size.width
        val h = size.height
        val showSun = condition.icon == WeatherConditionIcon.CLEAR || condition.icon == WeatherConditionIcon.PARTLY_CLOUDY
        if (showSun) {
            val center = if (condition.icon == WeatherConditionIcon.CLEAR) Offset(w*.5f,h*.5f) else Offset(w*.70f,h*.28f)
            val radius = minOf(w,h) * if (condition.icon == WeatherConditionIcon.CLEAR) .24f else .17f
            drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFFF3C7),Color(0xFFFFC45C)), center=center, radius=radius), radius=radius, center=center)
            if (condition.icon == WeatherConditionIcon.CLEAR) {
                repeat(8) { i ->
                    val angle = i * kotlin.math.PI / 4
                    val dx = kotlin.math.cos(angle).toFloat()
                    val dy = kotlin.math.sin(angle).toFloat()
                    drawLine(Color(0xFFFFDB7A), Offset(center.x+dx*radius*1.35f,center.y+dy*radius*1.35f),
                        Offset(center.x+dx*radius*1.72f,center.y+dy*radius*1.72f),
                        strokeWidth=minOf(w,h)*.035f,cap=StrokeCap.Round)
                }
            }
        }
        if (condition.icon != WeatherConditionIcon.CLEAR) {
            val precip = condition.icon == WeatherConditionIcon.PRECIPITATION
            val offsetY = if (precip) -.12f else 0f
            val y: (Float) -> Float = { (it+offsetY)*h }
            val rear = Path().apply {
                moveTo(w*.37f,y(.64f))
                cubicTo(w*.32f,y(.53f),w*.39f,y(.36f),w*.50f,y(.35f))
                cubicTo(w*.51f,y(.10f),w*.82f,y(.08f),w*.86f,y(.39f))
                cubicTo(w*.98f,y(.40f),w*.99f,y(.67f),w*.84f,y(.71f))
                lineTo(w*.45f,y(.71f))
                cubicTo(w*.40f,y(.71f),w*.37f,y(.69f),w*.37f,y(.64f)); close()
            }
            drawPath(rear, brush=Brush.verticalGradient(listOf(Color(0xFFF9FAFA),Color(0xFFBBC2C7)),startY=y(.12f).coerceAtLeast(0f),endY=y(.74f)))
            val front=Path().apply {
                moveTo(w*.15f,y(.84f))
                cubicTo(w*.01f,y(.82f),w*.02f,y(.58f),w*.18f,y(.55f))
                cubicTo(w*.18f,y(.38f),w*.37f,y(.25f),w*.46f,y(.42f))
                cubicTo(w*.58f,y(.25f),w*.73f,y(.39f),w*.74f,y(.55f))
                cubicTo(w*.90f,y(.59f),w*.87f,y(.84f),w*.70f,y(.84f))
                close()
            }
            drawPath(front, brush=Brush.verticalGradient(listOf(Color.White,Color(0xFFCDD4D9)),startY=y(.32f).coerceAtLeast(0f),endY=y(.84f)))
            if (precip) {
                // A simple amount glyph, not a rain/snow type classification.
                listOf(.34f,.52f,.70f).forEach { x ->
                    drawLine(Color(0xFF9DD5ED),Offset(w*x,h*.78f),Offset(w*x,h*.92f),
                        strokeWidth=minOf(w,h)*.04f,cap=StrokeCap.Round)
                }
            }
        }
    }
}
