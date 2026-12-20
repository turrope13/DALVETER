package ru.dikora.app.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates
import java.util.Locale

internal data class BundledPlace(val id: String, val name: String, val area: String, val coordinates: PlaceCoordinates)

@Composable
internal fun BundledPlaceSearchPanel(onDismiss: () -> Unit, onSelect: (BundledPlace) -> Unit) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var places by remember { mutableStateOf<List<BundledPlace>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        try {
            places = withContext(Dispatchers.IO) {
                val json = context.assets.open("map/russia-places-ne51.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                check(json.length <= 70_000)
                val entries = JSONObject(json).getJSONArray("places")
                check(entries.length() == 585)
                val seen = hashSetOf<String>()
                List(entries.length()) { index ->
                    val entry = entries.getJSONObject(index)
                    val id = entry.getString("id")
                    val name = entry.getString("name")
                    val lat = entry.getDouble("lat")
                    val lon = entry.getDouble("lon")
                    check(seen.add(id) && name.isNotBlank() && CoordinateValidator.isValid(lat, lon))
                    BundledPlace(id, name, entry.optString("admin1"), PlaceCoordinates(lat, lon))
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        }
    }
    fun normalize(s: String) = s.trim().lowercase(Locale.ROOT).replace('ё', 'е')
    val found = remember(query, places) {
        val needle = normalize(query)
        if (needle.length < 2) emptyList()
        else places.orEmpty().asSequence().filter { normalize(it.name).contains(needle) }
            .sortedWith(compareByDescending<BundledPlace> { normalize(it.name).startsWith(needle) }.thenBy { it.name })
            .take(6).toList()
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(query, { query = it.take(80) }, label = { Text("Название населённого пункта") },
            singleLine = true, modifier = Modifier.fillMaxWidth().testTag("bundled-place-query"))
        when {
            failed -> Text("Офлайн-справочник недоступен.")
            places == null -> Text("Открываем офлайн-справочник…")
            normalize(query).length < 2 -> Text("Введите не менее двух букв.")
            found.isEmpty() -> Text("В офлайн-справочнике не найдено.")
            else -> found.forEach { place ->
                TextButton(onClick = { onSelect(place) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(place.name)
                        Text(String.format(Locale.ROOT, "%.2f°, %.2f°", place.coordinates.latitude,
                            place.coordinates.longitude), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Text("Выборка Natural Earth", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = onDismiss) { Text("Скрыть поиск") }
    }
}
