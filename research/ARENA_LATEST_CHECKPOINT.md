# DALVETER Arena latest checkpoint

Этот файл создан для независимых Arena cycles. На `e587345` и на integration head `766f975` путь `research/ARENA_LATEST_CHECKPOINT.md` отсутствовал; чужие checkpoint sections не перезаписываются. Координация с Dot — через отдельный reviewable PR, без automatic merge.

---

## Arena cycle 001 — CONNECT protocol bare CR at EOF

**Статус:** code-bearing `d8b3c8f6b905c9c7d60d34d85ed4c6a0b530ce2e` — локальный и exact-SHA Actions **GREEN**; integration base `766f975` — **BLOCKED** существующим Android FAIL.<br>
**Ветка:** `arena/99db60a7-dalveter`<br>
**База:** `e5873452e5af1d4a1c92e8f1c8bbde4d8eac320d`<br>
**Отчёт:** [ARENA_2026-12-18_CYCLE_001.md](reports/ARENA_2026-12-18_CYCLE_001.md)

### Сохранённый результат

- Исправлена финализация `pendingCr` в `inspectProtocol`: завершающий bare CR теперь rejected для NMEA RMC и DALVETER JSON v1; CR-only input больше не игнорируется; валидный CRLF остаётся accepted.
- RED на неизменённом production code подтверждён focused A/B probe и ожидаемым exit 1 нового regression.
- GREEN: CONNECT host suite **227/227 PASS** (baseline было 225/225). Повтор из `git archive` exact `d8b3c8f` также дал `ARCHIVE_FINAL_EXIT=0`, 227/227; outer-wrapper anomaly исследована и не скрыта.
- [Actions 50261023159](https://github.com/turrope13/DALVETER/actions/runs/50261023159) для exact `d8b3c8f`: **SUCCESS** — targeted/provenance, full Android JVM/debug Lint, package-absence/XML evidence и upload. Artifact metadata ID `17211580890`, 244768 bytes.
- Logs/XML counts **NOT_EXTRACTED**: storage redirects для logs и artifact ZIP вернули EOF. Numbers не fabricate; сохранён только подтверждённый job SUCCESS и artifact metadata.
- Expanded-host `connect` **PASS** после явного подключения scratch toolchain. Первоначальный wrapper run без `kotlinc` на PATH отмечен как **ENVIRONMENT FAIL**, не product FAIL.
- Workflow policy: **32 files / 0 findings**; workflow policy tests **18/18 PASS**. Добавлены только Arena push ref и `workflow_dispatch`; package guards и Gradle commands unchanged.
- Новых dependencies, данных, миграций, разрешений, APK/AAB и network calls нет.

### Integration disposition и открытые gates

- Integration run [50259054698](https://github.com/turrope13/DALVETER/actions/runs/50259054698) для `766f9755d2925067d640e1bd95a28e885efad0c0`: **FAIL**. Targeted SUCCESS; Android source-only FAIL, root cause **UNKNOWN** из-за EOF при получении logs/artifacts. Local base не advanced.
- Предыдущая база `e587345`, run [50248373824](https://github.com/turrope13/DALVETER/actions/runs/50248373824): повторно подтверждён **SUCCESS**.
- Merge preview против `766f975`: только один Arena commit в PR-style diff, пустой path intersection с четырьмя newer integration fixes, clean hypothetical tree `57e4c552e62ed1e7157a413d9e9e928484cd3d3b`. Textual clean merge не отменяет red baseline.
- Независимый PR остаётся **draft/BLOCKED** пока integration baseline red и независимый review не завершён. Final-head `workflow_dispatch` evidence сохраняется в PR checks/comment; этот checkpoint фиксирует code-bearing SHA, избегая self-referential docs-only commit chain.
- Full Gradle/Android/Lint локально **NOT_RUN**, но exact-SHA GitHub Android job **PASS**. Реальный Android/SAF/device/TalkBack: **NOT_RUN**. APK/AAB **NOT_CREATED**; RuStore и release signing **NOT_RUN**.
- Restore operation-bound lease, geodesy workflow path coverage, complete RouteArea fuzz и root cause integration FAIL остаются `TODO`/`BLOCKED`; подробности — в cycle report.

**Запреты сохраняются:** не merge autonomously, не push в `main`, не publish, не выдавать host/API SUCCESS за device или RuStore readiness.
