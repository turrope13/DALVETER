package ru.dikora.app.data

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import ru.dikora.app.data.backup.guardBackupJson
import ru.dikora.app.data.profile.HomeRegionCatalog
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Lightweight settings/places store; the JOURNAL data path continues to use Room. */
class LocalStore internal constructor(private val preferences: SharedPreferences) : PlaceStorage {
    constructor(context: Context) : this(context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE))

    /** Compatibility setter: call only from a worker thread. */
    var isDarkTheme: Boolean
        get() = readBoolean(KEY_DARK_THEME)
        set(value) { check(saveDarkTheme(value) == PreferenceWriteResult.CONFIRMED) }

    /** Compatibility setter: call only from a worker thread. */
    var hasCompletedWelcome: Boolean
        get() = readBoolean(KEY_WELCOME)
        set(value) { check(saveWelcome(value) == PreferenceWriteResult.CONFIRMED) }

    val homeRegionId: String?
        get() = try {
            HomeRegionCatalog.find(preferences.getString(KEY_HOME_REGION, null))?.id
        } catch (_: ClassCastException) {
            null
        }

    internal fun saveHomeRegion(id: String?): PreferenceWriteResult {
        if (id != null && HomeRegionCatalog.find(id) == null) return PreferenceWriteResult.UNCERTAIN
        return ConfirmedPreferenceWrite.save(
            id,
            commit = { preferences.edit().putString(KEY_HOME_REGION, it).commit() },
            read = { preferences.getString(KEY_HOME_REGION, null) },
        )
    }

    internal fun saveDarkTheme(value: Boolean): PreferenceWriteResult =
        saveBoolean(KEY_DARK_THEME, value)

    internal fun saveWelcome(value: Boolean): PreferenceWriteResult =
        saveBoolean(KEY_WELCOME, value)

    // A malformed optional UI setting must not prevent startup or rewrite unrelated data.
    private fun readBoolean(key: String): Boolean = try {
        preferences.getBoolean(key, false)
    } catch (_: ClassCastException) {
        false
    }

    private fun saveBoolean(key: String, value: Boolean): PreferenceWriteResult =
        ConfirmedPreferenceWrite.save(
            value,
            commit = { preferences.edit().putBoolean(key, it).commit() },
            read = { if (preferences.contains(key)) preferences.getBoolean(key, false) else !value }
        )

    fun trips(): List<TripEntry> {
        val raw = readTripsDocument()
        guardBackupJson(raw, '[')
        return decodeTrips(raw)
    }

    // Compatibility view: unknown legacy entries may not be displayable, but
    // are never used as the source for rewriting the stored document.
    private fun decodeTrips(raw: String): List<TripEntry> = readTripArray(raw) { item ->
        TripEntry(
            id = item.optString("id"),
            title = item.optString("title"),
            kind = TripKind.valueOf(item.optString("kind", TripKind.FISHING.name)),
            createdAt = item.optLong("createdAt")
        )
    }

    /** Legacy synchronous API. Invoke from a worker thread: durable commit can block.
     * Do not automatically retry on an uncertain result; reload the stored document.
     */
    fun addTrip(title: String, kind: TripKind): List<TripEntry> {
        val entry = TripEntry(UUID.randomUUID().toString(), title, kind, System.currentTimeMillis())
        val confirmed = LegacyTripDocument.append(
            read = ::readTripsDocument,
            commit = { raw -> preferences.edit().putString(KEY_TRIPS, raw).commit() },
            encodedRow = entry.toJson().toString(),
            validate = { raw -> JSONArray(raw); Unit }
        )
        return decodeTrips(confirmed)
    }

    private fun readTripsDocument(): String = preferences.getString(KEY_TRIPS, "[]")
        ?: error("Локальная история поездок недоступна.")

    /** Kept for callers using the previous LocalStore API. Throws rather than hiding corrupt data. */
    fun places(): List<PlaceEntry> = when (val loaded = loadPlaces()) {
        is PlaceLoadResult.Success -> loaded.places
        is PlaceLoadResult.Failure -> throw IllegalStateException(loaded.message)
    }

    /** Kept for compatibility with the former add-only places screen. */
    fun addPlace(name: String, note: String): List<PlaceEntry> {
        val newPlace = PlaceEntry(UUID.randomUUID().toString(), name, note, System.currentTimeMillis())
        return when (val update = updatePlaces { current -> listOf(newPlace) + current }) {
            is PlaceUpdateResult.Updated -> update.places
            is PlaceUpdateResult.Rejected -> error(update.message)
            is PlaceUpdateResult.WriteFailed -> error(update.message)
        }
    }

    override fun loadPlaces(): PlaceLoadResult = synchronized(PLACE_LOCK) { loadPlacesUnsafe() }

    override fun updatePlaces(transform: (List<PlaceEntry>) -> List<PlaceEntry>): PlaceUpdateResult = withRestoreDocumentWrite({ PlaceUpdateResult.Rejected("Запись временно заблокирована.") }) {
        synchronized(PLACE_LOCK) {
            val current = when (val loaded = loadPlacesUnsafe(forMutation = true)) {
                is PlaceLoadResult.Success -> loaded.places
                is PlaceLoadResult.Failure -> return@synchronized PlaceUpdateResult.Rejected(loaded.message)
            }
            val updated = try {
                transform(current)
            } catch (error: Exception) {
                return@synchronized PlaceUpdateResult.Rejected(error.message ?: "Изменение места отклонено.")
            }
            val encoded = try {
                SavedPlaceDocumentCodec.encode(updated)
            } catch (error: Exception) {
                return@synchronized PlaceUpdateResult.Rejected(error.message ?: "Не удалось подготовить запись мест.")
            }
            commitPlaceUpdate(encoded, updated)
        }
    }

    /** Caller retains the store lock and ordinary restore admission through readback. */
    private fun commitPlaceUpdate(encoded: String, updated: List<PlaceEntry>): PlaceUpdateResult = try {
        val committed = preferences.edit().putString(KEY_PLACES, encoded).commit()
        val observed = loadPlacesUnsafe()
        val matchingRows = observed is PlaceLoadResult.Success && observed.places == updated
        if (committed && readPlacesDocument() == encoded && matchingRows) {
            PlaceUpdateResult.Updated(updated)
        } else {
            PlaceUpdateResult.WriteFailed("Запись мест на диск не подтверждена. Проверь данные перед повтором.")
        }
    } catch (error: Exception) {
        PlaceUpdateResult.WriteFailed(
            "Результат записи мест не подтверждён: " + (error.message ?: "ошибка хранилища")
        )
    }

    private fun readPlacesDocument(): String = preferences.getString(KEY_PLACES, "[]")
        ?: error("Хранилище мест недоступно.")

    private fun loadPlacesUnsafe(forMutation: Boolean = false): PlaceLoadResult = try {
        PlaceLoadResult.Success(SavedPlaceDocumentCodec.decode(readPlacesDocument(), forMutation))
    } catch (error: Exception) {
        PlaceLoadResult.Failure(
            "Не удалось прочитать сохранённые места. Исходные данные не изменены. " +
                (error.message ?: "Проверьте данные приложения.")
        )
    }

    private fun <T> readTripArray(raw: String, mapper: (JSONObject) -> T): List<T> {
        val json = JSONArray(raw)
        return buildList {
            for (index in 0 until json.length()) {
                runCatching { mapper(json.getJSONObject(index)) }.getOrNull()?.let(::add)
            }
        }
    }

    private fun TripEntry.toJson() = JSONObject().put("id", id).put("title", title).put("kind", kind.name).put("createdAt", createdAt)

    private companion object {
        val PLACE_LOCK = Any()
        const val KEY_DARK_THEME = "dark_theme"
        const val KEY_HOME_REGION = "home_region_id_v1"
        const val KEY_WELCOME = "welcome_complete"
        const val KEY_TRIPS = "journal_entries"
        const val KEY_PLACES = "saved_places"
    }
}

enum class TripKind(val label: String) {
    FISHING("Рыбалка"), HUNTING("Охота")
}

data class TripEntry(val id: String, val title: String, val kind: TripKind, val createdAt: Long)
