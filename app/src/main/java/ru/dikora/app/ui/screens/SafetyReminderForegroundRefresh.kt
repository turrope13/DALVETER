package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/** Isolated seam retains the existing single refresh on entering the Safety screen. */
@Composable
internal fun SafetyReminderForegroundRefresh(refreshKey: Any, refresh: suspend () -> Unit) {
    LaunchedEffect(refreshKey) { refresh() }
}
