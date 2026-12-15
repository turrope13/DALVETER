package ru.dikora.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.armory.*
import java.io.ByteArrayOutputStream
import java.io.InputStream

private fun readArmoryBackup(input: InputStream): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(512)
    while (true) {
        val requested = minOf(buffer.size, ArmoryBackup.MAX_BYTES - out.size() + 1)
        val n = input.read(buffer, 0, requested)
        if (n == -1) return out.toByteArray()
        require(n in 1..requested && out.size() + n <= ArmoryBackup.MAX_BYTES)
        out.write(buffer,0,n)
    }
}

private data class ArmoryImportPlan(val revision: String?, val merge: ArmoryMerge)

@Composable
internal fun ArmoryBackupPanel() {
    val context = LocalContext.current
    val store = remember(context) { AndroidArmoryDocuments(context) }
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var repeatPassword by remember { mutableStateOf("") }
    var source by remember { mutableStateOf<ByteArray?>(null) }
    var pendingExport by remember { mutableStateOf<ByteArray?>(null) }
    var plan by remember { mutableStateOf<ArmoryImportPlan?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun clearPassword() { password = ""; repeatPassword = "" }
    val privacy = rememberArmoryPrivacy {
        clearPassword()
        plan = null
        // Only encrypted source and pending export may survive a system picker.
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val bytes = pendingExport
        pendingExport = null
        if (uri != null && bytes != null) {
            busy = true; message = null
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val resolver = context.contentResolver
                        val out = resolver.openOutputStream(uri,"wt") ?: error("Файл недоступен")
                        out.use { it.write(bytes); it.flush() }
                        val observed = resolver.openInputStream(uri)?.use(::readArmoryBackup) ?: error("Контрольное чтение недоступно")
                        check(observed.contentEquals(bytes))
                    }
                    message = "Копия записана и подтверждена контрольным чтением."
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "Запись копии не подтверждена. Не используйте этот файл для восстановления." }
                finally { busy = false }
            }
        }
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !busy) {
            busy = true; source = null; plan = null; message = null; clearPassword()
            scope.launch {
                try {
                    source = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use(::readArmoryBackup) ?: error("Файл недоступен")
                    }
                    message = "Файл прочитан. Введите пароль для проверки."
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "Не удалось прочитать файл допустимого размера." }
                finally { busy = false }
            }
        }
    }
    val access = rememberArmoryAccess(privacy) { clearPassword(); plan = null }
    val locked = busy || pendingExport != null
    if (!access.authorized()) {
        Text("Переносимая копия: личные данные скрыты.")
        return
    }
    Text("ARMORY · переносимая копия", style = MaterialTheme.typography.titleLarge)
    Text("Копия содержит только типы документов и даты. Защищена паролем, не зависит от ключа этого телефона. Храните пароль отдельно; восстановить забытый пароль невозможно.")
    if (source == null && plan == null) {
        OutlinedTextField(password, { password = it.take(128) }, label = { Text("Пароль новой копии") },
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true, enabled = !locked, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(repeatPassword, { repeatPassword = it.take(128) }, label = { Text("Повторите пароль") },
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true, enabled = !locked, modifier = Modifier.fillMaxWidth())
        val valid = password.length in 12..128 && password.all { it in ' '..'~' } && password.any { it != ' ' } && password == repeatPassword
        Button(onClick = {
            if (!access.authorized()) return@Button
            val ticket = privacy.ticket() ?: return@Button
            val secret = password.toCharArray()
            clearPassword(); busy = true; message = null
            scope.launch {
                try {
                    val encrypted = withContext(Dispatchers.IO) {
                        ArmoryBackup.seal(store.load().records,secret)
                    }
                    if (access.authorized() && privacy.accepts(ticket)) {
                        pendingExport = encrypted
                        exportPicker.launch("DALVETER-documents.dvb")
                    } else message = "Подготовка копии прервана уходом в фон. Повторите операцию."
                } catch (e: CancellationException) { pendingExport = null; throw e }
                catch (_: Exception) { pendingExport = null; message = "Не удалось подготовить копию. Список не изменён." }
                finally { secret.fill('\u0000'); busy = false }
            }
        }, enabled = !locked && valid, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Создать зашифрованную копию") }
        Text("Пароль: 12–128 печатных латинских символов, цифр, пробелов или знаков. Лучше длинный случайный пароль из менеджера паролей.", style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        OutlinedButton(onClick = { if (access.authorized()) importPicker.launch("*/*") }, enabled = !locked,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Выбрать резервную копию") }
    }
    source?.let { bytes ->
        OutlinedTextField(password, { password = it.take(128) }, label = { Text("Пароль копии") },
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true, enabled = !locked, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            if (!access.authorized()) return@Button
            val ticket = privacy.ticket() ?: return@Button
            val secret = password.toCharArray()
            clearPassword(); busy = true; message = null
            scope.launch {
                try {
                    val prepared = withContext(Dispatchers.IO) {
                        val incoming = ArmoryBackup.open(bytes,secret)
                        val current = store.load()
                        ArmoryImportPlan(current.revision,mergeArmoryBackup(current.records,incoming))
                    }
                    if (access.authorized() && privacy.accepts(ticket)) {
                        plan = prepared
                        source = null
                    } else message = "План скрыт после ухода в фон. Введите пароль заново."
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "Проверка не пройдена: пароль, формат, конфликт записей или недоступный список. Ничего не изменено." }
                finally { secret.fill('\u0000'); busy = false }
            }
        }, enabled = !locked && password.length in 12..128, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Проверить и показать план импорта") }
        OutlinedButton(onClick = { source = null; clearPassword(); message = null }, enabled = !locked,
            modifier = Modifier.fillMaxWidth()) { Text("Отмена") }
    }
    plan?.let { preview ->
        Text("Новых записей: ${preview.merge.added} · совпадающих: ${preview.merge.unchanged}")
        Text("Существующие записи не удаляются. Конфликтующие версии не объединяются автоматически.")
        Button(onClick = {
            if (!access.authorized() || privacy.ticket() == null) return@Button
            busy = true; message = null
            scope.launch {
                try {
                    if (preview.merge.added > 0) withContext(Dispatchers.IO) {
                        store.save(preview.merge.records,preview.revision)
                    }
                    message = if (preview.merge.added == 0) "Новых записей нет. Изменения не вносились." else "Объединение записей подтверждено."
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "Запись не подтверждена. Проверьте текущий список и повторите импорт." }
                finally { plan = null; busy = false }
            }
        }, enabled = !locked, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Подтвердить добавление записей") }
        OutlinedButton(onClick = { plan = null; message = null }, enabled = !locked, modifier = Modifier.fillMaxWidth()) { Text("Отменить импорт") }
    }
    message?.let { Text(it) }
    if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    Text("Файл выбираете вы. Система выбора может предлагать внешние хранилища. DALVETER не отправляет копию автоматически. Пароль не записывается в настройки. При уходе в фон пароль и план импорта скрываются, незавершённое расшифрование не показывается после возврата. Системная защита от снимков запрашивается для окна DALVETER, не для внешнего выбора файлов. После выбора файла необходимо снова подтвердить системный PIN, пароль или графический ключ. Биометрическая проверка пока не добавлена.", style = MaterialTheme.typography.bodySmall)
}
