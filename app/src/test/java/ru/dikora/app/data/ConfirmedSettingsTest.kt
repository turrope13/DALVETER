package ru.dikora.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.knowledge.KnowledgeReaderPreferences

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConfirmedSettingsTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun preferences(): SharedPreferences =
        context.getSharedPreferences("confirmed-settings-test", Context.MODE_PRIVATE).also {
            check(it.edit().clear().commit())
        }

    @Test fun savesThemeAndWelcomeWithoutChangingUnrelatedData() {
        val prefs = preferences()
        check(prefs.edit().putString("unrelated", "keep").commit())
        val store = LocalStore(prefs)
        assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(true))
        assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
        assertTrue(LocalStore(prefs).isDarkTheme)
        assertTrue(LocalStore(prefs).hasCompletedWelcome)
        assertEquals("keep", prefs.getString("unrelated", null))
    }

    @Test fun blockedWritesNeverCreateKeys() {
        val prefs = preferences()
        val store = LocalStore(prefs)
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertEquals(PreferenceWriteResult.BLOCKED, store.saveDarkTheme(true))
            assertEquals(PreferenceWriteResult.BLOCKED, store.saveWelcome(true))
        }
        assertFalse(prefs.contains("dark_theme"))
        assertFalse(prefs.contains("welcome_complete"))
    }

    @Test fun failedCommitIsUncertainEvenWhenMemoryChanges() {
        val prefs = preferences()
        val failing = object : SharedPreferences by prefs {
            override fun edit(): SharedPreferences.Editor {
                val delegate = prefs.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
                        delegate.putBoolean(key, value)
                        return this
                    }

                    override fun commit(): Boolean {
                        delegate.apply()
                        return false
                    }
                }
            }
        }
        assertEquals(PreferenceWriteResult.UNCERTAIN, LocalStore(failing).saveDarkTheme(true))
        assertTrue(LocalStore(prefs).isDarkTheme)
    }

    @Test fun malformedOptionalSettingsDoNotCrashOrRewriteStoredValues() {
        val prefs = preferences()
        check(prefs.edit().putString("dark_theme", "legacy").putInt("welcome_complete", 1)
            .putString("unrelated", "keep").commit())
        val store = LocalStore(prefs)
        assertFalse(store.isDarkTheme)
        assertFalse(store.hasCompletedWelcome)
        assertEquals("legacy", prefs.getString("dark_theme", null))
        assertEquals(1, prefs.getInt("welcome_complete", 0))
        assertEquals("keep", prefs.getString("unrelated", null))
        assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(true))
        assertTrue(store.isDarkTheme)
        assertEquals(1, prefs.getInt("welcome_complete", 0))
    }

    @Test fun readerScaleBlocksInvalidAndExclusiveWrites() {
        val prefs = context.getSharedPreferences(
            KnowledgeReaderPreferences.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        check(prefs.edit().clear().commit())
        val reader = KnowledgeReaderPreferences
        assertEquals(PreferenceWriteResult.CONFIRMED, reader.saveTextScalePercent(context, 115))
        assertEquals(PreferenceWriteResult.BLOCKED, reader.saveTextScalePercent(context, 999))
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertEquals(PreferenceWriteResult.BLOCKED, reader.saveTextScalePercent(context, 130))
        }
        assertEquals(115, reader.readTextScalePercent(context))
    }
}
