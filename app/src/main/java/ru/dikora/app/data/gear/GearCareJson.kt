package ru.dikora.app.data.gear

import org.json.JSONObject

internal fun readGearCare(row: JSONObject): GearCare {
    fun optional(key: String): Any? = if (!row.has(key) || row.isNull(key)) null else row.get(key)
    return GearCare.fromStored(optional("unitGrams"), optional("expiresOn"), optional("serviceOn"))
}
