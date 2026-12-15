package ru.dikora.app.data

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import ru.dikora.app.data.backup.guardBackupJson
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID

/** Lightweight settings/places store; the JOURNAL data path continues to use Room. */
class LocalStore internal constructor(private val preferences: SharedPreferences) : PlaceStorage {
    constructor(context: Context) : this(context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE))

    /** Compatibility setter: call only from a worker thread. */
    var isDarkTheme: Boolean
        get() = preferences.getBoolean(KEY_DARK_THEME, false)
        set(value) { check(saveDarkTheme(value) == PreferenceWriteResult.CONFIRMED) }

    /** Compatibility setter: call only from a worker thread. */
    var hasCompletedWelcome: Boolean
        get() = preferences.getBoolean(KEY_WELCOME, false)
        set(value) { check(saveWelcome(value) == PreferenceWriteResult.CONFIRMED) }

    internal fun saveDarkTheme(value: Boolean): PreferenceWriteResult =
        saveBoolean(KEY_DARK_THEME, value)

    internal fun saveWelcome(value: Boolean): PreferenceWriteResult =
        saveBoolean(KEY_WELCOME, value)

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
                encodePlaceUpdate(updated)
            } catch (error: Exception) {
                return@synchronized PlaceUpdateResult.Rejected(error.message ?: "Не удалось подготовить запись мест.")
            }
            commitPlaceUpdate(encoded, updated)
        }
    }

    private fun encodePlaceUpdate(updated: List<PlaceEntry>): String {
        require(updated.all { place -> place.photoFileNames.all(::isSafeLocalPhotoName) }) {
            "Имя файла фотографии недопустимо."
        }
        validatePlaceIds(updated)
        val document = JSONArray().apply { updated.forEach { put(it.toJson()) } }.toString()
        require(decodePlaceDocument(document, forMutation = true) == updated) {
            "Новые данные мест не проходят проверку формата."
        }
        return document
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

    private fun decodePlaceDocument(raw: String, forMutation: Boolean): List<PlaceEntry> {
        guardBackupJson(raw, '[')
        val array = JSONArray(raw)
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.opt(index) as? JSONObject
                    ?: throw JSONException("Запись места №${index + 1} не является объектом.")
                if (forMutation) item.validatePlaceForRewrite()
                add(item.toPlaceEntry())
            }
        }.also(::validatePlaceIds)
    }

    private fun validatePlaceIds(places: List<PlaceEntry>) {
        val ids = HashSet<String>()
        require(places.all { it.id.isNotBlank() && ids.add(it.id) }) {
            "Идентификаторы сохранённых мест отсутствуют или повторяются."
        }
    }

    // A legacy or newer app may have fields this version cannot round-trip.
    // Keep the original document unchanged rather than silently discarding them.
    private fun JSONObject.validatePlaceForRewrite() {
        require(keys().asSequence().all { it in PLACE_FIELDS }) {
            "Места содержат неизвестные поля. Изменение заблокировано для сохранности данных."
        }
        require(opt("id") is String) { "Некорректный идентификатор места." }
        for (key in listOf("name", "note", "category")) {
            require(!has(key) || opt(key) is String) { "Некорректное текстовое поле места." }
        }
        val timestamp = opt("createdAt")
        val integralTimestamp = timestamp is Int || timestamp is Long
        require(!has("createdAt") || integralTimestamp) {
            "Некорректное время создания места."
        }
    }

    private fun loadPlacesUnsafe(forMutation: Boolean = false): PlaceLoadResult = try {
        PlaceLoadResult.Success(decodePlaceDocument(readPlacesDocument(), forMutation))
    } catch (error: Exception) {
        PlaceLoadResult.Failure(
            "Не удалось прочитать сохранённые места. Исходные данные не изменены. " +
                (error.message ?: "Проверьте данные приложения.")
        )
    }

    private fun JSONObject.toPlaceEntry(): PlaceEntry {
        val latitude = optionalCoordinate("latitude")
        val longitude = optionalCoordinate("longitude")
        require((latitude == null) == (longitude == null)) {
            "У места должна быть сохранена пара координат."
        }
        require(latitude == null || CoordinateValidator.isValid(latitude, longitude!!)) {
            "У места сохранены координаты вне допустимого диапазона."
        }

        val photoArray = if (!has("photoFileNames") || isNull("photoFileNames")) {
            null
        } else {
            optJSONArray("photoFileNames") ?: throw JSONException("Список фотографий имеет неверный формат.")
        }
        val photoNames = if (photoArray == null) {
            emptyList()
        } else {
            buildList {
                for (index in 0 until photoArray.length()) {
                    val fileName = photoArray.opt(index) as? String
                        ?: throw JSONException("Имя фотографии должно быть строкой.")
                    require(isSafeLocalPhotoName(fileName)) {
                        "Имя файла фотографии недопустимо."
                    }
                    add(fileName)
                }
            }
        }

        val storedCategory = optString("category").takeIf(String::isNotBlank)
        val category = if (storedCategory == null) {
            PlaceCategory.OTHER
        } else {
            PlaceCategory.entries.firstOrNull { it.name == storedCategory }
                ?: throw JSONException("Неизвестная категория места.")
        }
        listOf("isFavorite", "isPrivate").forEach { key ->
            if (has(key) && opt(key) !is Boolean) throw JSONException("Поле $key имеет неверный формат.")
        }
        require(optBoolean("isPrivate", true)) { "Публикация мест MAP не поддерживается." }

        return PlaceEntry(
            id = (opt("id") as? String) ?: throw JSONException("Некорректный идентификатор места."),
            name = optString("name"),
            note = optString("note"),
            createdAt = optLong("createdAt"),
            category = category,
            latitude = latitude,
            longitude = longitude,
            photoFileNames = photoNames,
            isFavorite = optBoolean("isFavorite", false),
            isPrivate = optBoolean("isPrivate", true)
        )
    }

    private fun JSONObject.optionalCoordinate(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val value = opt(key)
        val number = when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull()
            else -> null
        } ?: throw JSONException("Координата $key имеет неверный формат.")
        require(number.isFinite()) { "Координата $key не является конечным числом." }
        return number
    }

    private fun PlaceEntry.toJson() = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("note", note)
        .put("createdAt", createdAt)
        .put("category", category.name)
        .put("latitude", latitude ?: JSONObject.NULL)
        .put("longitude", longitude ?: JSONObject.NULL)
        .put("photoFileNames", JSONArray(photoFileNames))
        .put("isFavorite", isFavorite)
        .put("isPrivate", isPrivate)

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
        const val KEY_WELCOME = "welcome_complete"
        const val KEY_TRIPS = "journal_entries"
        const val KEY_PLACES = "saved_places"
        val PLACE_FIELDS = setOf(
            "id", "name", "note", "createdAt", "category", "latitude", "longitude",
            "photoFileNames", "isFavorite", "isPrivate"
        )
    }
}

enum class TripKind(val label: String) {
    FISHING("Рыбалка"), HUNTING("Охота")
}

data class TripEntry(val id: String, val title: String, val kind: TripKind, val createdAt: Long)
