package ru.dikora.app.data.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiProfileCanonicalRoundTripTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun freshPrefs(): SharedPreferences =
        context.getSharedPreferences("synthetic_ai_profile_roundtrip", Context.MODE_PRIVATE).also {
            assertTrue(it.edit().clear().commit())
        }

    private fun seed(): AiSnapshot = AiSnapshot(
        conversations = listOf(AiConversation(
            id = "profile-roundtrip-fixture",
            title = "Контрольный диалог",
            createdAt = 1L,
            updatedAt = 2L,
            messages = listOf(AiMessage(
                id = "profile-reply-fixture",
                role = AiMessageRole.ASSISTANT,
                text = "Синтетический ответ",
                createdAt = 2L,
            )),
        )),
        preferences = AiPreferences(
            providerMode = AiProviderMode.ONLY_LOCAL,
            userProfile = AiUserProfile(customNotes = "Исходная заметка"),
        ),
    )

    private fun checkedProfileWrite(requested: AiUserProfile, canonical: AiUserProfile) {
        val prefs = freshPrefs()
        val store = SharedPreferencesAiStorage(prefs)
        val before = seed()
        assertEquals(AiWriteResult.Saved(before), store.update { before })
        fun changed(profile: AiUserProfile) =
            before.copy(preferences = before.preferences.copy(userProfile = profile))
        val expected = changed(canonical)
        val result = store.update { it.copy(preferences = it.preferences.copy(userProfile = requested)) }
        // The persisted semantics, including earlier conversation history, must remain unchanged.
        assertEquals(AiLoadResult.Success(expected), SharedPreferencesAiStorage(prefs).load())
        assertEquals("a supported canonicalized profile must not report a failure after committing",
            AiWriteResult.Saved(expected), result)
        val rawProfile = org.json.JSONObject(requireNotNull(prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY, null)))
            .getJSONObject("preferences").getJSONObject("userProfile")
        assertEquals(canonical.customNotes, rawProfile.getString("customNotes"))
        for ((field, values) in listOf(
            "favoriteSpecies" to canonical.favoriteSpecies,
            "preferredGearCategories" to canonical.preferredGearCategories,
            "preferredWaterTypes" to canonical.preferredWaterTypes,
            "generalizedLocations" to canonical.generalizedLocations,
        )) {
            val array = rawProfile.getJSONArray(field)
            assertEquals(field, values, (0 until array.length()).map(array::getString))
        }
    }

    @Test fun shortProfileWithNonblankListsRoundTrips() {
        val profile = AiUserProfile(
            favoriteSpecies = listOf("Окунь"),
            preferredGearCategories = listOf("Удочка"),
            preferredWaterTypes = listOf("Озеро"),
            generalizedLocations = listOf("Учебный регион"),
            customNotes = "Короткая заметка",
        )
        checkedProfileWrite(profile, profile)
    }

    @Test fun notesAboveStoredCapReportActualCanonicalizedProfile() {
        val bounded = "а".repeat(500)
        val requested = AiUserProfile(customNotes = bounded + "а")
        checkedProfileWrite(requested, requested.copy(customNotes = bounded))
    }

    @Test fun notesCapDoesNotReturnFalseFailureWhenDroppingWholeSupplementaryCharacter() {
        val bounded = "а".repeat(499)
        val requested = AiUserProfile(customNotes = bounded + "\uD83C\uDF32")
        checkedProfileWrite(requested, requested.copy(customNotes = bounded))
    }

    @Test fun supplementaryCharacterFittingExactlyInCapRoundTrips() {
        val profile = AiUserProfile(customNotes = "а".repeat(498) + "\uD83C\uDF32")
        checkedProfileWrite(profile, profile)
    }

    @Test fun redactedNotesReportActualCanonicalizedProfile() {
        val requested = AiUserProfile(customNotes = "пароль: syntheticFixture")
        checkedProfileWrite(requested, requested.copy(customNotes = "пароль: [скрыто]"))
    }

    @Test fun blankProfileListEntriesAreOmittedWithoutLosingNonblankValues() {
        val requested = AiUserProfile(
            favoriteSpecies = listOf("", "Окунь", " ", "Лещ"),
            preferredGearCategories = listOf("Удочка", "", " Катушка "),
            preferredWaterTypes = listOf(" ", "Озеро", "Река"),
            generalizedLocations = listOf("", " Учебный регион ", " ", "Другой регион"),
        )
        checkedProfileWrite(requested, requested.copy(
            favoriteSpecies = listOf("Окунь", "Лещ"),
            preferredGearCategories = listOf("Удочка", " Катушка "),
            preferredWaterTypes = listOf("Озеро", "Река"),
            generalizedLocations = listOf(" Учебный регион ", "Другой регион"),
        ))
    }

    @Test fun profileAtBothRawCapsStillSavesCanonicalUnicodeAndNonblankValues() {
        val notesPrefix = "а".repeat(498) + "\uD83C\uDF32"
        val retainedSpecies = List(48) { "Вид " + (it + 1) } + " Окунь "
        val requested = AiUserProfile(
            favoriteSpecies = listOf("\u2003") + retainedSpecies,
            customNotes = notesPrefix + "б".repeat(500),
        )
        assertEquals(50, requested.favoriteSpecies.size)
        assertEquals(1_000, requested.customNotes.length)
        checkedProfileWrite(requested, requested.copy(
            favoriteSpecies = retainedSpecies,
            customNotes = notesPrefix,
        ))
    }

    @Test fun excessiveRawNotesStillRejectWithoutEditingSavedHistory() {
        val prefs = freshPrefs()
        val before = seed()
        assertEquals(AiWriteResult.Saved(before), SharedPreferencesAiStorage(prefs).update { before })
        val key = SharedPreferencesAiStorage.SNAPSHOT_KEY
        val raw = requireNotNull(prefs.getString(key, null))
        val rejected = SharedPreferencesAiStorage(prefs).update { snapshot ->
            snapshot.copy(preferences = snapshot.preferences.copy(
                userProfile = AiUserProfile(customNotes = "а".repeat(1001)),
            ))
        }
        assertTrue(rejected is AiWriteResult.Failure)
        assertEquals(raw, prefs.getString(key, null))
        assertEquals(AiLoadResult.Success(before), SharedPreferencesAiStorage(prefs).load())
    }

    @Test fun excessiveRawFavoriteSpeciesStillRejectEvenWhenMostlyBlank() {
        val prefs = freshPrefs()
        val before = seed()
        val store = SharedPreferencesAiStorage(prefs)
        assertEquals(AiWriteResult.Saved(before), store.update { before })
        val key = SharedPreferencesAiStorage.SNAPSHOT_KEY
        val raw = requireNotNull(prefs.getString(key, null))
        val rejected = store.update { snapshot ->
            snapshot.copy(preferences = snapshot.preferences.copy(
                userProfile = AiUserProfile(favoriteSpecies = List(50) { " " } + "Окунь"),
            ))
        }
        assertTrue(rejected is AiWriteResult.Failure)
        assertEquals(raw, prefs.getString(key, null))
        assertEquals(AiLoadResult.Success(before), SharedPreferencesAiStorage(prefs).load())
    }
}
