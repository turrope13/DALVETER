# ARENA_GITHUB_HANDOFF — передача проекту (ЭТАП 004 → DALVETER GITHUB NATIVE SUPER LAB)

Дата заморозки: 2026-12-22. Автор стадии: агент Arena (агент-режим). Следующий этап получает ТЗ отдельно.

## 1. Где что лежит (всё на GitHub, ничего не потеряно)

| Что | Где |
|---|---|
| Основная история (605 веток) | `github.com/turrope13/DALVETER` |
| Финальный зелёный кандидат | ветка `arena/ci-prod-003` = `e7be17628f95` — **1878/0/0/1, lint 0/137** (run 51091657316 success) |
| База разработки этапа003 | `f8dc7d31` (⊆ e7be17628, проверено merge-base) |
| CI-квитанции | ветка `arena/ci-receipts` → `receipts/receipt.md` (fetch с refspec, форс-апдейты штатны) |
| Инвентаризация/аудит PR | `research/PARALLEL_DEV_REGISTRY.{md,json}` (+ в архиве: `research/arena/registries/`) |
| Материалы этапа004 (§6-структура) | ветка `arena/archive-20261222-full`, каталог `research/arena/` |
| APK/архивы прошлых сборок | `github.com/turrope13/DALVETER-test-builds` (68 веток `p0-*`, HEAD bdb9ec7f) + Google Drive «05 Предыдущие сборки APK» |
| Drive-резерв (17 элементов, SHA256SUMS) | https://drive.google.com/drive/folders/14MVj2fcbgc5x2cQTC6-toB2HL7n04X4C |
| K2-эксперименты (35 квитанций) | `research/arena/evidence/k2-runs-20261218-21/` |
| Инфраструктура (restore/manifest/checkpoint/FAILURE_REGISTRY/скрипты) | `research/arena/infrastructure/dalveter-infra/` |
| Worktree этапа003 | `/var/tmp/dalveter/wt/base-f8dc` (ext4; `/var/tmp` НЕ переживает рестарт — после рестарта: `git worktree add` заново) |
| Клон исследования | `/home/user/dalveter` (JuiceFS: НЕ checkout/Gradle/grep -r; worktree только на ext4) |

## 2. Правила входа в следующий этап (наследуются)

1. **Секреты**: Deploy Key только `~/.ssh/id_ed25519` (600), отдельный файл; никогда `.git-credentials`, PAT с полным repo, токены в отчётах/архивах. Fingerprint `SHA256:+DiY3wvvV6TuJJhbpZisF/zLDA0zPMSvHdkr4UvCOqU`.
2. **Запреты**: 0 ₽; без Work/Codex/DroidBridge/Figma; без APK/AAB (`package*|assemble*|bundle*|sign*` запрещены); не менять main; не force push; не закрывать PR; не переписывать историю; не активировать сервисы GitHub; не начинать новый этап без ТЗ.
3. **Перед каждым push**: проверить триггеры workflows + `grep -c 'skip ci'` в сообщении (для рабочих пушей — 0; для архивных — [skip ci] НАМЕРЕН).
4. **Тестовые гварды**: всегда `-I gradle/verify-no-packaging.init.gradle -I gradle/arena-tests.init.gradle`; `--no-parallel --max-workers=1`; `provision_all.py` НЕ запускать (NameError robo_dir).
5. **Доноры/PR**: накат = three-dot + `apply -3`; но-оп/superseded/docs-only/инверсия — ДО порта; verdicts в PARALLEL_DEV_REGISTRY §F (#423–437 = все но-оп/skip); `336c1435`/`050aa607` НЕ мержить; `b33aad09`/`872431fd` = defer.
6. **Достоверность**: NOT_RUN ≠ FAIL ≠ PASS; сборка ARM64 ≠ доказанный запуск; Lint только в одной версии; `performSemanticsAction(OnClick)` НИКОГДА не выдавать за `performClick()`; Starter* не менять.
7. **Сеть/JuiceFS**: push только SSH-URL; логи Actions анонимно недоступны → receipt-канал; не пушить в `arena/ci-*` при in-progress ране (concurrency cancel-in-progress).

## 3. Что подтверждено удалённо (§10, 2026-12-22)

- Ветки DALVETER: 605 heads (ls-remote); test-builds: 68 heads, HEAD bdb9ec7f ✓
- `954fea931` = commit ✓; `f8dc7d31` ⊆ `e7be17628` ✓; `arena/ci-k2-tests=96d45665e` ✓
- run 51091657316 = completed/success на e7be17628 ✓ (receipt: 1878/0/0/1)
- Drive-папка: 17 элементов, включая 05_SHA256SUMS.txt ✓
- main = 8ebff2bdd локально и удалённо, не изменён ✓
- Секрет-скан архива: чист ✓; SSH-ключи в архиве отсутствуют ✓

## 4. Открытые вопросы для ТЗ следующего этапа

См. `ARENA_UNFINISHED_TASKS.json`. Главное: defer-порты `b33aad09`, `872431fd`; распределение 10/20/30/25/15 приостановлено; 6 направлений §6 этапа003 заморожены; номер запуска receipt-цепочки продолжать с e7be17628.
