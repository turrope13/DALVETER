package ru.dikora.app.ui.screens
import android.Manifest
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DalveterAssetIcon
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ru.dikora.app.data.core.*
private fun Context.permission(name: String): Boolean? = try { checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED } catch (_: Exception) { null }
private fun permissionLabel(access: PermissionAccess) = when (access) {
    PermissionAccess.GRANTED -> "Разрешено"
    PermissionAccess.APPROXIMATE -> "Приблизительное местоположение"
    PermissionAccess.DENIED -> "Не разрешено"
    PermissionAccess.UNKNOWN -> "Не определено"
}
@Composable
internal fun SystemPermissionsPanel() {
    val context = LocalContext.current
    var revision by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val owner = remember(context) { context.connectLifecycleOwner() }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) revision++
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    val location = remember(context, revision) { locationPermissionAccess(context.permission(Manifest.permission.ACCESS_FINE_LOCATION), context.permission(Manifest.permission.ACCESS_COARSE_LOCATION)) }
    val notifications = remember(context, revision) {
        val required = Build.VERSION.SDK_INT >= 33
        val enabled = try { (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.areNotificationsEnabled() } catch (_: Exception) { null }
        notificationPermissionAccess(required, if (required) context.permission(Manifest.permission.POST_NOTIFICATIONS) else null, enabled)
    }
    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Разрешения Android", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Местоположение: ${permissionLabel(location)}")
            Text("Уведомления: ${permissionLabel(notifications)}")
        }
        Text("Снимок разрешений, не проверка GPS, каналов или доставки уведомлений.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { failed = try { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); false } catch (_: Exception) { true } }, modifier = Modifier.fillMaxWidth()) { DalveterAssetIcon(R.drawable.dv_action_lock); Spacer(Modifier.width(6.dp)); Text("Открыть настройки Android") }
        TextButton(onClick = { revision++ }) { DalveterAssetIcon(R.drawable.dv_action_refresh); Spacer(Modifier.width(6.dp)); Text("Обновить разрешения") }
        if (failed) Text("Не удалось открыть системные настройки", color = MaterialTheme.colorScheme.error)
    }
}
