package ru.dikora.app.data.planner

import org.json.JSONObject
import org.json.JSONException
import java.math.BigDecimal

internal fun TripResourceProfile.toResourceJson(): JSONObject = JSONObject()
    .put("participants", participants).put("reservePercent", reservePercent)
    .put("waterRate", waterRate?.toPlainString() ?: JSONObject.NULL)
    .put("foodRate", foodRate?.toPlainString() ?: JSONObject.NULL)
    .put("costRate", costRate?.toPlainString() ?: JSONObject.NULL)
    .put("waterStock", waterStock?.toPlainString() ?: JSONObject.NULL)
    .put("foodStock", foodStock?.toPlainString() ?: JSONObject.NULL)
    .put("budgetStock", budgetStock?.toPlainString() ?: JSONObject.NULL)
    .put("fixedCost", fixedCost?.toPlainString() ?: JSONObject.NULL)

internal fun JSONObject.readResourceProfile(): TripResourceProfile? {
    if (!has("resourceProfile") || isNull("resourceProfile")) return null
    val obj = optJSONObject("resourceProfile") ?: throw JSONException("Неверный формат ресурсов поездки.")
    fun integer(key: String): Int = ru.dikora.app.data.core.StoredNumbers.exactLong(obj.opt(key))
        ?.takeIf { it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() }?.toInt()
        ?: throw JSONException("Неверное поле ресурсов $key.")
    fun decimal(key: String): BigDecimal? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val raw = obj.opt(key) as? String ?: throw JSONException("Неверное поле ресурсов $key.")
        return parseExpeditionRate(raw) ?: throw JSONException("Неверное поле ресурсов $key.")
    }
    return TripResourceProfile(integer("participants"), decimal("waterRate"), decimal("foodRate"),
        decimal("costRate"), integer("reservePercent"), decimal("waterStock"), decimal("foodStock"),
        decimal("budgetStock"), decimal("fixedCost")).takeIf { it.isValid() }
        ?: throw JSONException("Ресурсы поездки вне допустимого диапазона.")
}
