package ru.dikora.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LegacyTripDurabilityTest {
    private fun prefs(): SharedPreferences =
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("legacy-trip-test", Context.MODE_PRIVATE).also {
            check(it.edit().clear().commit())
        }
    @Test fun unsupportedRowsAndFieldsAreNotRewritten() {
        val preferences=prefs()
        val old="""[{"id":"known","title":"old","kind":"HUNTING","createdAt":1,"future":1.200},null,{"id":"future","kind":"NEW"}]"""
        check(preferences.edit().putString("journal_entries",old).commit())
        val result=LocalStore(preferences).addTrip("new",TripKind.FISHING)
        assertEquals(2,result.size)
        assertTrue(preferences.getString("journal_entries",null)!!.endsWith(","+old.substring(1)))
    }
    @Test fun malformedHistoryRetainedAndExclusiveDenied() {
        val preferences=prefs()
        val store=LocalStore(preferences)
        val old="[1,]"
        check(preferences.edit().putString("journal_entries",old).commit())
        assertTrue(runCatching {store.addTrip("new",TripKind.FISHING)}.isFailure)
        assertEquals(old,preferences.getString("journal_entries",null))
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(runCatching {store.addTrip("new",TripKind.FISHING)}.isFailure)
        }
        assertEquals(old,preferences.getString("journal_entries",null))
    }
    @Test fun commitReturningFalseDoesNotConfirmMemoryChange() {
        val actual=prefs()
        val failing=object: SharedPreferences by actual {
            override fun edit(): SharedPreferences.Editor {
                val delegate=actual.edit()
                return object: SharedPreferences.Editor by delegate {
                    override fun putString(key:String?,value:String?): SharedPreferences.Editor {
                        delegate.putString(key,value);return this
                    }
                    override fun commit():Boolean {delegate.apply();return false}
                }
            }
        }
        assertTrue(runCatching {LocalStore(failing).addTrip("new",TripKind.FISHING)}.isFailure)
        assertEquals(1,LocalStore(actual).trips().size)
    }
}
