package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.map.FieldPlusCode
import java.util.Locale

@Composable
internal fun FieldPlusCodePanel() {
    val clipboard = LocalClipboardManager.current
    var latitude by remember { mutableStateOf("") }
    var longitude by remember { mutableStateOf("") }
    var inputCode by remember { mutableStateOf("") }
    Text("Координаты → полный Plus Code", style = MaterialTheme.typography.titleSmall)
    FieldCoordinateInput(latitude, { latitude = it }, "Широта, десятичные градусы")
    FieldCoordinateInput(longitude, { longitude = it }, "Долгота, десятичные градусы")
    val p = (CoordinateValidator.parse(latitude, longitude) as? CoordinateInputResult.Valid)?.coordinates
    val code = p?.let { FieldPlusCode.encode(it.latitude, it.longitude) }
    if (code != null) {
        Text(code, style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(code)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Копировать код") }
    } else Text("Введите корректные координаты.")
    HorizontalDivider()
    Text("Полный Plus Code → область", style = MaterialTheme.typography.titleSmall)
    OutlinedTextField(inputCode, { inputCode = it.take(32) }, label = { Text("Полный код, например 8FVC2222+22") },
        singleLine = true, modifier = Modifier.fillMaxWidth())
    val area = FieldPlusCode.decode(inputCode)
    if (area != null) {
        val center = String.format(Locale.ROOT, "%.7f, %.7f", area.centerLatitude, area.centerLongitude)
        val southWest = String.format(Locale.ROOT, "%.7f, %.7f", area.southLatitude, area.westLongitude)
        val northEast = String.format(Locale.ROOT, "%.7f, %.7f", area.northLatitude, area.eastLongitude)
        Text("Центр области: $center")
        Text("Юго-западная граница: $southWest")
        Text("Северо-восточная граница: $northEast")
        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(center)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Копировать центр области") }
    } else if (inputCode.isNotBlank()) Text("Нужен корректный полный код с 8 символами перед + и 2–7 после +. Сокращённые и укрупнённые коды не принимаются.")
    Text("Код обозначает область, а не точное положение. Долгота +180° кодируется как −180°. Для вызова помощи сообщайте также исходные координаты и их точность. Расчёт локальный; данные не отправляются.", style = MaterialTheme.typography.bodySmall)
    Text("Open Location Code · Google Inc. · Apache 2.0", style = MaterialTheme.typography.labelSmall)
}
