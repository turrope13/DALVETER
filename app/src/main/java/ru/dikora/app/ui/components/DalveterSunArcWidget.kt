package ru.dikora.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import ru.dikora.app.ui.theme.DalveterForestGlassTokens

/**
 * Lightweight, zero-dependency Compose Canvas solar arc showing daylight progress
 * from sunrise to sunset using the DALVETER Forest Glass mint-to-gold gradient.
 */
@Composable
fun DalveterSunArcWidget(
    daylightProgress: Float,
    sunriseLabel: String,
    sunsetLabel: String,
    modifier: Modifier = Modifier,
) {
    val clamped = daylightProgress.coerceIn(0f, 1f)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            val strokePx = 6.dp.toPx()
            val pad = strokePx * 2f
            val arcDiameter = minOf(size.width - pad * 2f, (size.height - pad) * 2f)
            val left = (size.width - arcDiameter) / 2f
            val top = size.height - arcDiameter / 2f - strokePx
            val arcSize = Size(arcDiameter, arcDiameter)

            // Subtle track arc
            drawArc(
                color = DalveterForestGlassTokens.GlassBorderStroke,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(left, top),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Active glowing mint-to-gold progress arc
            drawArc(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        DalveterForestGlassTokens.AuroraMintAccent,
                        DalveterForestGlassTokens.SolarHorizonGold,
                    )
                ),
                startAngle = 180f,
                sweepAngle = 180f * clamped,
                useCenter = false,
                topLeft = Offset(left, top),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Sun position marker on the arc
            val angleRad = PI + PI * clamped.toDouble()
            val radius = arcDiameter / 2f
            val cx = left + radius + (radius * cos(angleRad)).toFloat()
            val cy = top + radius + (radius * sin(angleRad)).toFloat()
            drawCircle(
                color = DalveterForestGlassTokens.SolarHorizonGold.copy(alpha = 0.28f),
                radius = 12.dp.toPx(),
                center = Offset(cx, cy),
            )
            drawCircle(
                color = DalveterForestGlassTokens.SolarHorizonGold,
                radius = 6.dp.toPx(),
                center = Offset(cx, cy),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = sunriseLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = sunsetLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
