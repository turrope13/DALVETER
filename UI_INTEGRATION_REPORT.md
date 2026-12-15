# DALVETER · 016

Приветствие и главная используют существующую графику и контрастную подложку. Профиль показывает информацию о доступе к данным. Проверены переходы гостевого режима, открытие и закрытие пояснения, переключение тёмной темы и возврат. Отдельно проверены дата, Москва и возврат к сегодняшнему дню. Пять кадров JVM показывают только состояние отрисовки в момент захвата. На приветствии фоновое изображение могло ещё загружаться. Проверить асинхронную загрузку и сообщения Invalid ID на устройстве.

---

# DALVETER · 015

Robolectric API 34 с нативной графикой проверил реальный MainActivity, гостевой вход, профиль и возврат. Рендеры JVM не подходят для отправки в магазин. Тест использует соседнюю вкладку, чтобы отличить нижнюю навигацию от скрытого меню.

# DALVETER · 014

Добавлен просмотр MBTiles с сохранёнными маркерами, масштабированием, указанием авторства и сообщением о неполном покрытии. Иконка в docs/rustore экспортирована из ресурсов приложения. Нет снимков Android, заключения о совпадении с макетами или теста TalkBack.

---

## История до 014

# DALVETER — UI integration (009)

80 vector resources and 17 raster navigation resources retained. One new vector (`dv_action_check.xml`) imported byte-for-byte from ASSETS FINAL and wired into `PlanRoutePanel` selection. Existing semantic label and handler unchanged; theme tint uses DalveterAssetIcon. `RESOURCE_MANIFEST.json` records upstream path. 80 vector byte/reference/XML checks passed; no AAPT2, screenshot, visual fidelity, TalkBack, contrast on real device or animation test. Existing design assets and map concept preserved; no new arbitrary redesign. The global redesign is not complete.

## UNIFIED 010 — 2026-12-12
82 imported vectors in manifest (2 new: dv_action_back and dv_action_stop), hooked to actual existing Compose buttons in KnowledgeScreen, KnowledgeIdentifierDialog, AiAssistantScreen. Content descriptions, handlers and tint retained; static resource checks passed, no Android render/screenshots.


## UNIFIED 011 — 2026-12-12
No new UI assets or layout changes in 011. Existing 82 integrated vectors passed byte/reference/XML checks; actual Android design fidelity, accessibility and AAPT2 remain unverified.


## UNIFIED 012 — 2026-12-12
No UI changes in 012. Existing 82 integrated vectors passed host byte/reference/XML checks; no device screenshot or AAPT2 verification.


## UNIFIED 013 — 2026-12-12
В 013 визуальные изменения не выполнялись. 82 ранее интегрированных вектора проверены на уровне XML, исходных байтов и ссылок, не AAPT2. Скриншотов Android нет.
