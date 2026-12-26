package ru.dikora.app.data.appearance

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.PreferenceWriteResult

/** Store-only cases: no root, no real account preferences, no implicit migration or writes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class SwissFreshAppearanceStoreTest {
    private val key=AppearancePreferences.DOCUMENT_KEY
    private val neutral=AppearanceSettings()
    private val swiss=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,density=AppearanceDensity.COMPACT)
    private fun prefs():SharedPreferences = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("swiss-fresh-appearance-store-synthetic",Context.MODE_PRIVATE)
        .also { check(it.edit().clear().putString("appearance_v1","1|#ABCDEF|rounded").putString("unrelated","keep").commit()) }

    private fun readOnly(p:SharedPreferences):SharedPreferences=object:SharedPreferences by p {
        override fun edit():SharedPreferences.Editor=throw AssertionError("Unexpected preference write during read")
    }

    @Test fun positivelyAbsentDocumentAloneSelectsSwissAndNeverWrites() {
        val p=prefs();val snapshot=p.all.toMap()
        val watched=object:SharedPreferences by readOnly(p) {
            override fun getString(k:String?,d:String?):String?=throw AssertionError("Absent root need not read document")
        }
        assertFalse(p.contains(key))
        assertEquals(swiss,AppearancePreferenceStore(watched).readForRoot())
        assertEquals(swiss,AppearancePreferenceStore(readOnly(p)).readForRoot())
        assertEquals(neutral,AppearancePreferenceStore(readOnly(p)).read())
        assertEquals(snapshot,p.all)
        assertFalse(p.contains(key))
    }

    @Test fun everyPresentSupportedVersionRetainsExactOriginalRawAndCustomFields() {
        val p=prefs()
        val rows=listOf(
            "2|violet|#A1B2C3|rounded" to AppearanceSettings("#A1B2C3",AppearanceIconStyle.ROUNDED,AppearanceBasePalette.VIOLET),
            "3|violet|#A1B2C3|rounded|clear|80|rounded|compact|#246BD6|reduced" to AppearanceSettings("#A1B2C3",AppearanceIconStyle.ROUNDED,
                AppearanceBasePalette.VIOLET,AppearanceGlassMode.CLEAR,80,AppearanceCardShape.ROUNDED,AppearanceDensity.COMPACT,"#246BD6",AppearanceMotion.REDUCED),
            "4|taiga|#A1B2C3|rounded|clear|80|rounded|compact|#246BD6|reduced|relief" to AppearanceSettings("#A1B2C3",AppearanceIconStyle.ROUNDED,
                AppearanceBasePalette.TAIGA,AppearanceGlassMode.CLEAR,80,AppearanceCardShape.ROUNDED,AppearanceDensity.COMPACT,"#246BD6",AppearanceMotion.REDUCED,AppearanceBadgeStyle.RELIEF),
            "5|stone-v2|#A1B2C3|rounded|clear|80|rounded|compact|#246BD6|reduced|relief" to AppearanceSettings("#A1B2C3",AppearanceIconStyle.ROUNDED,
                AppearanceBasePalette.STONE_V2,AppearanceGlassMode.CLEAR,80,AppearanceCardShape.ROUNDED,AppearanceDensity.COMPACT,"#246BD6",AppearanceMotion.REDUCED,AppearanceBadgeStyle.RELIEF),
            "4|swiss|#A1B2C3|rounded|clear|80|rounded|comfortable|#246BD6|reduced|flat" to AppearanceSettings("#A1B2C3",AppearanceIconStyle.ROUNDED,
                AppearanceBasePalette.SWISS,AppearanceGlassMode.CLEAR,80,AppearanceCardShape.ROUNDED,AppearanceDensity.COMFORTABLE,"#246BD6",AppearanceMotion.REDUCED,AppearanceBadgeStyle.FLAT),
            "3|neutral|default|outline|off|50|normal|comfortable|inherit|system" to neutral
        )
        for((raw,expected) in rows) {
            assertTrue(p.edit().putString(key,raw).commit())
            val before=p.all.toMap()
            val store=AppearancePreferenceStore(readOnly(p))
            assertEquals(expected,store.readForRoot())
            assertEquals(expected,store.read())
            assertEquals(before,p.all)
            assertEquals(raw,p.getString(key,null))
        }
    }

    @Test fun presentMalformedUnknownAndWrongTypeRetainNeutralFallbackAndRawType() {
        val p=prefs()
        for(raw in listOf("","unknown","99|swiss|default|outline","4|taiga|invalid", "4|swiss|default")) {
            assertTrue(p.edit().putString(key,raw).commit())
            val before=p.all.toMap()
            assertEquals(neutral,AppearancePreferenceStore(readOnly(p)).readForRoot())
            assertEquals(before,p.all);assertEquals(raw,p.getString(key,null))
        }
        assertTrue(p.edit().putInt(key,123).commit())
        val intBefore=p.all.toMap()
        assertEquals(neutral,AppearancePreferenceStore(readOnly(p)).readForRoot())
        assertEquals(intBefore,p.all);assertEquals(123,p.getInt(key,0))
        assertTrue(p.edit().putBoolean(key,true).commit())
        val boolBefore=p.all.toMap()
        assertEquals(neutral,AppearancePreferenceStore(readOnly(p)).readForRoot())
        assertEquals(boolBefore,p.all);assertTrue(p.getBoolean(key,false))
    }

    @Test fun failedContainsDoesNotInferAbsenceOrReadDocument() {
        val p=prefs();val before=p.all.toMap()
        val broken=object:SharedPreferences by readOnly(p) {
            override fun contains(k:String?):Boolean=throw IllegalStateException("synthetic contains failure")
            override fun getString(k:String?,d:String?):String?=throw AssertionError("Unexpected read after failed contains")
        }
        assertEquals(neutral,AppearancePreferenceStore(broken).readForRoot())
        assertEquals(before,p.all)
    }

    @Test fun presentUnreadableDocumentDoesNotBecomeSwissOrWrite() {
        val p=prefs();assertTrue(p.edit().putString(key,"present").commit());val before=p.all.toMap()
        val broken=object:SharedPreferences by readOnly(p) {
            override fun getString(k:String?,d:String?):String?=throw IllegalStateException("synthetic getString failure")
        }
        assertEquals(neutral,AppearancePreferenceStore(broken).readForRoot())
        assertEquals(before,p.all)
    }

    @Test fun cancellationPropagatesAtBothPresenceAndReadStages() {
        val p=prefs();val cancel=CancellationException("synthetic cancellation")
        val presence=object:SharedPreferences by readOnly(p) { override fun contains(k:String?):Boolean=throw cancel }
        val beforePresence=p.all.toMap()
        try { AppearancePreferenceStore(presence).readForRoot();fail("Cancellation must escape") }
        catch(actual:CancellationException) { assertSame(cancel,actual) }
        assertEquals(beforePresence,p.all)
        assertTrue(p.edit().putString(key,"present").commit())
        val beforeRead=p.all.toMap()
        val read=object:SharedPreferences by readOnly(p) { override fun getString(k:String?,d:String?):String?=throw cancel }
        try { AppearancePreferenceStore(read).readForRoot();fail("Cancellation must escape") }
        catch(actual:CancellationException) { assertSame(cancel,actual) }
        assertEquals(beforeRead,p.all)
    }

    @Test fun explicitResetRemainsLegacyNeutralAndNeverReappliesFreshDefault() {
        val p=prefs();val store=AppearancePreferenceStore(p)
        assertEquals(swiss,store.readForRoot())
        assertEquals(PreferenceWriteResult.CONFIRMED,store.save(swiss))
        assertEquals(swiss,store.read());assertEquals(swiss,store.readForRoot())
        assertEquals(PreferenceWriteResult.CONFIRMED,store.reset())
        val raw="3|neutral|default|outline|off|50|normal|comfortable|inherit|system"
        assertEquals(raw,p.getString(key,null))
        assertEquals(neutral,AppearancePreferenceStore(readOnly(p)).readForRoot())
        assertEquals(neutral,AppearancePreferenceStore(readOnly(p)).read())
        assertEquals(raw,p.getString(key,null))
        assertEquals("1|#ABCDEF|rounded",p.getString("appearance_v1",null))
        assertEquals("keep",p.getString("unrelated",null))
    }
}
