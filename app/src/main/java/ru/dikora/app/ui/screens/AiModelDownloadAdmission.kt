package ru.dikora.app.ui.screens

internal const val AI_MODEL_WIFI_NOT_CONFIRMED =
    "Не удалось подтвердить Wi-Fi, загрузка не началась. Можно импортировать файл GGUF."

/** A click with Wi-Fi-only enabled must never dispatch on absent or unsuitable evidence. */
internal inline fun dispatchAiModelDownload(
    wifiOnly: Boolean,
    safeWifiConfirmed: Boolean?,
    onBlocked: (String) -> Unit,
    onAllowed: (isWifiConnected: Boolean, allowCellular: Boolean) -> Unit,
) {
    if (wifiOnly && safeWifiConfirmed != true) {
        onBlocked(AI_MODEL_WIFI_NOT_CONFIRMED)
        return
    }
    onAllowed(safeWifiConfirmed == true, !wifiOnly)
}


internal fun isValidatedModelWifi(wifi: Boolean, internet: Boolean, validated: Boolean, vpn: Boolean): Boolean =
    wifi && internet && validated && !vpn
