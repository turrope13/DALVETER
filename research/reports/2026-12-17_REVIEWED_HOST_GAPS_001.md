# DALVETER: узкая проверка пробелов хост-автоматики

Точный #127 product SHA `cdb7cfd14948415072df0b90f31bbd124270b80b`, GitHub docs head при подготовке `93da06759b29aed4212c2a1a7ed8726c10c64378`. `check-all.sh` содержит 117 вызовов/групп (115 путей команд и 2 unittest discovery). Текущий field host напрямую дублирует только семь: map-field, navigation, connect, safety-reminder-reconciler, cycle-044, cycle-093, cycle-094. Косвенное покрытие этими группами и Android JVM тестами не выводится из списка; число 110 не означает непроверенные функции или тесты.

## Один точный source-only прогон

[GitHub Actions #49940427284](https://github.com/turrope13/DALVETER/actions/runs/49940427284/job/153926719196), standard ubuntu-24.04, detached #127, только явно просмотренные обёртки/тесты; временный workflow `3c6178e5ed8f85545b862e9770bb61f4d07172ae` не входит в PR. 11/11 PASS:

- `check-trip-map.sh`
- `check-journal-calendar.sh`
- `check-journal-activity-comparison.sh`
- `check-knowledge-typo-distance.sh`
- `check-knowledge-overview.sh`
- `check-route-area.sh`
- `check-route-tile-estimate.sh`
- `check-field-budget.sh`
- `check-fuel-range.sh`
- `check-personal-track.sh`
- `check-plus-code.sh`

Отдельные подтверждённые результаты: 14 календарных сценариев/5000 записей/4 зоны; 15 сравнения активности; 39 Knowledge Discovery; 12 Knowledge Overview/5000 строк; 26 площадь; 16 оценка тайлов без сервера; 55 бюджет; 11 запас хода/5000 генераций; 17 трек; 30175 low-level Plus Code assertions (не суммировались с высокоуровневыми тестами). Knowledge discovery отдельно повторно не запускался: его уже вызывает typo-distance. MET, weather cache, Unified011/012, dispatch из параллельной дорожки не запускались. Другие ветки, полное check-all, Android/Gradle/устройство/пакеты/публикация **NOT_RUN**.

## Проверенный дефект compile inventory, не приложения

`check-unified-013.sh` содержит RestoreSnapshotStore без новых зависимостей: исходный точный список компиляции дал `RestoreSnapshotStore.kt:121:9: unresolved reference 'compareRestoreReadback'`. Этот же wrapper blob `ef8d692820fe652aac2a98c979ef1677e48b4b63`, Store blob `1ae40b99cd8457755848cc3372a79347802127c3` и verifier `e23cdc447c36998090e1113fe80f75b901a8a5e6` совпадают с #119 `8b801bff`; это старый пробел сборки хост-пробы, а не регрессия #127. Исправленный точный список включает production RestoreLiveReadbackVerifier, RestoreOperationJournal, RestoreJournalPhase, RestoreTransactionProtocol и локальный fail-closed compile-only stub класса AtomicFile; скомпилировался без ошибок в том же прогоне. Stub не эмулирует чтение/запись и всегда останавливается при обращении. Поправлен только хост-скрипт; добавлен явный `--compile-only` для безопасной проверки. Обычный исторический путь java оставлен неизменным, но в этом этапе не исполнялся: symlink/rollback и другие сценарии Unified013 **NOT_RUN**, только компиляция. Ни один production файл, account setting, #127/#134/main, APK/AAB, токен, размещение либо пользовательская запись не затронуты.
