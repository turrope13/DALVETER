# FLAKY TESTS REGISTRY (ЭТАП007 §10)

Обновляется: 2026-12-23. Источники: FAILURE_REGISTRY (уроки 1–28), receipt-канал
`arena/ci-receipts`, серии re-run. Частота = падения/прогоны.

| # | Тест | Частота | Симптом | Классификация | Статус |
|---|---|---|---|---|---|
| 1 | `AiAssistantDraftUiTest#restoresSeparateDraftsAndClearsOnlyTheSentDraft` | 1/3 (3bffe387f✗, 7ca55cd6b✓, 252f6552e✓) | AppNotIdle 60s «infinite composition loop» на `emulateSavedInstanceStateRestore()` (line 297) | НЕ закрыт: 1/3 не доказывает ни флак, ни детерминизм | OPEN — нужен flaky-probe (серия ≥5) + разбор restore-цепочки |
| 2 | `WeatherCityPilotReadingsUiTest` (все методы) | классовая вспышка ×3 (b44503fe3), реран 64f5dbd25 | AppNotIdle «infinite composition loop» 60s при fontScale=2 | подозрение флак/order (классовые вспышки после правки ДРУГОГО файла) | OPEN — лечить только при повторении |
| 3 | `JournalVisualMatrixTest#pausedLight` | episodic | визуальная матрица | см. #2 | OPEN |
| 4 | `BundledLayersAttachedSourceUiTest` | episodic | — | — | OPEN |
| 5 | `StarterMapRootPointerProbeTest` | episodic | touch-доставка (см. §9 MAPS) | связана с known map tap issue | OPEN — не закрывать JVM-only |
| 6 | `DalveterLaunchTest` (общий) | episodic | — | — | OPEN |
| 7 | `WeatherHeadlessScreenMatrixTest` | закрыт c166607de | waitUntil timeout | фикс: waitUntil 20s | CLOSED ✓ |
| 8 | `PlannerDirtyDismissUiTest` | 3/3 | AppNotIdle на `setContent { editor() }` | порт aec31872 откачен (8d41b8998) | CLOSED ✓ (тест-донор не в репо) |
| 9 | `RealQwenInferenceTest` | skipped=1 каждый ран | assumeTrue без 491MB GGUF | BY DESIGN — не флак; НЕ подтверждает инференс | BY DESIGN (см. §8 ЭТАП007) |

## Правила классификации (ЭТАП007 §10)
- 1/N падение без воспроизведения ×2 подряд = подозрение, НЕ закрытие.
- Классовые вспышки (все методы сразу) после правки другого файла = подозрение флак/order.
- Увеличение таймаута без подтверждённой причины ≠ исправление.
- Закрытие только серией целевых повторных прогонов (≥5) без падений ИЛИ доказанной первопричиной.
- `performSemanticsAction(OnClick)` ≠ touch; тень → `shadowOf(mainLooper).idle()`; robolectric 4.16.1.

## Инструменты
- Re-run: пустой коммит в `arena/ci-prod-003` (без `[skip ci]`).
- flaky-probe workflow (планируется): N повторов одного класса в одном ране + статистика в step summary.
- Экстрактор стека `at ru.dikora` из XML failure (урок §F) — в receipt `gradle.log markers`.

## Прогон probe #1 (54db82b51, 2026-12-23)
- `AiAssistantDraftUiTest` 5/5 FAIL — но причина infra: compile-ошибка DikoraStateView (Float/Int),
  НЕ детерминизм теста. Probe классифицирован корректно (all-N = deterministic failure of the BUILD).
- Повторный probe-прогон требуется на зелёном build (следующий push реестра).
