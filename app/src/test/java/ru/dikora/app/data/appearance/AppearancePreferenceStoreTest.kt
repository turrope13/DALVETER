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
    private val custom = AppearanceSettings("#A1B2C3", AppearanceIconStyle.ROUNDED, AppearanceBasePalette.VIOLET)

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
        assertEquals("2|violet|#A1B2C3|rounded", prefs.getString(key, null))
        assertEquals(custom, AppearancePreferenceStore(prefs).read())
        assertEquals(PreferenceWriteResult.CONFIRMED, store.reset())
        assertEquals(AppearanceSettings(), AppearancePreferenceStore(prefs).read())
        assertEquals("2|neutral|default|outline", prefs.getString(key, null))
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
        assertEquals("2|neutral|default|outline", prefs.getString(key, null))
    }

    @Test fun malformedOrUnknownStoredDataIsNotSilentlyRewritten() {
        val prefs = preferences()
        val raw = "3|violet|#AABBCC|future"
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
        assertEquals(PreferenceWriteResult.BLOCKED, store.save(AppearanceSettings("#aabbcc")))
        assertEquals(custom, store.read())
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
        assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, custom))
        assertTrue(prefs.contains(key))
        assertEquals(custom, AppearancePreferences.read(context.applicationContext))
        assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.reset(context))
        assertEquals(AppearanceSettings(), AppearancePreferences.read(context))
    }
}
