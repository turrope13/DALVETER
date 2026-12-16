# DALVETER — сводная проверка подготовки выезда и безопасного отката

- Ветка: `validation/overnight-preparation-restore-20261217`. База: `213e3e894cf81e69521a4df3122151d115893dc3`, [PR #76](https://github.com/turrope13/DALVETER/pull/76).
- Исходный код #76 подтверждён на `213e3e894cf81e69521a4df3122151d115893dc3`: [JVM/Lint и host #49916062614](https://github.com/turrope13/DALVETER/actions/runs/49916062614) — 1295 PASS, 1 SKIP, 0 FAIL; Lint без ошибок/fatal, 134 warnings и 32 information; host PASS. [Native ARM64 #49916062440](https://github.com/turrope13/DALVETER/actions/runs/49916062440) PASS. Эти результаты не подменяют проверку сводного SHA.

## Перенесены только проверенные правки

- [#77 Planner/Gear](https://github.com/turrope13/DALVETER/pull/77): срок годности или обслуживания выбранной вещи оставляет план в «Подготовке», даже если все отметки стоят. Предупреждение отделено от сохранённого процента. Список учитывает уникальные позиции и день окончания включительно, но не раньше сегодня. GearStorage, legacy положительный остаток и схема не меняются. [Отчёт этапа](2026-12-17_PLANNER_GEAR_CARE_READINESS_001.md); донор GREEN 41/41.
- [#75 rollback readback](https://github.com/turrope13/DALVETER/pull/75): только новые synthetic tests на durable-журнале и временных файлах. Неподтверждённый baseline оставляет RECOVERY_REQUIRED, candidate не повторяется. Public restore остаётся заблокирован до записи. [Отчёт этапа](2026-12-17_RESTORE_RECOVERY_READBACK_MATRIX_001.md); донор CI 41/41.
- 4 заменённых файла совпали по исходному blob SHA с базой доноров; в том числе PlannerScreen и PlannerWorkspace содержат прежние изменения #65. 3 новых файла отсутствовали в базе. Контроль переданных blob SHA: 
  - `app/src/test/java/ru/dikora/app/data/backup/RestoreRecoveryReadbackMatrixTest.kt`: `b95269e150a5b268a271645ce3c7eda23b5f2f2d`
  - `research/reports/2026-12-17_RESTORE_RECOVERY_READBACK_MATRIX_001.md`: `4db0bbb2d3413a3799bb1728508dde954a572899`
  - `app/src/main/java/ru/dikora/app/ui/screens/PlannerPreparationPanel.kt`: `15902bc67865ec5690a9367f464e6fd5c9421341`
  - `app/src/main/java/ru/dikora/app/ui/screens/PlannerScreen.kt`: `9db350e31ae7238eadccb2ba53762fe6ef440c2c`
  - `app/src/main/java/ru/dikora/app/ui/screens/PlannerWorkspace.kt`: `462f61c45343ef702193a01f744e0802851f0be3`
  - `app/src/test/java/ru/dikora/app/ui/PlannerPreparationIntegrityTest.kt`: `13d3ce97d51f5fc1b3508b8c185051fdedfdc8b5`
  - `research/reports/2026-12-17_PLANNER_GEAR_CARE_READINESS_001.md`: `c1134f9c7e5b7033eed020b768bbd5541c1d25da`
- Scoped workflows доноров и отдельные harness #69/#71/#72 не переносились. В двух исходных validators расширен только точный фильтр веток. Source-only job не создаёт APK/AAB; ARM64 использует прежний одноразовый debug APK для локальной проверки и не загружает его. Платных ресурсов нет.

## Верификация

Сводный exact SHA и ссылки запусков добавляются в черновой PR. Повторная полная проверка Android JVM/Lint, host и native ARM64: PENDING. Нет слияния, релизной сборки, подписи или публикации. 
