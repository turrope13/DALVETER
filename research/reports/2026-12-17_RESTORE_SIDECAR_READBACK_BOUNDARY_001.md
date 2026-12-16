# DALVETER — граница подтверждения зависимых документов восстановления

- Основа: финальный [#101](https://github.com/turrope13/DALVETER/pull/101) `1f5df34f092689b7ee85980b841406f04a53ca06`, исходный проверенный SHA `86738137c0c48b1a72d89a4f1a99ef587b990084`. Ветка `validation/dot-restore-sidecar-readback-boundary-20261217`.
- **Полная связка с production coordinator остаётся BLOCKED.** Не добавляем адаптер, который выдавал бы обычное совпадение загруженных prefs за подтверждение зависимой записи. Production исходники, writer, публичный restore, startup gate, схемы и реальные записи не меняются.

## Карта существующих контрактов

| Логический документ | Текущий канонический владелец | Почему недостаточно для привязки восстановления |
|---|---|---|
| GEAR primary / PLANNER primary | `SharedPreferencesGearStorage`, `SharedPreferencesPlannerStorage` и typed Updated, #101 | Уже есть strict logical readback той же store instance. Этот результат не охватывает зависимые записи и не доказывает durable readback после restart. |
| GEAR / PLANNER favorites | `GearFavoriteStore` / `PlannerFavoriteStore`, общий `FavoriteIdStore`: уникальные ID, сортированный JSON, commit и сверка | Обычный setter подтверждает только своё изменение; `load()` может видеть новое значение в памяти после commit=false. Dormant `applyPayload` обходит этот setter через прямой `commitRestoreSetting`, не выдаёт same-operation/role receipt. |
| GEAR maintenance | `GearMaintenanceStore`: события, валидация timestamps и readback при добавлении | `Result<GearMaintenanceEntry>` описывает append, не весь checkpoint. Отсутствующий raw документ читается как empty. |
| PLANNER gear prep | `PlannerGearPreparationStore`: ключ по planId и gearItemId, канонический раздел flags | `setState` подтверждает только свой вызов. Отсутствующий документ читается как empty map; полный restore writer и receipt роли отсутствуют. |
| PLANNER trip links | `PlannerTripLinksStore`, schema-v1, нормализованные связи, `Saved` при локальном изменении | Связи с планами требуют stable plans межмодульного guard, связанный идентификатор выходит за границы этих двух primary-документов. Нет общего считывания durable evidence для restore. |

`RestoreLiveReadbackVerifier` умышленно доказывает только идентичность наблюдавшихся потоков с закреплённым manifest при lease/current-role guard. Даже точные байты нельзя считать квитанцией записи: в синтетической модели два реальных favorite setters возвращают ошибку при commit=false, но их reader видит только обновлённый in-memory кэш. Этот точный sidecar readback вместе с обоими реальными primary receipts совпадает с pinned manifest. Контрольные prefs остаются прежними. Это тест границы существующего matcher, не утверждение о реальном восстановлении и не новый production serializer.

Соответствие UUID и фазы проверено до вызова любой readback source: запись стала ROLLING_BACK или переключилась на другой UUID; у другого UUID отсутствует reference; запись со старым UUID скопирована под новый ключ. Логические источники при всех отказах не открываются. Все файлы для теста создаются только как синтетические fixtures; в фазе verification edits в prefs запрещены.

## Минимальный порядок последующей интеграции

1. Начать с пары favorites и переиспользовать общий строгий codec: один scoped canonical input и независимое подтверждение **полного документа**, не реконструкция из `load()` и не поштучный обход public setters. Следующий writer не должен считать равенство readback заменой успешного commit.
2. Точно определить полный набор имён и жестко отличать отсутствующий документ от явного пустого. Для maintenance, prep и trip-links использовать их собственные нормализаторы, readback/failure rules и проверить все ссылки относительно того же pinned primary snapshot. Не пропускать неподдерживаемый sidecar из manifest.
3. Привязать успешные квитанции и readback к текущим UUID, checkpoint role и единому подтверждённому lease, без повторного воспроизведения при отмене. Нужен read-only observer, который не запускает AtomicFile/SharedPreferences reconciliation при проверке; disk/restart proof остаётся отдельной задачей.
4. Повторить synthetic failure matrix и позже изолированную проверку рестарта для пяти sidecars + primary. Только после доказательства корректных adapters/leases/readback обсуждать следующий шаг для public gate. До этого он обязательно закрыт.

[Целевой GitHub Actions #49930644057](https://github.com/turrope13/DALVETER/actions/runs/49930644057): **19 PASS, 0 FAIL, 0 SKIP** на `7a011662032c4c73db51d11119f241ed383d14f7`. Две новые boundary scenarios, 7 primary, 8 matcher и оба public fail-closed регресса. Сухой граф и отсутствие APK/AAB подтверждены. Следующий commit меняет только отчёт. Устройство и публикация: NOT_RUN.
