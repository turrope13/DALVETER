package ru.dikora.app.ui

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import ru.dikora.app.BuildConfig
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult

// Expected UX by installed variant, independent of the screen's implementation.
internal fun isRegionalWeatherTestApp() = BuildConfig.DEBUG && BuildConfig.APPLICATION_ID in
    setOf("ru.dikora.app.weatherpilot", "ru.dikora.app.acceptancepilot")

internal fun unconfiguredNowHint() = if (isRegionalWeatherTestApp()) {
    "Выбери регион в настройках."
} else {
    "Онлайн-прогноз не подключён."
}

internal fun clearWeatherRegionFixture(context: Context) {
    val store = LocalStore(context)
    assertEquals(PreferenceWriteResult.CONFIRMED, store.saveHomeRegion(null))
    assertNull(store.homeRegionId)
}
