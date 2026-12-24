# MAESTRO SCENARIOS STATUS (ЭТАП015 §16/§41-J)
Дата: 2026-12-24 · Устройство/эмулятор: **отсутствует** → все сценарии = **CREATED, не EXECUTED** (§16: не считать YAML тестом).

| # | Flow | Selectors source | Status |
|---|---|---|---|
| 01 | home-smoke (geometry/geo/weather/data) | Robolectric testTags | CREATED |
| 02 | home-offline-shortcut | testTag home-offline-shortcut-viewport | CREATED |
| 03 | journal-visual | testTag home-journal-CREATE → journal-visual-viewport | CREATED |
| 04 | planner-gear | planner-section-trigger → planner-gear-viewport | CREATED |

Дальнейшие (карта, GPX, POI, погода, настройки, backup) — добавляются при наличии АКТУАЛЬНЫХ тегов из UI-тестов.
EXECUTED/PASS/FAIL фиксируются только после запуска на стенде (APK — только с разрешения владельца, §40).
