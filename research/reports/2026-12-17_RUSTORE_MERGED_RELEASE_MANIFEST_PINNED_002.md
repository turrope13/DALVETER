# DALVETER — объединённый release-манифест без упаковки, exact #234

Проверенный продукт: `7ae682455374eea96d821dfdee1c0e069393ba19`, [#234](https://github.com/turrope13/DALVETER/pull/234). Отдельный изолированный [#240](https://github.com/turrope13/DALVETER/pull/240), единственный согласованный запуск [50033977441/job 154238686014](https://github.com/turrope13/DALVETER/actions/runs/50033977441/job/154238686014), exact workflow `9de87731d72a74677e3edf7b2d97140c77799adf`. Это не релиз и не решение RuStore. Прежние заблокированные [#237](https://github.com/turrope13/DALVETER/pull/237) оставлены как есть.

## Результат PASS

Раннер проверил разрешённый Android SDK и закреплённые NDK 26.3.11579264 и CMake 3.22.1; новая лицензия не принималась. Сухой граф ровно: `:app:preBuild`, `:app:preReleaseBuild`, `:app:generateReleaseResValues`, `:app:extractDeepLinksRelease`, `:app:processReleaseMainManifest`. Перехватчик Gradle при реальном запуске потребовал совпадение полного упорядоченного списка. Никаких задач компиляции native, упаковки, установки, подписания или эмулятора. Сработали обе проверки наличия бинарников/выходных каталогов: `PACKAGE_ABSENCE=PASS`; API Actions независимо показал 0 артефактов. Сырой XML не публиковался.

**Эффективный манифест release:** `ru.dikora.app`, minSdk 26, targetSdk 35; `android:allowBackup=false`, `android:usesCleartextTraffic=false`; атрибут `android:debuggable` отсутствует (нет явного `true`).

Десять запросов разрешений:

- `android.permission.ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`.
- `android.permission.BLUETOOTH` с `maxSdkVersion=30`, `BLUETOOTH_CONNECT`.
- `android.permission.FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`.
- `android.permission.INTERNET`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`.
- `ru.dikora.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` — добавился при слиянии (в исходном AndroidManifest.xml его запроса нет).

Запроса фоновой геолокации нет и в объединённом манифесте. Семь эффективных компонентов:

| Компонент | export | Примечание |
|---|---|---|
| `ru.dikora.app.MainActivity` | true | Стартовая Activity |
| `ru.dikora.app.ui.screens.ConnectBackgroundService` | false | dataSync |
| `ru.dikora.app.data.safety.SafetyReminderReceiver` | false | enabled=true |
| `ru.dikora.app.data.safety.SafetyBootReceiver` | false | enabled=true |
| `androidx.room.MultiInstanceInvalidationService` | false | Добавлен зависимостью |
| `androidx.startup.InitializationProvider` | false | Добавлен зависимостью |
| `androidx.profileinstaller.ProfileInstallReceiver` | true | enabled=true, добавлен зависимостью |

Санитизированный вывод намеренно не раскрыл защитное разрешение компонентов и метаданные; по одному `exported=true` нельзя утверждать возможность внешнего вызова. Этот результат можно использовать как вход для декларации, но не как подтверждение модерации или фактических сетевых потоков/поведения Android. [Официальная декларация RuStore](https://www.rustore.ru/help/developers/publishing-and-verifying-apps/app-publication/new-version-app/declare-app-permissions/how-to-declare-permissions).

Проверка данных/обновления на устройстве, подпись APK/AAB, Android runtime, права и карточка магазина, модерация и публикация **NOT_RUN**. Других прогонов не запускалось. Эта проверочная ветка не для переноса в основную.
