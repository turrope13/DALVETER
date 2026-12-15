package ru.dikora.app.ui.map

sealed interface MapBasemapAvailability {
    data class Available(val attribution: String, val offlineCapable: Boolean) : MapBasemapAvailability
    data class Unavailable(val explanation: String) : MapBasemapAvailability
}

internal enum class MapSourceReadState { LOADING, READY, FAILED }
internal enum class MapSourceSlot { OFFLINE, ONLINE, UNAVAILABLE }

/** No implicit online fallback while restoring the catalog or its selected local file. */
internal fun mapSourceBlockReason(
    catalog: MapSourceReadState,
    hasSelectedOffline: Boolean,
    file: MapSourceReadState
): String? = when {
    catalog == MapSourceReadState.LOADING -> "Восстанавливаем каталог локальных карт…"
    catalog == MapSourceReadState.FAILED -> "Не удалось прочитать каталог карт. Онлайн-подложка не запущена."
    hasSelectedOffline && file == MapSourceReadState.LOADING -> "Открываем выбранную офлайн-карту…"
    hasSelectedOffline && file == MapSourceReadState.FAILED -> "Выбранная офлайн-карта недоступна. Проверьте файл или снимите выбор карты."
    else -> null
}

internal fun selectMapSource(
    offline: MapBasemapAvailability,
    online: MapBasemapAvailability?,
    networkEnabled: Boolean,
    blockedReason: String? = null,
    hasSelectedOffline: Boolean = false
): MapSourceSlot = when {
    blockedReason != null -> MapSourceSlot.UNAVAILABLE
    offline is MapBasemapAvailability.Available && offline.offlineCapable -> MapSourceSlot.OFFLINE
    !hasSelectedOffline && networkEnabled && online is MapBasemapAvailability.Available && !online.offlineCapable -> MapSourceSlot.ONLINE
    else -> MapSourceSlot.UNAVAILABLE
}

internal fun mapSourceSummary(availability: MapBasemapAvailability): String = when (availability) {
    is MapBasemapAvailability.Available ->
        "${if (availability.offlineCapable) "Офлайн" else "Онлайн"} · ${availability.attribution.ifBlank { "Источник не указан" }}"
    is MapBasemapAvailability.Unavailable -> availability.explanation
}
