package ru.dikora.app.data.appearance

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppearancePreferenceStoreTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val key = AppearancePreferences.DOCUMENT_KEY
    private val custom = AppearanceSettings("#A1B2C3", AppearanceIconStyle.ROUNDED, AppearanceBasePalette.VIOLET,
        AppearanceGlassMode.CLEAR, 80, AppearanceCardShape.ROUNDED, AppearanceDensity.COMPACT,
        "#246BD6", AppearanceMotion.REDUCED)

    private fun preferences(): SharedPreferences = context.getSharedPreferences(
        "appearance-preferences-synthetic-test", Context.MODE_PRIVATE
    ).also { check(it.edit().clear().commit()) }

    @Test fun explicitSaveAndResetPersistAcrossStoreInstancesAndKeepUnrelatedKeys() {
        val prefs = preferences()
        check(prefs.edit().putString("unrelated", "keep").commit())
        val store = AppearancePreferenceStore(prefs)
        assertEquals(AppearanceSettings(), store.read())
        assertFalse(prefs.contains(key))
        assertEquals(PreferenceWriteResult.CONFIRMED, store.save(custom))
        assertEquals("3|violet|#A1B2C3|rounded|clear|80|rounded|compact|#246BD6|reduced", prefs.getString(key, null))
        assertEquals(custom, AppearancePreferenceStore(prefs).read())
        assertEquals(PreferenceWriteResult.CONFIRMED, store.reset())
        assertEquals(AppearanceSettings(), AppearancePreferenceStore(prefs).read())
        assertEquals("3|neutral|default|outline|off|50|normal|comfortable|inherit|system", prefs.getString(key, null))
        assertEquals("keep", prefs.getString("unrelated", null))
    }

    @Test fun v2StylePersistsInSameKeyOnlyOnExplicitSaveAndKeepsCustomColors() {
        val prefs = preferences()
        val old = "4|taiga|#A1B2C3|rounded|clear|80|rounded|compact|#246BD6|reduced|relief"
        val new = "5|stone-v2|#A1B2C3|rounded|clear|80|rounded|compact|#246BD6|reduced|relief"
        check(prefs.edit().putString(key, old).putString("unrelated", "keep").commit())
        var edits = 0
        val counted = object : SharedPreferences by prefs {
            override fun edit(): SharedPreferences.Editor {
                edits++
                return prefs.edit()
            }
        }
        val store = AppearancePreferenceStore(counted)
        val oldSettings = store.read()
        assertEquals("TAIGA", oldSettings.basePalette.name)
        assertEquals(old, prefs.getString(key, null))
        assertEquals(0, edits)
        val newSettings = AppearanceCodec.decode(new)
        assertEquals("V2_STYLE_PERSISTENCE_REQUIRED", "STONE_V2", newSettings.basePalette.name)
        assertEquals(newSettings, oldSettings.copy(basePalette = newSettings.basePalette))
        assertEquals(PreferenceWriteResult.CONFIRMED, store.save(newSettings))
        assertEquals(1, edits)
        assertEquals(new, prefs.getString(key, null))
        assertEquals(newSettings, AppearancePreferenceStore(counted).read())
        assertEquals(1, edits)
        assertEquals("keep", prefs.getString("unrelated", null))
        assertEquals(PreferenceWriteResult.CONFIRMED, store.reset())
        assertEquals(2, edits)
        assertEquals("3|neutral|default|outline|off|50|normal|comfortable|inherit|system", prefs.getString(key, null))
        assertEquals("keep", prefs.getString("unrelated", null))
    }

    @Test fun obsoleteUnshippedVersionKeyIsUntouchedByReadAndExplicitReset() {
        val prefs = preferences()
        val oldKey = "appearance_v1"
        val oldRaw = "1|#ABCDEF|rounded"
        assertEquals("appearance_v2", key)
        check(prefs.edit().putString(oldKey, oldRaw).commit())
        val store = AppearancePreferenceStore(prefs)
        assertEquals(AppearanceSettings(), store.read())
        assertFalse(prefs.contains(key))
        assertEquals(oldRaw, prefs.getString(oldKey, null))
        assertEquals(PreferenceWriteResult.CONFIRMED, store.save(custom))
        assertEquals(PreferenceWriteResult.CONFIRMED, store.reset())
        assertEquals(oldRaw, prefs.getString(oldKey, null))
        assertEquals("3|neutral|default|outline|off|50|normal|comfortable|inherit|system", prefs.getString(key, null))
    }

    @Test fun v2MigrationIsReadOnlyUntilOneConfirmedExplicitSave() {
        val prefs = preferences()
        val legacy = "2|violet|#A1B2C3|rounded"
        val earlierDraft = "1|#ABCDEF|rounded"
        check(prefs.edit().putString(key, legacy).putString("appearance_v1", earlierDraft)
            .putString("unrelated", "keep").commit())
        var edits = 0
        var commits = 0
        var puts = 0
        val counted = object : SharedPreferences by prefs {
            override fun edit(): SharedPreferences.Editor {
                edits++
                val delegate = prefs.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        assertEquals(AppearancePreferences.DOCUMENT_KEY, key)
                        puts++
                        delegate.putString(key, value)
                        return this
                    }
                    override fun commit(): Boolean {
                        commits++
                        return delegate.commit()
                    }
                }
            }
        }
        val old = AppearanceSettings("#A1B2C3", AppearanceIconStyle.ROUNDED, AppearanceBasePalette.VIOLET)
        val store = AppearancePreferenceStore(counted)
        assertEquals(old, store.read())
        assertEquals(old, AppearancePreferenceStore(counted).read())
        assertEquals(legacy, prefs.getString(key, null))
        assertEquals(0, edits)
        assertEquals(0, commits)
        assertEquals(0, puts)
        assertEquals(PreferenceWriteResult.CONFIRMED, store.save(custom))
        assertEquals(1, edits)
        assertEquals(1, commits)
        assertEquals(1, puts)
        assertEquals("3|violet|#A1B2C3|rounded|clear|80|rounded|compact|#246BD6|reduced", prefs.getString(key, null))
        assertEquals(custom, AppearancePreferenceStore(counted).read())
        assertEquals(earlierDraft, prefs.getString("appearance_v1", null))
        assertEquals("keep", prefs.getString("unrelated", null))
    }

    @Test fun malformedOrUnknownStoredDataIsNotSilentlyRewritten() {
        val prefs = preferences()
        val raw = "4|violet|#AABBCC|rounded|clear|80|rounded|compact|#246BD6|reduced"
        check(prefs.edit().putString(key, raw).commit())
        assertEquals(AppearanceSettings(), AppearancePreferenceStore(prefs).read())
        assertEquals(raw, prefs.getString(key, null))
        check(prefs.edit().putInt(key, 123).commit())
        assertEquals(AppearanceSettings(), AppearancePreferenceStore(prefs).read())
        assertEquals(123, prefs.getInt(key, 0))
    }

    @Test fun invalidSaveDoesNotOverwriteExistingDocument() {
        val prefs = preferences()
        val store = AppearancePreferenceStore(prefs)
        assertEquals(PreferenceWriteResult.CONFIRMED, store.save(custom))
        val raw = prefs.getString(key, null)
        for (invalid in listOf(custom.copy(accentHex = "#aabbcc"),
            custom.copy(navigationAccentHex = "#aabbcc"), custom.copy(glassIntensity = -1),
            custom.copy(glassMode = AppearanceGlassMode.OFF, glassIntensity = 101))) {
            assertEquals(PreferenceWriteResult.BLOCKED, store.save(invalid))
            assertEquals(raw, prefs.getString(key, null))
            assertEquals(custom, store.read())
        }
    }

    @Test fun exclusiveRestoreAdmissionBlocksBothSaveAndExplicitReset() {
        val prefs = preferences()
        val store = AppearancePreferenceStore(prefs)
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertEquals(PreferenceWriteResult.BLOCKED, store.save(custom))
            assertEquals(PreferenceWriteResult.BLOCKED, store.reset())
            assertFalse(prefs.contains(key))
        }
        assertEquals(PreferenceWriteResult.CONFIRMED, store.save(custom))
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertEquals(PreferenceWriteResult.BLOCKED, store.reset())
            assertEquals(custom, store.read())
        }
    }

    @Test fun falseCommitIsUncertainAndNeverRetriedEvenWhenMemoryChanges() {
        val prefs = preferences()
        var attempts = 0
        val failing = object : SharedPreferences by prefs {
            override fun edit(): SharedPreferences.Editor {
                val delegate = prefs.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        delegate.putString(key, value)
                        return this
                    }
                    override fun commit(): Boolean {
                        attempts += 1
                        delegate.apply()
                        return false
                    }
                }
            }
        }
        assertEquals(PreferenceWriteResult.UNCERTAIN, AppearancePreferenceStore(failing).save(custom))
        assertEquals(1, attempts)
        assertEquals(custom, AppearancePreferenceStore(prefs).read())
    }

    @Test fun trueCommitRequiresExactRawReadbackEvenForReset() {
        val prefs = preferences()
        var attempts = 0
        val lying = object : SharedPreferences by prefs {
            override fun edit(): SharedPreferences.Editor {
                val delegate = prefs.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor = this
                    override fun commit(): Boolean {
                        attempts += 1
                        return true
                    }
                }
            }
        }
        val store = AppearancePreferenceStore(lying)
        assertEquals(PreferenceWriteResult.UNCERTAIN, store.save(custom))
        assertEquals(PreferenceWriteResult.UNCERTAIN, store.reset())
        assertEquals(2, attempts)
        assertNull(prefs.getString(key, null))
    }

    @Test fun unreadableReadbackIsUncertainWithoutRetry() {
        val prefs = preferences()
        var reads = 0
        val unreadable = object : SharedPreferences by prefs {
            override fun getString(key: String?, defValue: String?): String? {
                reads += 1
                throw IllegalStateException("synthetic readback fault")
            }
        }
        assertEquals(PreferenceWriteResult.UNCERTAIN, AppearancePreferenceStore(unreadable).save(custom))
        assertEquals(1, reads)
        assertEquals(custom, AppearancePreferenceStore(prefs).read())
    }

    @Test(expected = CancellationException::class)
    fun cancellationIsNotConvertedToUncertain() {
        val prefs = preferences()
        val cancelled = object : SharedPreferences by prefs {
            override fun edit(): SharedPreferences.Editor = throw CancellationException("synthetic cancellation")
        }
        AppearancePreferenceStore(cancelled).save(custom)
    }

    @Test fun contextAdapterUsesOnlyDedicatedNamespaceAndExplicitWrites() {
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        check(prefs.edit().clear().commit())
        assertEquals(AppearanceSettings(), AppearancePreferences.read(context))
        assertFalse(prefs.contains(key))
        assertEquals(PreferenceWriteResult.BLOCKED, AppearancePreferences.save(context, custom.copy(glassIntensity = 101)))
        assertEquals(PreferenceWriteResult.BLOCKED, AppearancePreferences.save(context, custom.copy(navigationAccentHex = "#bad")))
        assertFalse(prefs.contains(key))
        assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, custom))
        assertTrue(prefs.contains(key))
        assertEquals(custom, AppearancePreferences.read(context.applicationContext))
        assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.reset(context))
        assertEquals(AppearanceSettings(), AppearancePreferences.read(context))
    }

    @Test fun oldV3StaysByteExactUntilExplicitPremiumSaveAndLegacyReset() {
        val prefs = preferences()
        val rawV3 = "3|violet|#A1B2C3|rounded|clear|80|rounded|compact|#246BD6|reduced"
        val rawV1 = "1|#ABCDEF|rounded"
        check(prefs.edit().putString(key, rawV3).putString("appearance_v1", rawV1)
            .putString("unrelated", "keep").commit())
        var edits = 0
        var commits = 0
        var puts = 0
        val counted = object : SharedPreferences by prefs {
            override fun edit(): SharedPreferences.Editor {
                edits++
                val delegate = prefs.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        assertEquals(AppearancePreferences.DOCUMENT_KEY, key)
                        puts++
                        delegate.putString(key, value)
                        return this
                    }
                    override fun commit(): Boolean { commits++; return delegate.commit() }
                }
            }
        }
        val store = AppearancePreferenceStore(counted)
        assertEquals(custom, store.read())
        assertEquals(custom, AppearancePreferenceStore(counted).read())
        assertEquals(rawV3, prefs.getString(key, null))
        assertEquals(0, edits); assertEquals(0, commits); assertEquals(0, puts)
        val premium = custom.copy(basePalette = AppearanceBasePalette.NATURE, badgeStyle = AppearanceBadgeStyle.RELIEF)
        val rawV4 = "4|nature|#A1B2C3|rounded|clear|80|rounded|compact|#246BD6|reduced|relief"
        assertEquals(PreferenceWriteResult.CONFIRMED, store.save(premium))
        assertEquals(1, edits); assertEquals(1, commits); assertEquals(1, puts)
        assertEquals(rawV4, prefs.getString(key, null))
        assertEquals(premium, AppearancePreferenceStore(counted).read())
        assertEquals(rawV4, prefs.getString(key, null))
        assertEquals(1, edits)
        assertEquals(PreferenceWriteResult.CONFIRMED, store.reset())
        assertEquals(2, edits); assertEquals(2, commits); assertEquals(2, puts)
        assertEquals("3|neutral|default|outline|off|50|normal|comfortable|inherit|system", prefs.getString(key, null))
        assertEquals(rawV1, prefs.getString("appearance_v1", null))
        assertEquals("keep", prefs.getString("unrelated", null))
    }

    @Test fun malformedPremiumAndUnknownFuturePayloadStayRawWithoutRepair() {
        val prefs = preferences()
        for (raw in listOf("4|nature|default|outline|frost|50|normal|comfortable|inherit|system|unknown",
            "5|pearl|default|outline|off|50|normal|comfortable|inherit|system|flat",
            "3|nature|default|outline|off|50|normal|comfortable|inherit|system")) {
            check(prefs.edit().putString(key, raw).commit())
            assertEquals(AppearanceSettings(), AppearancePreferenceStore(prefs).read())
            assertEquals(raw, prefs.getString(key, null))
        }
    }

}
