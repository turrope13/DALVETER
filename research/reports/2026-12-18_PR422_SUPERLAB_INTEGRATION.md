# Integration: verified PR #422 + ten super-lab commits

**Дата:** 2026-12-18  
**Сессия-ветка:** `arena/f693796a-dalveter` (Arena не позволяет создать другую local branch)  
**Кандидат:** [PR #422](https://github.com/turrope13/DALVETER/pull/422) `b4a1bfcac90081cbec77f8469b892661a655542f`  
**Bundle HEAD:** `8a7056cbaa3c765b6858860b850024ad63eb1ab0`  
**Bundle SHA-256:** `3c7165cba06ded1bf3203cd0144d3ede536f33898484a1d3ee5152a7f999b55a` (exact match)

## 1. Кандидат PR #422

GitHub checks на `b4a1bfc`:

| Check | Conclusion |
|---|---|
| Android JVM (compose-sensitive) | SUCCESS |
| Android JVM (remainder) | SUCCESS |
| targeted-and-provenance | SUCCESS |
| android-source-only | SUCCESS |

`mergeable: MERGEABLE`. Merge-tree этой Arena-ветки с `origin/pr/422`: единственный конфликт — `research/LATEST_CHECKPOINT.md` (add/add). `ConnectChecks.kt` auto-merge.

## 2. Восстановление десяти коммитов

`local-history.bundle` извлечён в `.lab-restore/` (gitignore). Родитель первого коммита — **точно** `b4a1bfc` (текущий HEAD PR #422).

Cherry-pick `80d0af6^..8a7056c` на эту ветку после merge 422. Конфликт только в checkpoint на docs-коммите; product hunks применились без правки.

Все продуктовые blob после cherry-pick **совпадают** с `8a7056c`:

- `PersonalTrackGpx.kt`, `TrackRecordingPanel.kt` (3 строки, не whole-file PR #33)
- `WeatherDiaryQuery.kt` + `WeatherDiaryLocationChecks.kt`
- `RestoreScopedOperationMetadata.kt` + Test + `check-restore-scoped-metadata.sh`
- `arena-headless-env.sh`, host script source-list repairs
- Super Lab Android source workflow

Codec остаётся isolated: нет ссылок из journal/admission/public restore.

ZIP бэкапа: только `research/drive-backup-2026-12-18/DALVETER_backup_2026-12-18.zip`. В `app/` не переносился.

## 3. Дубли / параллельные PR (не wholesale)

| PR | Решение |
|---|---|
| #435 Connect CR-EOF | Уже в 422 `b4a1bfc`; blob `ConnectProtocols.kt` = `5a00968a` |
| #434 Planner read-only saveable | **не переносился** — 422 уже содержит более поздний `766f975` checklist saver |
| #433 pending-journal docs commit | только отчёт; production fail-closed уже в 422 `01737c6` |
| #427 / #430 | не перезаписывать; уже в линии 422 |
| Donor workflows кроме собственного Super Lab | не копировались дополнительно |

## 4. Тесты этой среды

| Проверка | Результат |
|---|---|
| Product blob vs bundle HEAD | 10/10 MATCH |
| `python3 research/test_workflow_policy.py` | 19 tests, 8 skipped (нет PyYAML), rest OK |
| `scripts/local/check-integrated-vectors.py` | **82 PASS**; upstream archive NOT_RUN |
| `bash -n` arena-headless-env, restore-scoped-metadata, weather-host | OK |
| Journal sqlite audit | 12/12 OK |
| Journal write guards | 11/11 OK |
| Restore checkpoint python | 23/23 OK |
| Native verification policy | PASS |
| Knowledge unittest discover | FAIL import `PIL` (ENVIRONMENT, не product) |
| `check-connect.sh`, GPX/weather/scoped Kotlin, `check-all.sh` | **NOT_RUN** — нет JDK/`kotlinc`; GitHub release-assets host недоступен из sandbox |
| Android/Robolectric/Lint/device | **NOT_RUN** локально |
| APK/AAB | не создавались |

GitHub Actions: workflow Super Lab добавлен trigger `arena/f693796a-dalveter`. После push ожидается запуск source-only JVM/Lint **на GitHub**, не в этой песочнице.

## 5. Ограничения Arena

Отдельную git-ветку от 422 создать нельзя. Интеграция выполнена на `arena/f693796a-dalveter`. `main` не изменялся, automatic merge не выполнялся.
