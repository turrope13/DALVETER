package ru.dikora.app.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import ru.dikora.app.data.armory.ArmoryCredentialSession

/** UI gate only: the existing at-rest Keystore key is not authentication-bound. */
internal class ArmoryAccessHandle(private val privacy: ArmoryPrivacyHandle) {
    val policy = ArmoryCredentialSession()
    var open by mutableStateOf(false)
        private set
    var pending by mutableStateOf(false)
        private set
    fun authorized(): Boolean = open && privacy.foreground && policy.remaining(SystemClock.elapsedRealtime()) > 0L
    fun sync(onLock: () -> Unit) {
        val next = policy.remaining(SystemClock.elapsedRealtime()) > 0L
        if (open && !next) {
            privacy.invalidate()
            onLock()
        }
        open = next
        pending = policy.pending
    }
}

/** Separate credential grant per tool. No grant in Bundle or persistent storage. */
@Suppress("DEPRECATION")
@Composable
internal fun rememberArmoryAccess(privacy: ArmoryPrivacyHandle, onLock: () -> Unit = {}): ArmoryAccessHandle {
    val context = LocalContext.current
    val activity = remember(context) { context.armoryActivity() }
    val manager = remember(context) { context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager }
    val access = remember(activity, privacy) { ArmoryAccessHandle(privacy) }
    val lockAction by rememberUpdatedState(onLock)
    var error by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (access.policy.pending) {
            val ok = result.resultCode == Activity.RESULT_OK
            access.policy.complete(ok, SystemClock.elapsedRealtime())
            access.sync(lockAction)
            error = if (ok) null else "Проверка отменена. Раздел закрыт."
        }
    }
    DisposableEffect(activity, access) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> access.policy.resume()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> access.policy.pause()
                Lifecycle.Event.ON_DESTROY -> { access.policy.pause(); access.policy.lock() }
                else -> Unit
            }
            access.sync(lockAction)
        }
        activity?.lifecycle?.addObserver(observer)
        if (activity?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true) {
            access.policy.resume()
            access.sync(lockAction)
        }
        onDispose {
            activity?.lifecycle?.removeObserver(observer)
            access.policy.pause()
            access.policy.lock()
            access.sync(lockAction)
        }
    }
    LaunchedEffect(access, access.open) {
        while (access.open) {
            delay(1000)
            access.sync(lockAction)
        }
    }
    if (!access.authorized()) {
        Text("Для доступа подтвердите системный PIN, пароль или графический ключ. DALVETER не получает этот секрет.")
        OutlinedButton(onClick = {
            error = null
            try {
                val intent = if (manager?.isDeviceSecure == true)
                    manager.createConfirmDeviceCredentialIntent("DALVETER ARMORY", "Подтвердите доступ к личным документам")
                    else null
                if (intent == null) {
                    error = "Системная проверка недоступна. Требуется защищённый экран блокировки Android."
                } else if (access.policy.begin(SystemClock.elapsedRealtime())) {
                    access.sync(lockAction)
                    launcher.launch(intent)
                }
            } catch (_: Exception) {
                access.policy.lock(); access.sync(lockAction)
                error = "Не удалось запустить системную проверку. Раздел закрыт."
            }
        }, enabled = activity != null && privacy.foreground && !access.pending,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(if (access.pending) "Ожидание результата проверки…" else "Подтвердить личность")
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("Раздел закрывается при паузе приложения и через 5 минут после проверки. Незавершённую проверку можно отменить, выйдя из раздела.", style = MaterialTheme.typography.bodySmall)
    } else {
        OutlinedButton(onClick = {
            access.policy.lock(); access.sync(lockAction)
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Заблокировать ARMORY") }
    }
    return access
}
