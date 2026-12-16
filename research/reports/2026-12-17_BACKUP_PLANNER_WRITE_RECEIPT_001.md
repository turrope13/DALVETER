# DALVETER — подтверждение записи PLANNER при внутреннем применении архива

- Основа: [#86](https://github.com/turrope13/DALVETER/pull/86), проверенный код `8fa600511c788ec77dde218a93936277800502b4`, его docs-only head `47b46a875c0e668b4f87777b259acd14047bd063`. Ветка `development/dot-backup-planner-write-receipt-20261217`.
- Scope: неактивный `BackupArchive.applyPayload`, **только PLANNER**. Публичный restore и startup gate не менялись; экспериментальный writer не подключался. Проверка не доказывает атомарность или полноту отката между хранилищами.

| Секция | Статус аудита |
|---|---|
| PLANNER | Проверяемый дефект: `SharedPreferencesPlannerStorage.update` отклоняет повреждённый исходный документ, а вызывающий helper раньше не проверял результат, считал планы и продолжал запись зависимых данных. Исправление принимает счётчики только для Updated; Rejected / WriteFailed дают существующий PARTIAL и не переписывают избранное, отметки снаряжения и связи. |
| GEAR | Уже исправлено и проверено отдельно в #86; тесты GEAR здесь не копировались. |
| MAP, WEATHER, SAFETY, COMMUNITY, AI, KNOWLEDGE | Статически видны проигнорированные typed результаты соответствующих store update; негативный runtime proof по этим модулям не выполнялся. Это кандидаты следующих узких synthetic тестов, а не подтверждённые ошибки публичного восстановления. |
| JOURNAL, SETTINGS, sidecar commits | JOURNAL ждёт Room-транзакцию; settings setters требуют CONFIRMED; отдельные sidecar commits переводят false в warning. Чужие контракты не менялись и полной cross-store защиты не подтверждают. |

## Верификация

- RED `83c31c55ce61d20c85991f5e989246316b713f1d`: только синтетический JSON и изолированные prefs. Реальный PlannerStorage возвращает Rejected без вызова transform. Проверяются PARTIAL, ноль восстановленных планов и исходные байты плана/трёх зависимых записей.
- GREEN: PENDING. В том же CI без APK/AAB повторяются прежние обе публичные fail-closed проверки и оба осторожных внутренних multi-store регресса. No user records, release или публикация. Изменения схемы отсутствуют.
