package ru.dikora.app.data.core

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PreferenceFavoriteIdsIntegrityTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun malformedDocumentsArePreserved() {
        val prefs = context.getSharedPreferences("favorite-integrity-test", Context.MODE_PRIVATE)
        val store = preferenceFavoriteIds(prefs, "ids", Any())
        for (raw in listOf("[\"a\"] trailing", "['a']", "[\"a\",]", "[[\"a\"]]", "[\"a\",\"a\"]")) {
            check(prefs.edit().putString("ids", raw).commit())
            assertTrue(store.load().isFailure)
            assertTrue(store.setFavorite("b", true).isFailure)
            assertEquals(raw, prefs.getString("ids", null))
        }
    }

    @Test fun invalidUnicodeCannotReplaceValidFavoriteList() {
        val prefs = context.getSharedPreferences("favorite-integrity-test", Context.MODE_PRIVATE)
        check(prefs.edit().putString("ids", "[\"a\"]").commit())
        val store = preferenceFavoriteIds(prefs, "ids", Any())
        assertTrue(store.setFavorite("\uD800", true).isFailure)
        assertEquals(setOf("a"), store.load().getOrThrow())
        assertEquals("[\"a\"]", prefs.getString("ids", null))
        assertEquals(setOf("a", "b"), store.setFavorite("b", true).getOrThrow())
    }
}
