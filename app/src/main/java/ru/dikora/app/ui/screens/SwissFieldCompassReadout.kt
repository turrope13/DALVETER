package ru.dikora.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import kotlin.math.cos
import kotlin.math.sin

/** Native compass screen grammar only. The existing field sensor listener owns
 * lifetime, actual heading and smoothing. No sample angle or location is inferred. */
@Composable
internal fun SwissFieldCompassReadout(hasSensor:Boolean?, azimuth:Float, showHeading:Boolean = true) {
    val tokens=resolveDalveterSwissPresentation(MaterialTheme.colorScheme,LocalDalveterAppearanceSettings.current)
    Column(Modifier.fillMaxWidth().background(tokens.panel).testTag("field-swiss-compass")
        .padding(horizontal=12.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        // A direct Tools screen already owns its canonical header and contextual photograph.
        // Its real readout still owns the unique field-swiss-compass tag and actual dial.
        if (showHeading) {
            Text("Компас", style=MaterialTheme.typography.headlineMedium.copy(fontSize=30.sp,lineHeight=36.sp,
                fontWeight=FontWeight.Black),color=tokens.ink,modifier=Modifier.semantics { heading() })
            Text("Навигация / показания датчика",style=MaterialTheme.typography.bodyMedium,color=tokens.mutedInk)
            Box(Modifier.fillMaxWidth().height(1.dp).background(tokens.hairline))
        }
        Text("НАПРАВЛЕНИЕ",style=MaterialTheme.typography.titleMedium.copy(fontSize=16.sp,lineHeight=22.sp,
            fontWeight=FontWeight.Bold,letterSpacing=.7.sp),color=tokens.accentText)
        val message=when {
            hasSensor==null -> "Проверяем датчик ориентации…"
            hasSensor==false -> "Датчик ориентации недоступен на этом устройстве — компас не показывается."
            !azimuth.isFinite() -> "Держите устройство горизонтально — ждём первых показаний."
            else -> null
        }
        if(message!=null) {
            // No fake number, needle, cardinal direction or zero substitute.
            Text(message,style=MaterialTheme.typography.bodyMedium,color=tokens.mutedInk)
        } else {
            // Retain original integer degree truncation and the exact sector helper.
            val degrees=((azimuth.toInt()%360)+360)%360
            val direction=when(compassLabel(degrees)) {
                "С" -> "СЕВЕР"
                "СВ" -> "СЕВЕРО-ВОСТОК"
                "В" -> "ВОСТОК"
                "ЮВ" -> "ЮГО-ВОСТОК"
                "Ю" -> "ЮГ"
                "ЮЗ" -> "ЮГО-ЗАПАД"
                "З" -> "ЗАПАД"
                else -> "СЕВЕРО-ЗАПАД"
            }
            Text("$degrees°",modifier=Modifier.fillMaxWidth(),textAlign=TextAlign.Center,
                style=MaterialTheme.typography.displayLarge.copy(fontSize=60.sp,lineHeight=66.sp,
                    fontWeight=FontWeight.Black,letterSpacing=(-2).sp),color=tokens.ink)
            Text(direction,modifier=Modifier.fillMaxWidth(),textAlign=TextAlign.Center,
                style=MaterialTheme.typography.titleMedium.copy(fontSize=16.sp,lineHeight=22.sp,
                    fontWeight=FontWeight.Bold,letterSpacing=.8.sp),color=tokens.accentText)
            BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                val diameter=maxWidth.coerceAtMost(250.dp)
                Box(Modifier.size(diameter).testTag("field-swiss-compass-dial"),contentAlignment=Alignment.Center) {
                    Canvas(Modifier.matchParentSize()) {
                        val radius=size.minDimension*.49f
                        drawCircle(tokens.ink,radius,center,style=Stroke(width=1.5.dp.toPx()))
                        for(i in 0 until 72) {
                            val angle=Math.toRadians(i*5.0)
                            val sx=sin(angle).toFloat();val cy=cos(angle).toFloat()
                            val inside=radius-(if(i%6==0)12.dp else 5.dp).toPx()
                            drawLine(tokens.ink,Offset(center.x+sx*inside,center.y-cy*inside),
                                Offset(center.x+sx*radius,center.y-cy*radius),
                                strokeWidth=(if(i%6==0)1.4.dp else .7.dp).toPx())
                        }
                        val angle=Math.toRadians(azimuth.toDouble())
                        val vx=sin(angle).toFloat();val vy=-cos(angle).toFloat()
                        val px=-vy;val py=vx
                        fun needle(sign:Float):Path {
                            val tip=radius*.69f
                            val half=radius*.10f
                            return Path().apply {
                                moveTo(center.x+vx*tip*sign,center.y+vy*tip*sign)
                                lineTo(center.x+px*half,center.y+py*half)
                                lineTo(center.x-px*half,center.y-py*half)
                                close()
                            }
                        }
                        drawPath(needle(-1f),tokens.ink)
                        drawPath(needle(1f),tokens.accent)
                        drawCircle(tokens.ink,8.dp.toPx())
                        drawCircle(tokens.panel,5.5.dp.toPx())
                    }
                    val label=MaterialTheme.typography.titleMedium.copy(fontSize=16.sp,lineHeight=20.sp,fontWeight=FontWeight.Bold)
                    Text("С",Modifier.align(Alignment.TopCenter).padding(top=8.dp),style=label,color=tokens.ink)
                    Text("В",Modifier.align(Alignment.CenterEnd).padding(end=8.dp),style=label,color=tokens.ink)
                    Text("Ю",Modifier.align(Alignment.BottomCenter).padding(bottom=8.dp),style=label,color=tokens.ink)
                    Text("З",Modifier.align(Alignment.CenterStart).padding(start=8.dp),style=label,color=tokens.ink)
                }
            }
            Text("Азимут по данным датчика, без магнитного склонения.",style=MaterialTheme.typography.bodySmall,
                color=tokens.mutedInk)
        }
    }
}
