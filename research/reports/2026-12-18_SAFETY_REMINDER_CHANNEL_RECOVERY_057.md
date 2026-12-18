# Безопасность: восстановление отключённого канала напоминаний

[Черновик #386](https://github.com/turrope13/DALVETER/pull/386), база №057 `e7f3cd67038ec1ec747cef61b79a2c435560d54c`, проверенный исходник `8d6075d97109b25820bc02dfab8d61ff2dad0eed`.

Если разрешение и общие уведомления включены, но канал «Контроль возвращения» отключён, ссылка ведёт к настройкам этого канала. При общем запрете остаются настройки приложения; если Android не может открыть страницу канала, вызываются настройки приложения. Статус доставки, сроки, разрешения и планировщик не меняются.

- [RED 50207364985](https://github.com/turrope13/DALVETER/actions/runs/50207364985): 1 ожидаемый FAIL — маршрут в настройки приложения вместо Safety-канала; 2 контроля PASS.
- [GREEN 50207999843](https://github.com/turrope13/DALVETER/actions/runs/50207999843) job 154845186927: 3/3 Robolectric API34, настоящий Android API под Robolectric и синтетический канал. Проверены Intent и приоритет системного разрешения/запрета всего приложения. Реальные настройки не открывались; OEM fallback при ActivityNotFound, Android-устройство, напоминания, полный CI на доноре и RuStore — NOT_RUN. Граф Gradle и отсутствие APK/AAB — PASS.
- Переносить SafetyReminderScheduler.kt blob `a27f4de9a8cda7d1e0d211c9093d953aa0e141d5`, точечный SafetyScreen.kt diff (blob `1c229b70bd99f9136ca4ba74603e4a8ecaaf7f17`) и SafetyChannelSettingsTest.kt blob `8cacc7d37e66145c8e7f45255bda9e82aaaec581`; не workflow донора. Откат — отменить оба product diff и тест; миграций нет.
