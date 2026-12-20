package ru.dikora.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.profile.HomeRegionCatalog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeRegionSettingTest {
    @Test fun regionIsExplicitAndCanBeChangedOrCleared() {
        val prefs = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("home-region-setting-test", Context.MODE_PRIVATE)
        check(prefs.edit().clear().commit())
        val store = LocalStore(prefs)
        val all = HomeRegionCatalog.search("")
        assertEquals(89, all.size)
        assertEquals(89, all.map { it.id }.toSet().size)
        assertEquals(setOf("RU-MOW", "RU-MOS"), HomeRegionCatalog.search("МосК").map { it.id }.toSet())
        assertNull(store.homeRegionId)
        assertFalse(store.hasCompletedWelcome)
        assertEquals(PreferenceWriteResult.CONFIRMED, store.saveHomeRegion("RU-CHU"))
        assertEquals("RU-CHU", LocalStore(prefs).homeRegionId)
        assertFalse(store.hasCompletedWelcome)
        assertEquals(PreferenceWriteResult.UNCERTAIN, store.saveHomeRegion("невалидный-id"))
        assertEquals("RU-CHU", LocalStore(prefs).homeRegionId)
        assertEquals(PreferenceWriteResult.CONFIRMED, store.saveHomeRegion("RU-KAM"))
        assertEquals("RU-KAM", LocalStore(prefs).homeRegionId)
        assertEquals(PreferenceWriteResult.CONFIRMED, store.saveHomeRegion(null))
        assertNull(LocalStore(prefs).homeRegionId)
    }
}
