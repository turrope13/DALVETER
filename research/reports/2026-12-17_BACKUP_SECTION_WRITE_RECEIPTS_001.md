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
- [RED #49923409395](https://github.com/turrope13/DALVETER/actions/runs/49923409395): 4 PASS и 2 ожидаемых FAIL. Обе матрицы показали ложный SUCCESS, ненулевые счётчики всех шести и изменения четырёх MAP/KNOWLEDGE sidecars при неподтверждённой записи.
- [GREEN #49923517683](https://github.com/turrope13/DALVETER/actions/runs/49923517683) на `87dd3f5086040ddf9aae8a909bc12769615603eb`: 6/6 PASS для двух матриц, обоих public gate modes и двух внутренних multi-store success. [Cumulative GREEN #49924323185](https://github.com/turrope13/DALVETER/actions/runs/49924323185): **10 PASS, 0 FAIL, 0 SKIP** на `aed5f65f0910c116c71eebc35ae8492c40f74df6`, те же app/test blobs и повтор #86/#89. Целевой Android JVM/Robolectric, APK/AAB отсутствуют, устройство/публикация NOT_RUN; никаких обращений к сетевым сервисам. Последующий коммит содержит только этот отчёт.
