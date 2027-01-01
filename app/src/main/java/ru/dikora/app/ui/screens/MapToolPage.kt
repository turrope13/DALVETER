package ru.dikora.app.ui.screens

internal enum class MapToolPage(val title: String) {
    MENU("Полевые инструменты"),
    COMPASS("Компас"),
    PRESSURE("Барометр"),
    COORDINATES("Форматы координат"),
    PLACES("Места и карты"),
    TRACK("Трек GPS"),
    GPX("Просмотр GPX");

    fun parent(): MapToolPage? = if (this == MENU) null else MENU
}
