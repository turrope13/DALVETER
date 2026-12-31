package ru.dikora.app.ui.screens

import ru.dikora.app.data.appearance.AppearanceBasePalette

/** Optional art is restricted to the two decorative Taiga V2 cards. */
internal fun v144OutdoorIconPath(name: String, palette: AppearanceBasePalette): String =
    if (palette == AppearanceBasePalette.TAIGA_V2 && name in setOf("animals", "preparation"))
        "images/dalveter/gds001/$name.webp"
    else
        "images/dalveter/v106/$name.webp"
