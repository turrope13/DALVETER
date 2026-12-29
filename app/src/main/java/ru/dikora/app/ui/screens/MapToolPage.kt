package ru.dikora.app.ui.screens

internal enum class MapToolPage(val title: String) {
    MENU("Полевые инструменты"),
    COMPASS("Компас"),
    PRESSURE("Барометр"),
    COORDINATES("Форматы координат");

    fun parent(): MapToolPage? = if (this == MENU) null else MENU
}
