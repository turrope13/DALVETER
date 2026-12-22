# ARENA_MASTER_INDEX — ЭТАП 004: глобальное сохранение в GitHub

Заморозка: 2026-12-22 (Europe/Moscow). Директива ЭТАП004 §1–§15.
Репозиторий: https://github.com/turrope13/DALVETER
Ветка архива: `arena/archive-20261222-full` (от `main=8ebff2bdd`, история main не переписана).

## 1. Ключевые ветки и состояние (проверено удалённо)

| Ветка | SHA | Состояние |
|---|---|---|
| `main` | `8ebff2bdd9d4c63fc9f07615ef762fc7c4ce871c` | НЕ ИЗМЕНЯЛАСЬ (критерий §14) |
| `arena/ci-prod-003` | `e7be17628f95` | **GREEN**: tests=1878 failures=0 errors=0 skipped=1, lint errors=0 warnings=137; run `51091657316` = success (2026-12-22T15:21:02Z) |
| `arena/ci-k2-tests` | `96d45665e` | этап003, зелёный 1841/0/0/1 |
| `arena/candidate-20261221-super-lab` | `ec4da408` | кандидат Super Lab (материалы после рестарта закоммичены сюда) |
| `arena/ci-receipts` | receipt-цепочка | форс-апдейты ожидаемы; `receipts/receipt.md` для e7be17628 = 1878/0/0/1 |
| `arena/archive-20261222-full` | — | НАСТОЯЩИЙ АРХИВ ЭТАПА 004 (этот каталог) |
| DALVETER (удалённо) | HEAD `8ebff2bdd`, **605 веток** | проверено `git ls-remote` |
| DALVETER-test-builds | HEAD `bdb9ec7f`, **68 веток `p0-*`** | проверено `git ls-remote` |

## 2. Навигация по документам §7 (все лежат в `research/arena/`)

1. **ARENA_MASTER_INDEX.md** — этот файл (указатель).
2. **ARENA_ARCHIVE_MANIFEST.json** — машиночитаемый реестр: путь, байты, sha256, ветка, статус, назначение, восстановимость.
3. **ARENA_RESTORE_GUIDE.md** — пошаговое восстановление из чистого клона.
4. **ARENA_GITHUB_HANDOFF.md** — передача проекта следующему этапу (DALVETER GITHUB NATIVE SUPER LAB).
5. **ARENA_FILE_CHECKSUMS.sha256** — SHA-256 всех 74 файлов архива (`sha256sum -c`).
6. **ARENA_UNFINISHED_TASKS.json** — незавершённые/отложенные/заблокированные задачи.
7. **ARENA_PRESERVATION_REPORT.md** — итоговый отчёт §13 (до/после, безопасность, категории, готовность).

Дополнительно: **DALVETER_GITHUB_NATIVE_DEVELOPMENT_PLAN.md** — инвентарь GitHub-возможностей + план (§11, БЕЗ активации сервисов).

## 3. Состав архива (`research/arena/`)

| Каталог | Содержимое |
|---|---|
| `evidence/` | 35 квитанций K2-экспериментов (`k2-runs-20261218-21/`, 372K), `06_GitHub_Refs_and_CI.zip`, `Arena_reports.zip`, `arena-reports-zips/` |
| `infrastructure/` | полный `dalveter-infra/` (restore_lab.sh, lab_manifest.json, checkpoint.json, FAILURE_REGISTRY.md уроки 1–28, k2-test-lint-v2.yml, scripts/), `port-patches/` (portA–F3), `lab-script-variants/` (3 версии restore_lab.sh + env-lab.sh, gradle_guard2.py, run_k2_prod.py, oop3-env.json) |
| `registries/` | PARALLEL_DEV_REGISTRY.md/.json (вердикты PR #423–437 = §F, аудит 1110 refs) |
| `checkpoints/` | SUPER_LAB_2_0.md, LATEST_CHECKPOINT_AT_FREEZE.md (версия на момент заморозки) |
| `reports/` | 2026-12-21_AT002_REPORT.md |
| `recovery/` | DALVETER-gemini-lab.bundle (УНИКАЛЬНЫЙ: main `351d5e4` отсутствует в DALVETER), DALVETER_1419.bundle (petro-ветки; `recovery-unverified@9b59acd6` не совпадает с удалённой `332cce84`) |
| `handoff/`, `module-lab/`, `design/`, `tests/`, `experiments/`, `archive/` | зарезервированы структурой §6 |

## 4. Что НЕ публиковалось (§8)

SSH-ключи (`~/.ssh/`, `/var/tmp/dalveter/ssh/`), `.git-credentials` (удалён ранее), PAT/токены/пароли/cookies/keystore — **отсутствуют** (секрет-скан чист).
Кэши (`dalveter-lab` 4.4G, `dalveter-gradle-home` 173M, SDK-зипы) — не публиковались, воспроизводимы `restore_lab.sh` + pinned-версии.
`DIKORA.bundle` 39M — избыточен: 163/163 heads уже в DALVETER (проверено cat-file).

## 5. Google Drive (второй уровень сохранения)

https://drive.google.com/drive/folders/14MVj2fcbgc5x2cQTC6-toB2HL7n04X4C — **17 элементов**: 01–09 разделы (исходники, Git-история, ТЗ, интерфейс, APK-архивы, архив разработок, ранние материалы, результаты Actions, промт 21.12), `05_SHA256SUMS.txt`, CSV-индексы. Статус: PARTIAL/VERIFIED по каталогу (проверено list_files, 2026-12-22).

## 6. Триггеры Actions (§12: архивирование не запускает сборки)

- `k2-test-lint.yml` = push `arena/ci-*` + dispatch → `arena/archive-*` **не матчится**;
- `dalveter-super-lab-android.yml` = только `arena/dalveter-super-lab-20261218`;
- остальные 32 = `development/*`/`validation/*` + paths-guard;
- коммит архива дополнительно содержит `[skip ci]` (правило урок-28) как страховку.
