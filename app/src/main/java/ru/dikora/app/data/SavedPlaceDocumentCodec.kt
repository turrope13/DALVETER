package ru.dikora.app.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import ru.dikora.app.data.backup.guardBackupJson

/** Saved-place JSON validation only; the storage owner retains its lock and admission. */
internal object SavedPlaceDocumentCodec {
    val PLACE_FIELDS = setOf(
        "id", "name", "note", "createdAt", "category", "latitude", "longitude",
        "photoFileNames", "isFavorite", "isPrivate"
    )

    fun encode(updated: List<PlaceEntry>): String {
        require(updated.all { place -> place.photoFileNames.all(::isSafeLocalPhotoName) }) {
            "Имя файла фотографии недопустимо."
        }
        validatePlaceIds(updated)
        val document = JSONArray().apply { updated.forEach { put(it.toJson()) } }.toString()
        require(decode(document, forMutation = true) == updated) {
            "Новые данные мест не проходят проверку формата."
        }
        return document
    }

    fun decode(raw: String, forMutation: Boolean): List<PlaceEntry> {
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

}
