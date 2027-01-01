package ru.dikora.app.ui.map

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import ru.dikora.app.data.GpsFixPolicy
import ru.dikora.app.data.GpsLocationProvider
import ru.dikora.app.data.PlaceCoordinates

/** Foreground one-shot fix. Nothing is written to a layer, a preference or an online camera. */
@Composable
internal fun OverviewLocation(onPoint: (Pair<Float, Float>?) -> Unit) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val update by rememberUpdatedState(onPoint)
    var requesting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var observed by remember { mutableStateOf<Long?>(null) }
    fun allowed() = ContextCompat.checkSelfPermission(context, ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        status = if (allowed()) "Доступ получен. Нажмите ещё раз для разового запроса."
            else "Точное положение недоступно. Обзор работает без GPS."
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                requesting = false
                observed = null
                status = ""
                update(null)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(requesting) {
        if (!requesting) return@LaunchedEffect
        try {
            val fix = GpsLocationProvider(context).requestSingleFix()
            if (!requesting || lifecycle.currentState != Lifecycle.State.RESUMED || !allowed()) return@LaunchedEffect
            val point = v1OverviewFraction(PlaceCoordinates(fix.latitude, fix.longitude))
            observed = fix.elapsedRealtimeNanos
            update(point)
            val label = if (point == null) "Вне обзора" else "Разовый GPS"
            status = "$label · ${"%.5f, %.5f".format(java.util.Locale.ROOT, fix.latitude, fix.longitude)} · ±${kotlin.math.ceil(fix.accuracy).toInt()} м"
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            status = "Нет доступа к точному положению."
        } catch (_: Exception) {
            status = "Нет свежего сигнала. Проверьте GPS и повторите на открытом месте."
        } finally {
            requesting = false
        }
    }
    LaunchedEffect(observed) {
        val time = observed ?: return@LaunchedEffect
        while (allowed() && GpsFixPolicy.isFreshRouteFix(time, SystemClock.elapsedRealtimeNanos())) delay(1000)
        if (time == observed) {
            update(null)
            observed = null
            status = "Позиция устарела или доступ отозван."
        }
    }
    OutlinedButton(onClick = {
        observed = null
        update(null)
        status = ""
        when {
            requesting -> requesting = false
            !allowed() -> permission.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
            lifecycle.currentState == Lifecycle.State.RESUMED -> requesting = true
        }
    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("m001-locate").semantics {
        if (!requesting) contentDescription = "Моё местоположение"
    }) {
        Text(if (requesting) "Отменить запрос GPS" else "Моё положение")
    }
    if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodyMedium)
}
