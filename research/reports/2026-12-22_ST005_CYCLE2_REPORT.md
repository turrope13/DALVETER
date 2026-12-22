# ST005 — Cycle-2 Report (2026-12-22, 17:15–19:00 UTC)

## 1. Что сделано
- **IconDensities закрыт**: 4 PNG 36×36 сгенерированы из mdpi (LANCZOS) в `drawable-hdpi` — `dv_nav_{home,knowledge,map,profile}.png` (dv_nav_plan уже был). `119baf379` → lint 137→36-1=**36**.
- **ANR-аудит §6 (read-only) VERIFIED**: `runBlocking`=0, `Thread.sleep`=0, `allowMainThreadQueries`=0, Room `.commit()` только в data-слое (не на UI), сеть (`TraccarEndpoint.fetch`, `HttpsModelTransport.open`) вызывается из `ConnectBackgroundService` только внутри `withContext(Dispatchers.IO)`; `Dispatchers.Main.immediate` scope — только обработчики/таймауты. Критериев ANR из §6 не найдено.
- **Dep-update кампания (GradleDependency 18→15)**: `androidx.test:core 1.6.1→1.7.0` — GREEN (`155f52733`).
- **Room 2.6.1→2.8.5 — FAILURE, откат**: KSP-classpath резолвится локально (BUILD SUCCESSFUL dependencies), но CI падает на этапе KSP-обработки (совместимость `ksp 1.0.28`/`kotlin 2.0.21` vs Room 2.8.5, тянет kotlin-stdlib 2.2.0 constraints). Revert `9d3d9376a` → GREEN. **Вывод: обновление Room = блок на цепочку kotlin+ksp (PLANNED, отдельная задача).**
- **Диагностика CI улучшена**: `receipts/gradle.log` теперь включён в push receipt + staged-list echo (`3e1464f76`) — логи падений больше не теряются.
- **Flake #3 re-run**: `9d3d9376a` = 1 fail (BundledLayersAttachedSourceUiTest, ComposeTimeoutException 10s — известный флак #3) → empty-commit re-run `d6d88b21b` → **GREEN 1878/0/0/1**.
- **Rate limit**: анонимный GitHub API исчерпан (60/ч, reset ~20:42Z) — мониторинг переведён на SSH receipt-ветку.

## 2. CI-раны цикла
| SHA | результат | lint |
|---|---|---|
| `119baf379` | SUCCESS | 0/36 |
| `155f52733` | SUCCESS (test:core 1.7.0) | 0/33 |
| `a34a69773` | FAILURE (Room 2.8.5 KSP) | — |
| `3e1464f76` | FAILURE (Room + workflow fix) | — |
| `9d3d9376a` | 1 fail (flake #3) + revert | 0/33 |
| `d6d88b21b` | **SUCCESS** | **0/33** |

## 3. Lint 137 → 33
- Закрыто циклом: IconDensities (4 PNG), GradleDependency −3 (test:core).
- Остаток 33: GradleDependency 15 (все — большие цепочки: compose-bom 2024→2026, activity 1.9→1.13, room — PLANNED), UsableSpace 11 (ACCEPTED — fail-closed StorageManager), AGP 3 + OldTargetApi 1 (PLANNED — требует Gradle 9/compileSdk 36), Vector 2 (ACCEPTED — overview-ассет basemap, не иконка), ChromeOs 1 (ACCEPTED — arm64 policy).

## 4. Расходы / ограничения
- 0 ₽; только CI (6 ранов), API-лимит исчерпан до ~20:42Z (SSH — без лимита).
- Локальные gradle-прогоны упираются в пол 300 МБ (GUARD_KILLED ×2) — диагностика через CI.

## 5. Следующие задачи
1. P1 §7: аудит модулей (dalveterNativeAi=false не подтверждает Native AI).
2. P0 §6: утечки памяти (read-only аудит), краши.
3. Dep-цепочки (kotlin+ksp+compose-bom+AGP) — как единая PLANNED-задача, когда API вернётся.
4. §16 отчёт каждые 30 мин — продолжить.
