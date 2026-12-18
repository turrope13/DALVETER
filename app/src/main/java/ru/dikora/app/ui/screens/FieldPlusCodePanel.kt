package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.map.FIELD_PLUS_CODE_LIMIT
import ru.dikora.app.data.map.FieldPlusCode
import ru.dikora.app.data.map.PlusCoordinateIssue
import ru.dikora.app.data.map.boundedFieldPlusCode
import ru.dikora.app.data.map.fieldPlusCoordinates
import java.util.Locale

@Composable
internal fun FieldPlusCodePanel() {
    val clipboard = LocalClipboardManager.current
    var latitude by remember { mutableStateOf("") }
    var longitude by remember { mutableStateOf("") }
    var inputCode by remember { mutableStateOf("") }
    Text("Координаты → полный Plus Code", style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() })
    val fields = fieldPlusCoordinates(latitude, longitude)
    PlusRecoveryField(latitude, { latitude = CoordinateValidator.boundedEditorInput(it) },
        "Широта, десятичные градусы", fields.latitudeIssue?.fieldMessage())
    PlusRecoveryField(longitude, { longitude = CoordinateValidator.boundedEditorInput(it) },
        "Долгота, десятичные градусы", fields.longitudeIssue?.fieldMessage())
    val code = fields.coordinates?.let { FieldPlusCode.encode(it.latitude, it.longitude) }
    if (code != null) {
        Text(code, style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(code)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Копировать код") }
    }
    HorizontalDivider()
    Text("Полный Plus Code → область", style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() })
    val area = FieldPlusCode.decode(inputCode)
    val decodeError = when {
        inputCode.length > FIELD_PLUS_CODE_LIMIT -> "Запись слишком длинная. Вставь только сам код, без другого текста."
        inputCode.isNotBlank() && area == null -> "Введи полный код: 8 символов перед + и 2–7 после."
        else -> null
    }
    PlusRecoveryField(inputCode, { inputCode = boundedFieldPlusCode(it) }, "Полный Plus Code", decodeError,
        hint = "Например, 8FVC2222+22. Сокращённые и укрупнённые коды не принимаются.")
    if (decodeError != null) {
        TextButton(onClick = { inputCode = "" }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Очистить только код")
        }
    }
    if (area != null) {
        val center = String.format(Locale.ROOT, "%.7f, %.7f", area.centerLatitude, area.centerLongitude)
        val southWest = String.format(Locale.ROOT, "%.7f, %.7f", area.southLatitude, area.westLongitude)
        val northEast = String.format(Locale.ROOT, "%.7f, %.7f", area.northLatitude, area.eastLongitude)
        Text("Центр области: $center")
        Text("Юго-западная граница: $southWest")
        Text("Северо-восточная граница: $northEast")
        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(center)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Копировать центр области") }
    }
    Text("Код обозначает область, а не точное положение. Долгота +180° кодируется как −180°. Для вызова помощи сообщайте также исходные координаты и их точность. Расчёт локальный; данные не отправляются.", style = MaterialTheme.typography.bodySmall)
    Text("Open Location Code · Google Inc. · Apache 2.0", style = MaterialTheme.typography.labelSmall)
}

private fun PlusCoordinateIssue.fieldMessage(): String = when (this) {
    PlusCoordinateIssue.LATITUDE_REQUIRED -> "Укажи широту."
    PlusCoordinateIssue.LONGITUDE_REQUIRED -> "Укажи долготу."
    PlusCoordinateIssue.LATITUDE_INVALID -> "Широта: число от −90 до 90. Подходят точка и запятая."
    PlusCoordinateIssue.LONGITUDE_INVALID -> "Долгота: число от −180 до 180. Подходят точка и запятая."
}

@Composable
private fun PlusRecoveryField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    fieldError: String?,
    hint: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = if (fieldError == null && hint == null) null else ({
            Text(fieldError ?: hint.orEmpty())
        }),
        isError = fieldError != null,
        singleLine = true,
        modifier = Modifier.fillMaxWidth().semantics { if (fieldError != null) error(fieldError) },
    )
}
