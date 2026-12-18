# DALVETER Arena latest checkpoint

Этот файл создан для независимых Arena cycles. На `e587345` и на integration head `766f975` путь `research/ARENA_LATEST_CHECKPOINT.md` отсутствовал; чужие checkpoint sections не перезаписываются. Координация с Dot — через отдельный reviewable PR, без automatic merge.

---

## Arena cycle 001 — CONNECT protocol bare CR at EOF

**Статус:** локальный GREEN; exact-SHA GitHub CI **NOT_RUN** на этом checkpoint.  
**Ветка:** `arena/99db60a7-dalveter`  
**База:** `e5873452e5af1d4a1c92e8f1c8bbde4d8eac320d`  
**Отчёт:** [ARENA_2026-12-18_CYCLE_001.md](reports/ARENA_2026-12-18_CYCLE_001.md)

### Сохранённый результат

- Исправлена финализация `pendingCr` в `inspectProtocol`: завершающий bare CR теперь rejected для NMEA RMC и DALVETER JSON v1; CR-only input больше не игнорируется; валидный CRLF остаётся accepted.
- RED на неизменённом production code подтверждён focused A/B probe и ожидаемым exit 1 нового regression.
- GREEN: CONNECT host suite **227/227 PASS** (baseline было 225/225); expanded-host `connect` **PASS** после явного подключения scratch toolchain.
- Workflow policy: **32 files / 0 findings**; workflow policy tests **18/18 PASS**. Добавлены только Arena push ref и `workflow_dispatch`; package guards и Gradle commands unchanged.
- Первоначальный wrapper run без `kotlinc` на PATH отмечен как **ENVIRONMENT FAIL**, не скрыт и не выдан за product FAIL; corrected rerun **PASS**.
- Новых dependencies, данных, миграций, разрешений, APK/AAB и network calls нет.

### NOT_RUN / открытые gates

- Новый exact-SHA Actions run ещё не выполнялся; run ID и результат нужно записать после фактического завершения.
- Integration run [50259054698](https://github.com/turrope13/DALVETER/actions/runs/50259054698) для `766f9755d2925067d640e1bd95a28e885efad0c0` на последнем наблюдении **IN_PROGRESS**: targeted SUCCESS, Android source-only IN_PROGRESS. Не advancing local base до финального exact-SHA результата.
- Full local Gradle/Android/Lint, реальный Android/SAF/device/TalkBack: **NOT_RUN**. APK/AAB **NOT_CREATED**; RuStore и release signing **NOT_RUN**.
- Restore operation-bound lease, geodesy workflow path coverage и complete RouteArea fuzz остаются `TODO`; подробности и rejected hypotheses — в cycle report.

### Следующий интеграционный шаг

После push дождаться фактического CI для точного SHA, обновить этот checkpoint и cycle report результатом, затем подготовить независимый PR относительно nearest integration base только после её собственного финального CI. Не merge autonomously, не push в `main`, не publish.
