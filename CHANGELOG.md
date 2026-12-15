# DALVETER · 016

Обновлены приветствие, главный экран, тёмная тема и пояснение «Данные и доступ» в профиле. Добавлены проверки смены темы, возврата, выбора даты и часового пояса. Подготовлены повторяемые команды диагностической сборки и JVM-тестов. При повторном аудите исключено повторное включение артефакта собственной сборки AGP в тестовый classpath. Зависимости и набор тестов сохранены.

---

# DALVETER · 015

Гражданские сумерки, длительность дня и выбор даты и пояса для России. Обновлены предупреждения энциклопедии, очистка кеша MBTiles и подписи масштабирования. Удалён неподтверждённый HTTP-Referer. Подготовлен диагностический APK без JNI.

# DALVETER · 014

Добавлены временный просмотр MBTiles, ограничение частоты обновления MET, проверки строк TMS/XYZ и обработка разреженных карт. Исправлена проверка JDK при JAVA_TOOL_OPTIONS. Версия приложения, подпись и идентификатор сохранены.

---

## История до 014

# DALVETER UNIFIED — CHANGELOG

## 001 — 2026-12-11
- Создан единый проект на LOCAL 094, сохранены исходные библиотеки дизайна и картографии вне APK.
- Проверено отсутствие повторного наложения LOGIC 091–094.
- Пять иконок нижней навигации подключены к настоящим Compose-кнопкам (17 PNG в density-папках).
- Согласованы поверхности обеих тем с визуальными токенами.
- Перенесён фильтр названий сохранённых мест из MAP 007; добавлены 12 исполняемых хостовых сценариев и JUnit-тест (не выполнен на Android).
- Добавлен явно включаемый режим отладочной сборки без JNI; release в таком режиме выключен, по умолчанию нативная сборка обязательна.
- Исправлено ложное объявление JNI-доступности через несовместимые альтернативные библиотеки.
- Добавлен новый тест в локальные проверки; сохранены отчёты и исходные логи.
- Не менялись идентификатор приложения, схема данных, GPS, существующий renderer и формат резервных копий.

## UNIFIED 002 — 2026-12-11
- Интегрировано 26 Android VectorDrawable из ASSETS FINAL (11 погодных и 15 действий), с фактическими ссылками из UI и цветом контента текущей темы. Прогноз и дневник отображают показатели с семантическими иконками; предупреждения и действия получили согласованное оформление.
- Единый сферический движок площади и периметра заменил прежнее плоское приближение. Совместимый localPolygonArea делегирует ему; до 500 вершин, поддержка перехода 180-го меридиана и полярных широт, диагностика ошибок. Ограничение: расстояние между любыми двумя вершинами ≤100 км. Результат доступен в редакторе и планировщике, без дублирующей панели навигации. Форматы данных не менялись.
- Перенесена логика TilePlanner из MAP 007: локальная оценка числа тайлов по минимальной дуге долгот, диапазону масштаба 8–16 и отступу 0,02°. Подключена к редактору маршрута и планировщику. Не загружает тайлы и не заменяет Mapsforge.
- 134 локальных сценария пройдены в текущем обновлении; отдельно 26 проверок векторов. Android сборка не выполнялась. GitHub не использован; 0 ₽.

## UNIFIED 003 — 2026-12-11
- 27 новых оригинальных векторных ресурсов ASSETS FINAL подключены к 15 категориям энциклопедии, 14 категориям снаряжения (с повторным использованием общих символов) и карточкам главной. Кнопки снаряжения используют ранее интегрированные иконки. Фото снаряжения не заменены иконками; новый fallback применяется только без загруженного фото; сброс состояния при смене пути предотвращает показ прежней картинки.
- Офлайн-расчёты восхода/заката, полярных состояний и приближённой фазы Луны в WeatherScreen. Расчётная дата солнечная, времена UTC. Никаких сетевых запросов, без прав доступа и миграций.
- Свежий прогноз из локального кэша используется до сетевого обращения. MET Norway и Open-Meteo изучены по официальным условиям, активация не выполнена. См. docs/UNIFIED_003_WEATHER_MAP_DECISIONS.md.
- Read-only host-инспектор MBTiles с ограничениями SQLite, проверкой координат TMS, сигнатур и дубликатов; 25 тестов на синтетических файлах. Не внедрён в Android и не рендерит карту.
- 227 локальных сценариев и 53 проверки ранее и вновь интегрированных векторов пройдены. Android не компилировался. 0 ₽.

## UNIFIED 004 — 2026-12-11
- Интегрировано 12 новых векторов, повторно использованы существующие; обновлены PlannerScreen, JournalScreen, SafetyScreen, BackupCenterSection, PersonalControlCenterScreen. Сохранены обработчики действий и доступные описания.
- Добавлена отдельная статистика шести календарных месяцев, включая нули; текущий фильтр вида учитывается, историческая статистика сохранена, будущие даты и конфликтующие ID исключены.
- ZIP reader выделен в чистый Kotlin-файл; физический лимит, лимит метаданных 64 МиБ, строгий UTF-8 для имён и JSON, отказ на некорректные чтения, HashSet вместо квадратичного поиска дубликатов манифеста. Не сохраняются неиспользуемые extra/comment. Публичный restore остаётся fail-closed.
- MBTiles: опциональная проверка до 32 растровых образцов с Pillow, ограничение 1024 px на сторону, проверка и декодирование, запрет sidecar-ссылок и проверка неизменности файла. Только host, не Android renderer.
- 319 локальных проверок (с возможным перекрытием наборов) + 65 векторных проверок; каталог 684 активных, 163 приоритетных, без новой редакционной проверки. Android не компилировался. Расходы 0 ₽.

## UNIFIED 005 — 2026-12-11
- GPX closed route round-trip preserves explicit return-to-start using namespaced extension and repeated endpoint; old unmarked short routes and deliberate repeated stops remain intact. Added five regression cases, 25 navigation checks passed.
- Weather cache rejects empty, malformed, unordered and oversized payloads; invalid legacy cache is bypassed, not deleted. Home preview uses same validation. 36 weather-cache checks passed. Weather screen adds manual check button and periodic freshness label; Android UI not compiled.
- MET Norway candidate adapter: offline request plan with terms/contact/consent guards, four-decimal coordinate truncation, expiry and Last-Modified planning; typed conversion from parsed GeoJSON with unit/range/identity checks and attribution. 28 synthetic host scenarios passed. No HTTP transport, real provider or developer consent configured.
- Catalog revision 30: six fungal scientific names verified against GBIF and structured taxonomy evidence added, scope limited to names. Safety, toxicology and Russia occurrence unverified. No full verification status assigned.
- 150 host tests passed across six suites; 65 existing vectors rechecked. General JVM suite timed out, not counted. No Android build, no GitHub, no expenses.


## UNIFIED 006 — 2026-12-11
- Погодная карточка главной показывает ближайший почасовой прогноз не дальше двух часов с явным временем и названием места; не выдаёт модельные значения за наблюдение. Повторно использованы две оригинальные иконки.
- MetResponsePolicy: синтетические HTTP 200/304/429/503, строгая привязка к координатам и валидатору, сроки кэша, повторная проверка согласия, ограниченный backoff. Сетевой транспорт и атомарное хранение валидаторов не подключены.
- Каталог Mapsforge: исключение повторной проверки одной карты, запрет удаления в ходе проверки, обработка прерванного состояния после перезапуска, снятие активной карты при отмене.
- 295 локальных тестов и 65 проверок векторов; общий JVM-набор 128/128 завершился. Android не компилировался. 0 ₽.


## UNIFIED 007 — 2026-12-11
- MET: optional HTTP validator metadata stored in forecast JSON; separate compare-and-set transition permits HTTP 304 to extend expiry only, preserving fetchedAt, payload and validator. Old records without metadata remain readable. Repository integration seam added; network remains off. 78 JVM scenarios, including 25 new transaction scenarios. Two Android persistence tests added but not executed; four stale test fixtures corrected.
- Mapsforge removal commits index before unlinking, attempts rollback if deletion fails; seven JVM tests. A process crash can leave an orphan file; no crash-proof cross-file transaction claimed.
- Offline center and Android permission panel use three additional original vectors; 68 vector checks. 380 host checks; no Android build, no GitHub, 0 ₽.


## UNIFIED 008 — 2026-12-11
- Added explicit map recovery scan and selected-file re-indexing, SHA-256, canonical UUID, size limits and symlink rejection; no auto activation or deletion.
- Added MET provider-wide persistent cooldown and offline planning seam; long Retry-After preserved rather than truncated at 24 h.
- Integrated 11 original vectors: 8 moon phases and 3 map actions.
- 430 completed local checks, 79 vector checks, 2 new Robolectric tests not run. No Android build.


## UNIFIED 009 — 12.12.2026
Restored and verified 008; new Android preflight/build scripts; isolated bounded HTTPS transport, gzip/deflate, correct MET expiry and stale display, ZIP peek safety, map orphan scan no-follow and cancellation, catalog revision 31 (2 scoped source reviews), 1 vector integrated. Android build and live services remain blocked. See docs/UNIFIED_009_BUILD_TRANSPORT_SAFETY.md.

## UNIFIED 010 — 2026-12-12
- Added bounded strict MET JSON reader, constrained same-endpoint redirects and real apparent temperature field. Candidate only, no live provider.
- Snapshot verification rejects unexpected generation siblings and rechecks manifest after data hashing; map prefix rejects impossible read sizes and scan propagates cancellation.
- Two original vectors integrated into knowledge back buttons and AI stop button; Android UI unverified.
- Catalog revision 32: one scoped cold-water safety source review; no full verification.
- 395 completed host/static test case executions, 82 separate vector checks; no Android build; 0 ₽.


## UNIFIED 011 — 2026-12-12
Added persistent local dispatch reservation and single-process MET request session, server retry persistence, and pre-I/O consent checks. Recheck map file attributes after scan prefix; bound snapshot/checkpoint read counts. 21 new host cases, 267 regression/static cases; 82 vector checks. No new UI resources, catalog revision unchanged. No APK.


## UNIFIED 012 — 2026-12-12
Added candidate end-to-end MET refresh pipeline and repository seam; HTTP throttle preservation after cancellation/revocation, process-level fail-closed on cooldown persistence failure, map root identity check. 20 new host scenarios; 308 completed host/static executions, 82 separate vector checks. No new UI/catalog changes or APK.


## UNIFIED 013 — 2026-12-12
Усилена проверка идентичности снимков и независимых ссылок, зафиксированы списки источников, добавлена защита удаления карт после записи индекса. 18 новых JVM-сценариев. Android не компилировался. 0 ₽.

## SUPER-LAB-010 — 13.12.2026
- Journal: SQLite guards for new inconsistent outing status/openSlot and photo/event ownership; previous rows preserved, host SQL regression tests.
- GPX: reject oversized foreign unmarked routes rather than silently inferring return.
- Weather: prioritize sample time in home preview.
- Offline preview: bounded grouping; encyclopedia: bounded top-30 candidate queue.
- 242 named host checks passed; Android/Room runtime, full offline gate and APK not executed. See docs/super-lab/010.md.

## SUPER LAB 011 — 2026-12-13
- Bounded backup JSON value count and numeric length; reject unpaired Unicode surrogates.
- Checkpoint path collision/portable path validation; verify opened base again before publication.
- Credential query/fragment and X-API-Key masking; AI source identity and timestamp checks.
- Bounded photo reads and nominal battery mAh/voltage conversion in field calculator.
- Host regression evidence: 435 named scenarios passed. Android assembly and emulator not run.

## SUPER LAB 012 — 2026-12-13
- Проверка покрытия учитывает даже субмиллиметровый разрыв на линии перемены дат; ненулевой участок без определённого азимута помечается как неизвестный.
- Импорт GPX проверяет тот же набор символов XML 1.0, что и экспорт.
- Учет хранилища распознаёт пересечения отсутствующих путей через существующие псевдонимы каталогов.
- Страница прогноза формируется без промежуточного полного списка; пустая страница 0/0; проверка наличия показателей не создаёт список.
- 211 локальных сценариев, включая 13 новых; ручная классификация 41 из 182 эвристических предупреждений. Android не запускался.
