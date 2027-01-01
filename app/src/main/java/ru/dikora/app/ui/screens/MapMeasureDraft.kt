package ru.dikora.app.ui.screens

import ru.dikora.app.data.PlaceCoordinates

/** Transient map measurement only: leaving the tool discards points and closure together. */
internal data class MapMeasureDraft(
    val active: Boolean = false,
    val points: List<PlaceCoordinates> = emptyList(),
    val closed: Boolean = false,
) {
    val canCopy: Boolean get() = active && points.size >= 2
    val canClose: Boolean get() = active && points.size >= 3

    fun toggle() = MapMeasureDraft(active = !active)
    fun clear() = MapMeasureDraft(active = active)
    fun add(point: PlaceCoordinates) = if (active) copy(points = points + point, closed = false) else this
    fun pin(point: PlaceCoordinates) = if (active && !closed) copy(points = listOf(point)) else this
    fun close() = if (canClose) copy(closed = true) else this
    fun undo() = copy(points = points.dropLast(1), closed = closed && points.size > 3)
}

internal fun MapMeasureDraft.area(checkCancellation: () -> Unit = {}): ru.dikora.app.data.map.RouteAreaResult =
    ru.dikora.app.data.map.measureRouteArea(
        points.mapIndexed { i, point -> ru.dikora.app.data.map.RouteStop(i.toString(), "", point) },
        closed, checkCancellation,
    )
