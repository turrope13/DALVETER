package ru.dikora.app.ui.screens

import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ru.dikora.app.data.armory.ArmoryVisibility
import java.util.WeakHashMap

internal fun Context.armoryActivity(): ComponentActivity? {
    var current: Context = this
    repeat(16) {
        if (current is ComponentActivity) return current as ComponentActivity
        val next = (current as? ContextWrapper)?.baseContext ?: return null
        if (next === current) return null
        current = next
    }
    return null
}

/** Main-thread leases. Restore only a flag this feature added, and only after its last lease. */
private object ArmorySecureWindow {
    private data class Lease(var count: Int, val previouslySecure: Boolean)
    private val leases = WeakHashMap<Window, Lease>()
    fun acquire(window: Window) {
        val existing = leases[window]
        if (existing != null) { existing.count++; return }
        val secure = window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        leases[window] = Lease(1, secure)
    }
    fun release(window: Window) {
        val lease = leases[window] ?: return
        if (--lease.count != 0) return
        leases.remove(window)
        if (!lease.previouslySecure) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

internal class ArmoryPrivacyHandle {
    private val visibility = ArmoryVisibility()
    var foreground by mutableStateOf(false)
        private set
    var session by mutableLongStateOf(0L)
        private set
    fun start() { visibility.start(); foreground = true }
    fun stop() {
        if (foreground) session++
        visibility.stop(); foreground = false
    }
    fun invalidate() {
        if (foreground) { visibility.stop(); visibility.start(); session++ }
    }
    fun ticket(): Long? = visibility.ticket()
    fun accepts(ticket: Long?): Boolean = visibility.accepts(ticket)
}

/** The window stays secure while either ARMORY tool is composed, even during system file selection. */
@Composable
internal fun rememberArmoryPrivacy(onStop: () -> Unit = {}): ArmoryPrivacyHandle {
    val context = LocalContext.current
    val activity = remember(context) { context.armoryActivity() }
    val handle = remember(activity) { ArmoryPrivacyHandle() }
    val stopAction by rememberUpdatedState(onStop)
    DisposableEffect(activity, handle) {
        if (activity == null) {
            handle.stop()
            onDispose { handle.stop() }
        } else {
            val window = activity.window
            val acquired = runCatching { ArmorySecureWindow.acquire(window) }.isSuccess
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> if (acquired) handle.start()
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> { handle.stop(); stopAction() }
                    else -> Unit
                }
            }
            if (acquired) {
                activity.lifecycle.addObserver(observer)
                if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) handle.start()
            }
            onDispose {
                activity.lifecycle.removeObserver(observer)
                handle.stop()
                if (acquired) ArmorySecureWindow.release(window)
            }
        }
    }
    return handle
}

@Composable
internal fun ArmoryPrivateDocuments() {
    val privacy = rememberArmoryPrivacy()
    val access = rememberArmoryAccess(privacy)
    if (access.authorized()) key(privacy.session) { ArmoryDocumentsPanel(access::authorized) }
    else Text("Личные записи закрыты.")
}
