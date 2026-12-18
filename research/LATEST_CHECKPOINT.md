# DALVETER latest checkpoint

**Дата:** 2026-12-18  
**Рабочая ветка этой сессии:** `arena/f693796a-dalveter`  
**HEAD до переноса:** `8ebff2bdd9d4c63fc9f07615ef762fc7c4ce871c` (`main`, Finish verified binary asset import)  
**Статус:** targeted donor audit PR #435 — product hunk перенесён; host CONNECT suite **NOT_RUN**; release **blocked**.

Этот sandbox — новая копия, не сохранённая ветка `arena/dalveter-super-lab-20261218`. Десять локальных коммитов предыдущей сессии (GPX cancellation, isolated metadata codec, asset/CI notes) здесь отсутствуют и **не повторялись**.

---

## 1. Состояние рабочей копии

- Ветка: `arena/f693796a-dalveter` (не переименовывалась, другие ветки не создавались как local branches).
- Fetch только remote-tracking: `origin/pr/422`, `origin/pr/434`, `origin/pr/435`.
- `origin/pr/422` сейчас `b4a1bfcac90081cbec77f8469b892661a655542f` и уже содержит тот же blob `ConnectProtocols.kt`, что и PR #435.
- Diff `HEAD`…`origin/pr/422`: 1240 files — wholesale integration **не применялся**.

## 2. Резервная копия Google Drive → GitHub

Google Drive файл `DALVETER_backup_2026-12-18.zip` скачан, SHA-256 повторно совпал:

- id `1Ey_VknzJKOK95Vudgo26ToN3vurkxsjP`
- size `53330910`
- SHA-256 `448b785142968142c6a910617c358875ce4c0b07594080d9a09343690790c798`

В git на этой ветке: `research/drive-backup-2026-12-18/` — README, SHA256SUMS, список 10 коммитов, format-patch и outer ZIP `DALVETER_backup_2026-12-18.zip` (SHA-256 совпал). Draft tag `arena-drive-backup-2026-12-18` создан; asset upload на uploads.github.com из sandbox — EOF. Patch на эту ветку **не применялся**.

Исторический `DALVETER_ASSETS_FINAL.zip` по-прежнему **не верифицирован**.

## 3. Targeted audit — кандидат PR #435

Донор: [PR #435](https://github.com/turrope13/DALVETER/pull/435) `fix(connect): reject bare CR at protocol EOF`, code-bearing `d8b3c8f6b905c9c7d60d34d85ed4c6a0b530ce2e`.

| Путь | Решение |
|---|---|
| `app/src/main/java/ru/dikora/app/data/connect/ConnectProtocols.kt` | **PORTED**. Unified diff к HEAD — один hunk EOF. После переноса blob **exact match** donor `5a00968a428477179b5e329e94c33c9bb24be2e9`. |
| `scripts/local/ConnectChecks.kt` | **PORTED additive tests only** (16 строк из donor hunk). Donor blob `41d5a2f3` **не** равен HEAD: wholesale 283-строчный файл не копировался. |
| `.github/workflows/dalveter-field-reliability-validation.yml` | **NOT PORTED**. Donor workflow/trigger lines не копируются. На этом HEAD файла нет. |
| `research/ARENA_*.md` из PR #435 | **NOT PORTED**. Чужой cycle report не подменялся. |

Поведение: `inspectProtocol` помечает незакрытый CR на EOF как `invalid` и считает строку `rejected`. Валидный CRLF сохраняется.

## 4. Следующий кандидат PR #434 — только blob comparison

[PR #434](https://github.com/turrope13/DALVETER/pull/434) `PlannerScreen.kt`:

- HEAD blob `5d779ca541ca4cd3afefcd8f0e5352eb0c4dec0e`
- donor blob `a9744c124f1d85521a918ea0a77647428bb98ccd`
- diffstat vs HEAD: 386 lines PlannerScreen + 30 PlannerRepository

**Не переносилось.** Это не изолированный hunk на текущем `main`; wholesale затёр бы более старый Planner на этой копии и смешал бы integration-ветку. Donor workflows PR #434 не копировались. Safeguards #427/#430/#433 не перезаписывались.

PR новее #435 в census нет.

## 5. Проверки

| Проверка | Результат |
|---|---|
| `git diff --check` по двум product files | PASS |
| Exact blob `ConnectProtocols.kt` vs origin/pr/435 | PASS |
| `scripts/local/check-connect.sh` | **NOT_RUN** — в среде нет `java`/`kotlinc` |
| Android/Compose/Robolectric/Lint/device | **NOT_RUN** |
| APK/AAB, push, PR, merge, `main` | **не выполнялись** |

Не заявляется readiness percentage, integrated-vector PASS или Android acceptance.

## 6. Что не повторять

1. GPX cancellation (предыдущая сессия).
2. Isolated scoped metadata codec и journal/admission/public restore wiring.
3. Повторная выгрузка того же Drive backup.
4. Wholesale PR #422 / #434 / donor workflows.
5. Whole-file PR #33 в `TrackRecordingPanel.kt`.

## 7. Дальше

1. Targeted host CONNECT — только после JDK 17 + `kotlinc` (не эмулировать Python-ом).
2. Следующий product-кандидат на **этом** HEAD брать только если patch hunk применяется изолированно; иначе оставить `DIVERGED`.
3. Восстановление десяти локальных коммитов — только из подлинного Drive zip/bundle по отдельному разрешению; не подменять фиктивным архивом.
4. Release остаётся blocked.

Отчёт: [reports/2026-12-18_ARENA_F693796A_PR435_CR_EOF.md](reports/2026-12-18_ARENA_F693796A_PR435_CR_EOF.md)
