# GLOBAL MASTER · разбор Compose и независимая поставка Arena, 18 декабря 2026

## Интеграция №422

- Проверенная база: `e5873452e5af1d4a1c92e8f1c8bbde4d8eac320d`; 1675 PASS / 1 SKIP в [50248373824](https://github.com/turrope13/DALVETER/actions/runs/50248373824).
- Точный head `766f9755d2925067d640e1bd95a28e885efad0c0`: исходный [50259054698](https://github.com/turrope13/DALVETER/actions/runs/50259054698) FAIL. Host PASS; в Android job 155012838807: 1672 PASS, 9 FAIL, 1 SKIP; Lint без ошибок, 134 предупреждения и 30 информационных замечаний. AppNotIdleException: два PersonalTrackExportReceiptUiTest, два RouteGpsManualRetentionUiTest, три RouteManualRestorationUiTest, два SystemPermissionsPanelTest. Тайм-ауты идут примерно минутными интервалами. Сценарии экспорта доходят до чтения семантики или восстановления состояния; ещё семь тайм-аутов фиксируются при начальной настройке Compose. Причина не доказана. Не считаем это ни девятью продуктовыми дефектами, ни допустимой нестабильностью.
- Запущена [точная изоляция 50267350214](https://github.com/turrope13/DALVETER/actions/runs/50267350214), workflow-only commit `1f1a829b6b56d3bd394fc06e3663246415e6670b`; app, тесты и Gradle-файлы не изменены. Включены четыре затронутых класса и прежний DalveterLaunchTest. Результат ещё не подтверждён; зелёное подмножество не заменяет общее прохождение. Без эмулятора и упаковки.

## Arena №435

- [Draft PR №435](https://github.com/turrope13/DALVETER/pull/435) на `a7e3b1b752349e9bd659567d2e074d300f818458`. Независимо подтверждено по [50264922073](https://github.com/turrope13/DALVETER/actions/runs/50264922073): CONNECT 227 PASS; Android 1675 PASS / 1 SKIP; Lint 134 предупреждения, 30 информационных замечаний, без ошибок. База донорской поставки — `e5873452`, а не красный integration head.
- Продуктовая правка: одиночный CR на конце строки при EOF больше не проходит диагностику NMEA/JSON. CRLF и пустой CR покрыты регрессиями. Пересечений с четвёртой порцией нет. Только `ConnectProtocols.kt` и `ConnectChecks.kt` подготовлены в `00bb2850882417914ebc829739edc850359d09bc`, отдельный ref `checkpoint/dot-wave4-connect-staged-20261218`, родитель `01737c603bd5ddbe59b53d990f00b2c9518319a8`. Общий CI этой комбинации NOT_RUN. Не переносились workflow, checkpoint и сторонние изменения Arena. **Не публиковать на №422 до предшествующего проверенного gate; не переносить в main.**
- Arena предложена новая непересекающаяся задача GPX на отдельной ветке. Дот занимается диагностикой Compose; подтверждения запуска GPX от Arena пока нет.

Затраты 0 ₽; используются стандартные публичные GitHub runners. Work, Figma и DroidBridge не использовались. Главная ветка и релиз не менялись.
