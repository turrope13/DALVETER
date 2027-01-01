package ru.dikora.app.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DikoraTokens

/** Static regional orientation only. Deliberately independent of camera, tiles, and location. */
@Composable
internal fun StarterBasemapOverview(
    gpsBusy: Boolean,
    onRequestCoordinates: () -> Unit,
    onEnableOnline: (() -> Unit)?,
    onOpenOfflineMaps: () -> Unit,
    foundPlace: BundledPlace? = null,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(2f).clip(RoundedCornerShape(8.dp))) {
                Image(
                    painter = painterResource(R.drawable.dv_starter_basemap),
                    contentDescription = "Береговая линия и крупные озёра Северной Евразии",
                    modifier = Modifier.matchParentSize(),
                )
                if (foundPlace != null) {
                    val point = foundPlace.coordinates
                    val longitude = if (point.longitude < 15) point.longitude + 360 else point.longitude
                    val x = ((longitude - 15) / 186).toFloat()
                    val y = ((86 - point.latitude) / 47).toFloat()
                    val halo = MaterialTheme.colorScheme.onPrimary
                    val dot = MaterialTheme.colorScheme.primary
                    if (x in 0f..1f && y in 0f..1f) Canvas(Modifier.matchParentSize()) {
                        val center = Offset(size.width * x, size.height * y)
                        drawCircle(halo, 7.dp.toPx(), center)
                        drawCircle(dot, 5.dp.toPx(), center)
                    }
                }
            }
            if (foundPlace != null) Text("Найдено: ${foundPlace.name}", style = MaterialTheme.typography.bodySmall)
            Text("Обзор · не для навигации · Natural Earth", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(
                onClick = onOpenOfflineMaps,
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget),
            ) { Text("Открыть локальные карты") }
            if (onEnableOnline != null) MapOnlinePrivacyNotice()
            if (onEnableOnline != null) Button(onClick = onEnableOnline, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) {
                Text("Включить подробную онлайн-карту")
            }
            TextButton(
                onClick = onRequestCoordinates,
                enabled = !gpsBusy,
                modifier = Modifier.heightIn(min = DikoraTokens.touchTarget),
            ) { Text(if (gpsBusy) "Получаем GPS…" else "GPS-координаты") }
        }
    }
}

@Composable
internal fun MapOnlinePrivacyNotice() {
    Text("Онлайн-карта передаёт серверу IP-адрес и область просмотра.", style = MaterialTheme.typography.bodySmall)
}
