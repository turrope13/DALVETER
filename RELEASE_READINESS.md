# DALVETER · 016

Контрольная версия для продолжения разработки. Выпуск заблокирован. Нет штатного результата assembleDebug, Android Lint, установки и приёмки Android, штатного release и правовой готовности. Материалы в docs/rustore остаются черновиками. См. RELEASE_CHECKLIST.md.

---

# DALVETER · 015

Диагностический APK проверен по структуре и подписи. Тесты устройства, полная сборка и выпуск остаются открытыми.

# DALVETER · 014

Выпуск заблокирован. См. KNOWN_LIMITATIONS.md, RELEASE_CHECKLIST.md и docs/rustore. Сертификаты не создавались. Подписания и публикации не было.

---

## История до 014

# Готовность к выпуску

**Статус: не готово, выпуск заблокирован.** Процент не рассчитывается: нет подтверждённой Android-сборки и согласованной измеримой полной матрицы функций.

- Целостность исходников: подтверждена.
- Первая интеграция графики: внесена в Android-код; визуально на устройстве не проверена.
- Карты: существующий Mapsforge сохранён; фильтр имён подтверждён на JVM; полная интеграция MAP 007, реальный GPS и тайлы не проверены.
- Энциклопедия: структурная проверка пройдена; 684 активных, 396 требуют проверки, 288 частично проверены, 371 без HTTPS-источника, 438 без структурированного подтверждения, 14 с обложками, 163 приоритетных, 45 частично проверенных без даты; редакционная проверка не выполнена.
- Тесты: 166 сценариев хоста и отдельно 4772 ссылки на ресурсы; Android UI, JNI, полноформатное восстановление и реальный прогноз не подтверждены.
- APK: отсутствует; SDK/NDK/Gradle не обнаружены, DNS официальных источников не работает в контейнере; llama.cpp отсутствует в исходниках.
- Расходы: 0 ₽. Публикация не выполнена.

## UNIFIED 002
Статус прежний: выпуск заблокирован. В текущем этапе 134 локальных тестовых сценария и отдельно 26 проверок векторов пройдены. Погодные и картографические UI-компоненты обновлены в исходниках, сферическая площадь и оценка тайлов проверены на JVM. Полный редизайн, Android-компиляция и тестирование устройства, реальные карты/MBTiles, погодный поставщик, нативный ИИ и восстановление не подтверждены. Процент готовности не выставляется. Расходы 0 ₽.

## UNIFIED 003
Выпуск заблокирован. Пройдены 227 локальных тестовых сценариев и 53 проверки векторных ресурсов; каталог без структурных ошибок, без новой редакционной проверки. Интеграция дизайна продолжается, новый экран Солнца/Луны присутствует в исходниках, не проверен на смартфоне. MBTiles только host-проверка; реальная карта и рендерер отсутствуют. Погодный источник не активирован; SDK/Gradle/NDK не обнаружены. APK, Lint, UI, реальные GPS/тайлы, JNI и полное восстановление не подтверждены. Процент не выставляется; 0 ₽.

## UNIFIED 004
Выпуск заблокирован. 319 хостовых проверок в 9 наборах, 65 проверок векторов; новый ZIP reader и календарная аналитика протестированы локально, полный Android-аудитор, новый интерфейс и рендеринг не проверены. MBTiles-выборка — диагностика на синтетических SQLite-файлах с реальными PNG/JPEG, не карта России. Погода не активирована, JNI и полноценное восстановление не подтверждены. SDK/Gradle по-прежнему не обнаружены; APK отсутствует. Каталог проверен структурно, не редакционно. Процент не выставляется. Расходы 0 ₽.

## UNIFIED 005
Выпуск заблокирован. Пройдены 150 локальных проверок и 65 проверок векторов; общий JVM-набор завершился по тайм-ауту, итог не подтверждён. GPX и погодный кэш проверены на JVM; интерфейс Android и внешние GPX-приложения не проверены. MET Norway только адаптер без транспорта, без отправки данных и без принятия условий. Каталог ревизии 30: шесть таксономических проверок, не проверены токсичность, ареал и съедобность; 163 материала приоритетны. SDK/NDK/Gradle не обнаружены, APK, JNI, карты и восстановление на устройстве не подтверждены. Процент не выставляется, расходы 0 ₽.


## UNIFIED 006 — 2026-12-11
Выпуск заблокирован. 295 локальных сценариев и 65 ресурсных проверок завершились; общий JVM-набор 128/128. Политика HTTP проверена синтетически, реальная сеть отсутствует. Android SDK/Gradle, APK, UI/Lint, GPS/MBTiles, JNI, полное восстановление, редакционная проверка и визуальное соответствие не подтверждены. Процент не выставляется; 0 ₽.


## UNIFIED 007 — 2026-12-11
Выпуск заблокирован. 380 локальных сценариев и 68 проверок векторов прошли (наборы могут пересекаться). Новый путь сохранения MET и удаления карт присутствует в исходниках, но не проверен Android-сборкой. SDK/NDK/Gradle, APK, UI/Lint, GPS/MBTiles, JNI, реальная погода, полное восстановление и редакционный аудит 163 приоритетных материалов не подтверждены. Процент не выставляется; 0 ₽.


## UNIFIED 008 — 2026-12-11
Release still blocked. 430 completed local scenarios and 79 static vector checks. Manual map recovery and new moon/map icons are present in Android sources; Android runtime not verified. MET cooldown preparation only; full consent, transport, live availability and Android persistence pending. SDK/Gradle, APK, native AI, MBTiles render, full backup restoration, editorial review of 163 priority items and UI/accessibility not confirmed. No readiness percentage; 0 RUB.


## UNIFIED 009 — latest status
NOT READY. SDK/NDK/Gradle distribution and local llama.cpp absent; official host DNS fails. Build, install, UI, native, end-to-end restore, live MET and MBTiles renderer not confirmed. Catalog 684 active, 163 high-risk queue, 2 additional scoped evidence records. See BUILD_REPORT.md and TEST_REPORT.json. No percentage.

## UNIFIED 010 — 2026-12-12
**Не готово к публикации.** В этой версии подтверждены 395 хостовых/статических сценариев (с возможным перекрытием) и 82 отдельные проверки ресурсов. Android SDK, Gradle distribution/cache, NDK, emulator и llama.cpp недоступны; сборка, установка, Lint, JNI, производительность, UI и реальные карты не проверены. MET не активирован; полное восстановление остаётся fail-closed. 684 активные статьи, 389 требуют проверки, 295 частично проверены, 163 приоритетны. Процент не выставляется. Расходы 0 ₽.


## UNIFIED 011 — 2026-12-12
NOT READY. 288 completed host/static cases; 82 vector checks. Local weather session tested with synthetic connections only. No Android build, install, UI, native, real network, real MBTiles renderer, full restore or device performance evidence. No percentage. 0 RUB.


## UNIFIED 012 — 2026-12-12
012 remains not release-ready. Candidate forecast pipeline checked on JVM with synthetic connections and memory storage only; Android repository integration, real network and persistence not verified. Build, restore, map renderer and device performance remain blocked/unverified.


## UNIFIED 013 — 2026-12-12
Не готово к выпуску: Android build/install/device, live weather, MBTiles renderer, полное восстановление, JNI, UI и performance не подтверждены. Локальные проверки не доказывают Android работоспособность.
