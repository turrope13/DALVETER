# DALVETER · 016

1. Предоставить среду с законно установленными Android Platform 35, Build Tools 34.0.0 и platform-tools. Выполнить preflight, затем bash scripts/local/build-android.sh debug --offline при наличии зависимостей.
2. Проверить установку и запуск на изолированном Android, разрешения, отзыв, перезапуск, фоновую работу и предупреждения Robolectric. Провести instrumentation и проверку 16 КБ. Разобрать унаследованное исключение Lint ProduceStateDoesNotAssignValue в app/build.gradle.kts.
3. Проверить сквозной сценарий от плана до дневника, резервирование и откат с прерыванием. Прогнать Mapsforge и растровые MBTiles с разрешённым регионом России и потерей связи.
4. Отработать очередь 163 приоритетных материалов. Проверить согласия на сеть, права на данные и графику, модели и нативный путь. Согласовать с владельцем контакт, политику, выпуск и подпись отдельно.
5. Следующий номер полного проверенного архива — 017. Ключи и пользовательские данные не включать.

---

# DALVETER · 014

Следующий шаг — подготовить принятый владельцем Android SDK с Build Tools 34.0.0, запустить scripts/local/build-android.sh debug, установить сборку на изолированный Android. Проверить SQLite MBTiles на реальной карте, GPS, восстановление, Compose, поиск и разрешения. Полный список условий в RELEASE_CHECKLIST.md.

---

## История до 014

# Приоритеты следующих этапов

P0 — получить рабочую бесплатную среду Android SDK 35, Gradle 8.9, NDK 26.3.11579264, CMake 3.22.1; проверить зависимости без GitHub; отдельно проверить debug без JNI и полный native release. Запуск на Android, Lint, проверка 16 КБ и JNI. Не обходить блокеры фальшивой сборкой.

P0 — настоящая проверка восстановления данных на Android; повреждённые копии, откат, фотографии, GPS-треки и настройки; расширенный аудит приватности.

P0 — энциклопедия: проверить 163 приоритетных материала, затем остальные 684; источник, дата, доказательность и права на иллюстрации. Не повышать статус автоматически.

P1 — дизайн: сверка с утверждёнными макетами, интеграция реальных компонентов домашней панели, карточек, экранов, размеров и темы; повторный аудит контраста. Прототипы остаются вне APK.

P1 — карты: адаптировать профиль отображения и стили к MapLibre после проверки зависимостей, отдельно внедрить MBTiles с проверкой реальных данных и лицензий; Mapsforge не ломать. Проверить GPS, импорт GPX, потерю связи, восстановление записи и расход батареи на устройстве.

P1 — погода: действующий WeatherRepository использует NotConfiguredWeatherProvider по умолчанию; проверить разрешения, политику бесплатного поставщика, передачу координат и реальные ответы. Нет прогноза при отсутствии достоверных данных.

P1 — оставшиеся разделы: сквозное тестирование снаряжения, планировщика, дневника, аналитики, безопасности, сообщества, локального ИИ, профиля и уведомлений. Полный перечень дорожной карты остаётся в исходной директиве пользователя; не объявлять функцию проверенной по наличию класса.

## Следующий контрольный блок UNIFIED 003
- Продолжить интеграцию реальных экранов и компонентов ASSETS FINAL (снаряжение, планировщик, главная, энциклопедия); проверить узкие экраны и крупный шрифт после появления Android среды.
- Карты: проверка реального формата MBTiles и безопасная интеграция рендерера отдельно от оценки тайлов; проверить лицензирование источников. Не скачивать тайлы публичных сервисов без права.
- Погода: подобрать подтверждённый бесплатный источник, явное согласие на передачу координат, проверка схемы реальных ответов и кэша. Не включать неподтверждённый прогноз.
- Остальные P0/P1 выше действуют без изменений.

## Следующий контрольный блок UNIFIED 004
- Продолжить интеграцию реальных компонентов в планировщик, дневник, безопасность, профиль; сохранить прежнее поведение. Проверить астрономический UI и региональные часовые пояса при доступной среде Android.
- Карты: найти разрешённый образец MBTiles, проверить полноценные payload и безопасный отдельный raster/vector adapter; не активировать несовместимые карты в Mapsforge.
- Погода: подготовить условия активации и протокол явного согласия пользователя на передачу координат, реализовать условное HTTP-кэширование и реальный сетевой тест только после законной конфигурации. Не выдавать локальный расчёт за прогноз.
- Провести редакционную проверку материалов высокого риска, расширить тесты резервного копирования, подготовить Android toolchain. Остальные P0/P1 сохраняются.

## Следующий контрольный блок UNIFIED 005
- Приоритет P0: проверить реальную Android-сборку и UI; полноценная проверка ZIP-аудитора с Android-зависимостями и восстановление с изолированным откатом; не снимать fail-closed без доказательств.
- Продолжить интеграцию реальных картографических данных и адаптера MBTiles отдельно от host-инспектора; легальный образец, PBF и Android-рендеринг остаются нерешёнными.
- Погода: подготовить реальный MET Norway-адаптер с соблюдением условий, кэшем и согласием на координаты, без платных API; не объявлять активированным до проверки.
- Энциклопедия: редакционный аудит по integration/verification/004/catalog.json (163 приоритетных), не повышать статусы автоматически. Продолжить интерфейс главной, планировщика, профиля; проверить доступность. Остальные P0/P1 выше сохраняются.

## UNIFIED 005 — follow-up priorities
1. Complete MET Norway consent/privacy and contact/terms configuration with explicit developer acceptance, safe transport and persistent conditional-cache protocol; test live and verify availability in Russia. Do not enable by default without those gates.
2. Repeat full JVM suite (005 run terminated by time limit) and compile Android SDK 35 / Gradle 8.9 with release native prerequisites; verify changed Compose code and GPX interoperability.
3. Continue real visual integration, map renderer and regional datasets, safe transactional restore and native AI verification.
4. Catalogue 684 active: 390 need review, 294 partially checked; 365 missing HTTPS, 432 no structured evidence, 163 priority. Six taxa checked for name only. Continue Russian occurrence, morphology, risks and licensed photos.


## UNIFIED 006 — 2026-12-11
Следующий UNIFIED 007: безопасная транзакционная запись прогноза+валидаторов и отдельная политика 304; только после согласия, контакта разработчика и проверки условий — транспорт с лимитами и соблюдением Retry-After. Проверить отмену и повторный запуск Mapsforge на Android; продолжить редизайн, интеграцию MBTiles, редакционную проверку 163 приоритетных материалов, восстановление данных и получение бесплатной Android-среды. Не выдавать локальные тесты за Android.


## UNIFIED 007 — 2026-12-11
UNIFIED 008: persist and enforce retry/backoff across process restarts, actual consent and developer terms/contact; bounded transport only after conditions met. Test SharedPreferences 200/304 and Android map deletion/rollback; design orphan recovery before claiming crash-safe removal. Continue design, offline mapping and catalogue editorial review (revision 30, 163 priority), full restore, Android SDK/Gradle prerequisites, APK and device tests. No network by default.


## UNIFIED 008 — 2026-12-11
UNIFIED 009: prioritize Android build environment, true consent and developer identity/terms, actual transport with strict bounded parsing and request serialization, retry-store integration with transport, Android persistence and map recovery tests, further visual integration, regional real maps/MBTiles, full restore and editorial review. No network by default; prior priorities remain.


## UNIFIED 009 — next priority
Provision official Android SDK/Gradle and licensed pinned local llama.cpp without GitHub; attempt no-native debug first. Complete safe redirect policy, bounded JSON decode, per-location and provider rate coordination, consent persistence/revocation and owner approval before activating MET. Test Android Room/restore, map rendering and GPS; continue review of priority catalog and UI. Full JVM/backup suite rerun needed.

## UNIFIED 010 — 2026-12-12
011: приоритет — официальная бесплатная Android-среда; устранить реальные ошибки сборки при доступности. MET: согласованные условия/контакты владельца, интервал одинаковых запросов (30 мин Nordic/3 ч прочие регионы), общий лимит, прокси/приватность, интеграция отмены, транзакции и проверка live. Ограниченные редиректы не означают полное соответствие условиям. Android MBTiles renderer, GPS, полный restore, JNI, UI и 163 приоритетных материалов остаются открыты. Проверить и расширить матрицу.


## UNIFIED 011 — 2026-12-12
Next: provision official Android prerequisites without GitHub; complete durable failure/clock/revocation handling in candidate MET path, cache commit and consent lifecycle; provider-wide quota architecture/owner terms/contact, live network, MBTiles Android renderer, transactional restore isolation, 163 priority editorial reviews, UI/device and RuStore. Local per-process reservation is not sufficient to satisfy aggregate provider limits. No new design or editorial task marked complete.


## UNIFIED 012 — 2026-12-12
Next: integrate durable throttle failure recovery and lifecycle/consent gate (including revocation racing storage commit), provider owner terms/contact/aggregate quota, official Android environment, MBTiles Android renderer, transactional restore isolation, priority catalog reviews and UI/device tests. No production service activation.


## UNIFIED 013 — 2026-12-12
Следующий блок: Android build prerequisites, интеграция MBTiles, проверка rollback каталога на Android, durable cooldown/consent для MET, безопасное полное восстановление. Не выполнены редакционная проверка и UI в 013.
