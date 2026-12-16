package ru.dikora.app.data.community

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.CancellationException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CommunityStorageCancellationTest {
    @Test
    fun cancelledLoadDoesNotBecomeCorruptStorage() {
        val fixture = Fixture(failRead = 1)
        val failure = runCatching { fixture.storage.load() }.exceptionOrNull()
        assertSame(fixture.cancellation, failure)
        assertEquals(0, fixture.editAttempts)
    }

    @Test
    fun cancelledInitialReadDoesNotTransformOrWrite() {
        val fixture = Fixture(failRead = 1)
        var transformed = false
        val failure = runCatching {
            fixture.storage.update {
                transformed = true
                it
            }
        }.exceptionOrNull()
        assertSame(fixture.cancellation, failure)
        assertFalse(transformed)
        assertEquals(0, fixture.editAttempts)
    }

    @Test
    fun cancelledReadbackDoesNotRetryAnAlreadyCommittedWrite() {
        val fixture = Fixture(failRead = 2)
        val name = "Локальный профиль"
        val failure = runCatching {
            fixture.storage.update { it.copy(profile = it.profile.copy(displayName = name)) }
        }.exceptionOrNull()
        assertSame(fixture.cancellation, failure)
        assertEquals(1, fixture.editAttempts)
        assertTrue(fixture.savedSnapshot().contains(name))
    }

    private class Fixture(private val failRead: Int) {
        val cancellation = CancellationException("synthetic storage cancellation")
        private val application = RuntimeEnvironment.getApplication()
        private val original = application.getSharedPreferences("synthetic-community-test", Context.MODE_PRIVATE)
        private var reads = 0
        var editAttempts = 0
            private set

        private val controlled = object : SharedPreferences by original {
            override fun getString(key: String?, defValue: String?): String? {
                reads++
                if (reads == failRead) throw cancellation
                return original.getString(key, defValue)
            }

            override fun edit(): SharedPreferences.Editor {
                editAttempts++
                return original.edit()
            }
        }

        val storage = SharedPreferencesCommunityStorage(object : ContextWrapper(application) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = controlled
        })

        fun savedSnapshot(): String = original.getString(
            SharedPreferencesCommunityStorage.SNAPSHOT_KEY,
            "",
        ).orEmpty()
    }
}
