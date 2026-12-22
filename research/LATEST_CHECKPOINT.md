# DALVETER · СТАТУС НА ЗАМОРОЗКУ · ЭТАП 004 (2026-12-22)

**Директива ЭТАП004 (§1–§15): глобальное сохранение в GitHub. Разработка/исследования/эксперименты ОСТАНОВЛЕНЫ. Ожидается новое ТЗ (следующий этап = DALVETER GITHUB NATIVE SUPER LAB). §15: после отчёта — СТОП.**

## Сохранено (проверено удалённо 2026-12-22)

- **Архив**: ветка `arena/archive-20261222-full` (от `main=8ebff2bdd`, main НЕ изменён) → `research/arena/` (81 файл: 7 документов §7 + evidence 35 квитанций K2 + infrastructure dalveter-infra/патчи/lab-скрипты + registries PARALLEL_DEV_REGISTRY §F + checkpoints SUPER_LAB_2_0/AT_FREEZE + reports AT002 + recovery-бандлы + DALVETER_GITHUB_NATIVE_DEVELOPMENT_PLAN).
- **Зелёный кандидат этапа003**: `arena/ci-prod-003=e7be17628f95` — **1878/0/0/1, lint 0/137** (run 51091657316 success, receipt 2026-12-22T15:21:02Z). База `f8dc7d31` ⊆ e7be17628.
- **Ветки**: DALVETER 605 heads (HEAD `8ebff2bdd`), test-builds 68 heads (HEAD `bdb9ec7f`), `arena/ci-k2-tests=96d45665e`, candidate=`ec4da408`.
- **Drive-резерв**: 17 элементов, https://drive.google.com/drive/folders/14MVj2fcbgc5x2cQTC6-toB2HL7n04X4C (SHA256SUMS.txt).
- **Квитанции**: `research/arena/evidence/k2-runs-20261218-21/` (35 файлов) + receipt-ветка `arena/ci-receipts`.
- Секрет-скан чист; SSH-ключи не публиковались; `[skip ci]` в архивном коммите; триггеры workflows проверены (`arena/archive-*` не запускает CI).

## Рабочие правила на время стопа

- Deploy Key только `~/.ssh/id_ed25519`; push только SSH-URL; не пушить в `arena/ci-*` при in-progress ране.
- 0 ₽; без Work/Codex/DroidBridge/Figma; APK/AAB запрещены; main не менять; PR не закрывать; сервисы GitHub не активировать.
- JuiceFS `/home/user/dalveter`: НЕ checkout/Gradle/grep -r; worktree только на ext4 (`/var/tmp/dalveter/wt/...`, НЕ переживает рестарт).
- Deferred: `b33aad09`, `872431fd`; НЕ мержить `336c1435`/`050aa607`; verdicts PR #423–437 = все но-оп/skip (PARALLEL_DEV_REGISTRY §F).

Старая версия чекпоинта: git-история candidate + `research/arena/checkpoints/LATEST_CHECKPOINT_AT_FREEZE.md`.
