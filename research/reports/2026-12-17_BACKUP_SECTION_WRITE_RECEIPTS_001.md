# DALVETER — подтверждение записи шести секций внутреннего импорта

- Точная основа: рабочий код #89 `403ee67ec7569ce4f5ea0ec5735240da7ad9e702`, родитель `220382f249cb54275366aa3d7cc8157922bb1022` только дополняет отчёт. Ветка `development/dot-backup-section-write-receipts-20261217`.
- Только неактивный `BackupArchive.applyPayload`. Нет вызова writer из приложения, изменений startup/public restore gates, отключения проверки целостности, новой схемы, живых данных или обещания транзакционного отката.

| Секция | Подтверждающий результат и счётчик |
|---|---|
| MAP | `PlaceUpdateResult.Updated` → места; Rejected / WriteFailed → warning, прежний viewport сохранён. |
| WEATHER | `WeatherWriteResult.Updated` → места и наблюдения; Failure оставляет оба счётчика нулевыми. |
| SAFETY | `SafetyWriteResult.Success` → планы и контакты; Failure оставляет оба счётчика нулевыми. |
| COMMUNITY | `CommunityWriteResult.Saved` → черновики; Failure не учитывается как запись. |
| INTELLIGENCE | `AiWriteResult.Saved` → диалоги; Failure не учитывается как запись. |
| KNOWLEDGE | `KnowledgeWriteResult.Updated` → личные записи; Failure не перезаписывает коллекции, историю поиска и масштаб текста. |
| GEAR, PLANNER | Уже исправлены #86/#89; их проверки повторены вместе со сводной матрицей. |
| JOURNAL, SETTINGS, RELATIONSHIPS | Не оставшиеся typed consumers: Room транзакция, CONFIRMED setters и прямые commits с уже существующим предупреждением, соответственно. Не изменены. Медиа также не входит в эту правку. |

Каждый подтверждённый store использует прежнюю трактовку числа импортированных строк. При отказе/неподтверждённом commit счётчик соответствующего модуля не увеличивается; существующая секционная обработка помечает общий результат PARTIAL. Остальные независимые секции могут пройти, и мы не утверждаем, что уже состоявшаяся запись автоматически откатывается. Разнородные sealed типы обработаны явно, без общего unchecked cast или нового catch.

## Верификация

- RED: `a709ae630a921dcc993a73a48bee17be3caed11c`. Две матрицы, в каждой шесть реальных store адаптеров с уникальным namespace Android preferences и существующим all-modules fixture: запрет writers через эксклюзивный тестовый lease; commit=false только у шести primary stores с проверкой ровно одного вызова commit у каждого. Сверяются статус, оба составных счётчика, точное предупреждение по модулю и сохранение MAP/KNOWLEDGE sidecars. Медиапуть не запускается.
- GREEN: PENDING; обе матрицы, прежние public gate modes и оба внутренних multi-store success, плюс существующие #86/#89 тесты. Целевой Android JVM/Robolectric без APK/AAB, проверок устройства и публикации; сетевые сервисы не используются.
