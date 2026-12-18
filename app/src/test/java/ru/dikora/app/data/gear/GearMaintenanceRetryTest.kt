package ru.dikora.app.data.gear

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GearMaintenanceRetryTest {
    private val raw = RuntimeEnvironment.getApplication().getSharedPreferences("gear-maintenance-retry", Context.MODE_PRIVATE)
    private val date = 1_700_000_000_000L
    private val token = UUID.fromString("002e6304-e528-49c3-9721-b664810c2ac4")

    @Test fun sameRetryConfirmsAlreadyVisibleEventWithoutAnotherRow() {
        val uncertain = GearMaintenanceStore(UncertainPreferences(raw))
        assertTrue(uncertain.add("item", date, "Проверка", "Смазано", token).isFailure)
        assertEquals(1, entries().size)
        val observed = entries().single()
        val again = GearMaintenanceStore(raw).add("item", date, " Проверка ", "Смазано ", token).getOrThrow()
        assertEquals(token.toString(), again.id)
        assertEquals(observed, again)
        assertEquals(listOf(observed), entries())
    }

    @Test fun changedRetryCannotOverwriteVisibleEventOrAppendAnother() {
        assertTrue(GearMaintenanceStore(UncertainPreferences(raw)).add("item", date, "Проверка", "", token).isFailure)
        val before = raw.all.toMap()
        val result = GearMaintenanceStore(raw).add("item", date, "Другой текст", "", token)
        assertTrue(result.isFailure)
        assertEquals(before, raw.all)
        assertEquals("Проверка", entries().single().summary)
    }

    @Test fun separateDraftIdsAllowTwoIntentionalSameDayEvents() {
        val store = GearMaintenanceStore(raw)
        store.add("item", date, "Проверка", "", token).getOrThrow()
        store.add("item", date, "Проверка", "", UUID.fromString("8baa697c-38b7-4d1b-81fe-eed14e41270c")).getOrThrow()
        assertEquals(2, entries().size)
        assertEquals(2, entries().map { it.id }.toSet().size)
    }

    private fun entries() = (GearMaintenanceStore(raw).load() as GearMaintenanceLoadResult.Success).entries

    private class UncertainPreferences(private val delegate: SharedPreferences) : SharedPreferences by delegate {
        override fun edit(): SharedPreferences.Editor {
            val original = delegate.edit()
            return object : SharedPreferences.Editor by original {
                override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                    original.putString(key, value)
                    return this
                }

                override fun commit(): Boolean {
                    check(original.commit())
                    return false // Preference became visible, but caller did not get a successful receipt.
                }
            }
        }
    }
}
