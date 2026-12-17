package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

/** Notification settings can change outside our launcher while this composition remains alive. */
@Composable
internal fun SafetyReminderForegroundRefresh(refreshKey: Any, refresh: suspend () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latestRefresh by rememberUpdatedState(refresh)
    LaunchedEffect(lifecycle, refreshKey) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { latestRefresh() }
    }
}
