package ru.dikora.app.data.backup

import org.json.JSONArray
import org.json.JSONObject

/** Reject fields that typed reconstruction would silently discard. Missing optional fields are allowed. */
internal fun requireSameObjectShape(original: JSONObject, canonical: JSONObject) {
    for (key in original.keys()) {
        require(canonical.has(key)) { "Неизвестное поле локального документа. Запись заблокирована." }
        requireSameNestedShape(original.opt(key), canonical.opt(key))
    }
}

private fun requireSameNestedShape(original: Any?, canonical: Any?) {
    when (original) {
        is JSONObject -> {
            require(canonical is JSONObject)
            requireSameObjectShape(original, canonical)
        }
        is JSONArray -> {
            require(canonical is JSONArray && original.length() == canonical.length())
            for (index in 0 until original.length()) {
                requireSameNestedShape(original.opt(index), canonical.opt(index))
            }
        }
        else -> require(canonical !is JSONObject && canonical !is JSONArray) {
            "Структура локального документа не соответствует схеме."
        }
    }
}
