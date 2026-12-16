# HISTORICAL-BACKUP-DEVICE-PROOF-001

Отдельная экспериментальная ветка `validation/dot-historical-device-backup-20261216`, поверх [PR #61](https://github.com/turrope13/DALVETER/pull/61). Предыдущий writer `95667cb491c442c63eb80c8b43929243922cf3d4`, кандидат `776e8aa2e8705a0a8f96d5649a819f7d1f959e30`. Production-файлы неизменны; overlay тестового класса и AndroidJUnitRunner создаётся только в двух одноразовых checkout CI. Устанавливаются debug APK исключительно на чистый временный Android 35, APK в артефакты не помещаются.

[Прогон](https://github.com/turrope13/DALVETER/actions/runs/49896442699), SHA `50490b6e973ce0bcbf55b58e6ebb56702ed79d09`: KVM и Android 35 SDK PASS, сборка остановилась на `:app:compileDebugAndroidTestKotlin`. Уже существующий `ExportImageDeviceCodecTest` ссылается на отсутствующий в этом SDK `android.test.AndroidTestCase`. Установки, создание и проверка архива на устройстве не начались. [Повтор 49897762444](https://github.com/turrope13/DALVETER/actions/runs/49897762444) на `b6d17c91b8756c001f37d7317a01b2fc14a90a73`: в одноразовой сборке AndroidTest source set ограничен только адаптером архива; эмулятор стартует непосредственно перед проверкой. Production и существующий codec-тест не менялись. Сборка старого и нового debug APK и тестовых APK: PASS. Старт ADB: FAIL (первый `timeout 120 adb wait-for-device` истёк). Установки, экспорт и проверка на Android: NOT_RUN. Сценарий проверяет конкретный KVM/API и отсутствие ранее установленного DALVETER; старый production-писатель вызывается на Android через `writeTo(Uri)` и контрольное чтение файла, затем обе старые установки удаляются. Только архив и его TSV-контроль передаются новой debug-установке с byte-for-byte `cmp`. Новый production-reader через `validate(Uri)` проверяет метаданные, ID, SHA-256 архива/фото, и через `restore(Uri, mode)` оба отказа без изменения отдельного профиля Room/SharedPreferences/media.

Граница: на устройстве используется локальный `file:` URI, а не запуск системного SAF picker; UI не меняется и восстановление остаётся отключено. Отдельная проверка UI: положить уже доказанный ZIP в Downloads, открыть Профиль → «Резервное копирование» → «Проверить архив» через `OpenDocument`; сохранить UI XML/screenshot и доказать disabled у кнопки восстановления. UI не может дать два сценария применения, так как кнопка намеренно отключена. Реальные данные, выпуск, публикация и доказательство успешной транзакционной записи: NOT_RUN.

## Диагностика эмулятора и исправление изолированного workflow

- Из [артефакта 17045757575](https://github.com/turrope13/DALVETER/actions/runs/49897762444/artifacts/17045757575): `devices.txt` содержит только заголовок `List of devices attached`, а `emulator.log` фиксирует `Unknown AVD name [dalveter_backup_proof]` и отсутствие `dalveter_backup_proof.ini` по пути поиска AVD. `error: no emulator detected` возник уже в cleanup. Доказано, что эмулятор не нашёл AVD; точное местонахождение созданного ранее файла старым workflow не измерялось. Это не доказательство медленной загрузки, сбоя KVM или ошибки writer.
- В успешном контрольном [прогоне 49860618403](https://github.com/turrope13/DALVETER/actions/runs/49860618403) явный `ANDROID_AVD_HOME` размещён в `RUNNER_TEMP` и передаётся через `GITHUB_ENV`; эмулятор запускается по имени AVD, на KVM, с ограничениями CPU/RAM. Изолированная правка [ad577cb](https://github.com/turrope13/DALVETER/commit/ad577cb7bd92e24b3443064c314674cf3d35b893) применяет тот же подход и проверяет наличие ini и точного имени в `-list-avds` сразу после создания и перед запуском. Ожидание регистрации ADB сохраняет 120-секундный дедлайн, но преждевременно завершает шаг с локальным логом, если процесс уже вышел.
- [Повтор 49904636616](https://github.com/turrope13/DALVETER/actions/runs/49904636616): завершён с FAIL всего job; частичное доказательство и первый сбой ниже. Отдельный host run из PR #61 не заменяет проверку на Android.
- Откат: отменить только ad577cb в validation-ветке; production-файлы, схема, пользовательские данные и main не менялись.

## Итог повтора 49904636616 (Android 35)

Проверенный workflow SHA: `ad577cb7bd92e24b3443064c314674cf3d35b893`. Исторический writer: `95667cb491c442c63eb80c8b43929243922cf3d4`; кандидат reader: `776e8aa2e8705a0a8f96d5649a819f7d1f959e30`. [Журнал job 153800917696](https://github.com/turrope13/DALVETER/actions/runs/49904636616/job/153800917696), [артефакт 17050441075](https://github.com/turrope13/DALVETER/actions/runs/49904636616/artifacts/17050441075).

| Этап | Итог |
| --- | --- |
| KVM, обнаружение AVD, загрузка Android 35 и наличие устройства ADB | PASS: оба файла списка AVD содержат `dalveter_backup_proof`, `emulator-5554` имел статус `device`, проверки qemu/API в workflow пройдены; fingerprint Android 15 `AE3A.240806.043/12960925` |
| Временные сборки writer/reader, debug и androidTest | PASS |
| Установка старого APK и инструментального APK, старый production `writeTo(Uri)` и проверка writer | PASS, `exportWithHistoricalWriter`: 1/1; локальный `file:` URI, синтетические данные |
| Извлечение старого архива и независимая проверка артефакта | PASS: 7 751 байт, ZIP CRC без ошибок, manifest v2, ID/дата и SHA архива/фото совпали с `expected.tsv` |
| Удаление обоих старых пакетов, проверка отсутствия приложения, чистая установка новых пакетов | PASS |
| Подготовка private-каталога нового пакета | FAIL: `mkdir: 'files/historical-proof': No such file or directory` (21:14:18 UTC); после чистой установки и до первого запуска не создан родительский `files/` |
| Передача ZIP/TSV в новый профиль, byte-for-byte `cmp`, reader preview, оба защитных отказа, неизменность профиля | NOT_RUN |
| Системный SAF picker, успешное транзакционное восстановление, реальные данные, release, публикация | NOT_RUN |

SHA-256 старого `.dikora`: `3d3ec915858e7a4a7599a8c7aa5d53f4fb11c08284ebe2d9878de33b05c7a9e4`; SHA-256 синтетического фото: `cc248a06419beae832f7c5c1826a66b73884969a8988b9ec81ea1c016fa348c5`. Проверен SHA-256 контейнера артефакта: `9f077ba81327e9733017cf41a420f656ee0d6fabe79b978a1af377d6c2f348f4`. Артефакт не содержит APK или ключей. Независимая проверка ZIP не является проверкой candidate-reader.

Узкий следующий шаг: в изолированном workflow заменить вызов на `adb shell run-as "$DV_PACKAGE" mkdir -p files/historical-proof` и проверить наличие каталога; оставить обязательные `cmp`, AndroidJUnitRunner и оба отказа. Не менять production/test fixture/пины и не сливать validation-ветку в main. Новый запуск для этого отчёта не создавался.
