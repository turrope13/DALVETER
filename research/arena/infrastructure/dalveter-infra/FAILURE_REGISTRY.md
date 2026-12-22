# DALVETER — Реестр известных ошибок сборки (ARENA BUILD ENGINE)

Дата создания: 2026-12-21. Цель: чтобы другой ИИ НЕ повторял уже решённые проблемы.
Все эксперименты проведены на worktree `/var/tmp/dalveter/wt/base-f8dc` (detached `f8dc7d31`), RAM VM ~1982 МиБ, cgroup `/user` max 1854 МиБ, swap отсутствует.

## 1. Таксономия сбоев (как различать по логам)

| Тип | Маркер в логе | Причина | Лечение |
|---|---|---|---|
| **JVM Heap OOM** | `exception: java.lang.OutOfMemoryError: Java heap space` + спираль `Pause Full (Allocation Failure) X→X(cap)` | живой набор K2/Compose ≥ ёмкости кучи | увеличить usable-кучу в рамках пола; НЕ лечится GC-флагами |
| **StackOverflowError** | `exception: java.lang.StackOverflowError` в FIR/IR-рекурсии | `-Xss` слишком мал (256k не хватает K2) | `-Xss512k` (проверено) |
| **Metaspace OOM** | `OutOfMemoryError: Metaspace` | НЕ ВСТРЕЧАЛСЯ: фактический metaspace компилятора всего **~52–53 МБ** (cap 192 never binds) | не нужен |
| **cgroup OOM** | `memory.events` `oom_kill` +1, `daemon disappeared unexpectedly` | Gradle-демон ВМЕСТЕ с компилятором в одном heap/in-process превысил 1854 МиБ | in-process сборки ЗАПРЕЩЕНЫ; только out-of-process/прямой K2 |
| **Системная нехватка / stall** | `VM_avail` ~115–128 МБ → минуты direct-reclaim, виснут bash/мониторы | cache исчерпан, free≈0 | guard резает на пороге ДО зоны; пол360/300 — рабочие, стalling НЕ было ни разу после внедрения guard'а |
| **Guard-kill (защита)** | `GUARD_KILLED at Ns (... vm_avail=...)` | cg_anon > cg_max ИЛИ vm_avail < floor | это РАБОТА защиты, не сбой сборки; смотреть причину в строке |
| **Ошибка конфигурации** | `Unknown command-line option`, `SDK location not found`, guard ложный килл | парсинг аргументов, env, баги guard'а | исправлено (см. §3) |

## 2. Хронология попыток (все фактические)

| # | Время UTC | Конфигурация | Фаза | Тип сбоя | Дл. |
|---|---|---|---|---|---|
| 1 | 17:14 | step1 in-process Xmx1024/Meta320 | kspDebugKotlin | Metaspace-давление, убита нами | 164с |
| 2 | 17:21 | compileAB in-process Xmx768/Meta480 | compileDebugKotlin | **cgroup OOM** (oom_kill 1) | 322с |
| 3 | 17:25 | compileProdThenTest Xmx640/Meta336 | compileDebugKotlin (material-icons) | **JVM Heap OOM** | 88с |
| 4 | 17:38 | compileProdThenTest2 in-process Xmx960 | compileDebugKotlin | **cgroup OOM** (oom_kill 1→2) + stall vm≈115 (~6 мин) | 474с |
| 5 | 17:42 | prodOop1 Gradle out-of-process Xmx1024 | старт compileDebugKotlin | guard-kill (vm 218/cg 1252) + **сирота K2** (не добита) | 23с |
| 6 | 17:45 | prodOop2 Gradle wrap | конфигурация | ложный kill guard'а: **баг единиц** `memory.stat` (байты/1024) | 0с |
| 7 | 17:58 | probe прямой K2 Xmx768 Serial | Compose lowering (DurableKeyTransformer) | **JVM Heap OOM** (живой 742/768) | 300с |
| 8 | 18:30 | direct v1 Xmx832 **Xss256k** | FIR resolve | **StackOverflowError** (мой Xss) | 30с |
| 9 | 18:40 | direct v2 Xmx832 Xss512k | бэкенд `IrInlineUtils.moveBodyTo` | **JVM Heap OOM** (804/832 cap) | 157с |
| 10 | 18:51 | direct v3 Xmx880 | `ComposerTypeRemapper` deep-copy | **JVM Heap OOM** (850 cap) | 129с |
| 11 | 18:59 | direct v4 Xmx940 | — | guard-kill: cg 1106>1105 (native оказался 17 МБ выше оценки) | 59с |
| 12 | 19:05 | direct v5 Xmx928 | `DeepCopyIrTreeWithSymbols` | **JVM Heap OOM** (897 cap, живой 884↑) | 108с |
| 13 | 19:13 | direct v6 Xmx928 + NMT | — | guard-kill vm 358<360; **получен NMT-расклад** | 71с |
| 14 | 19:18 | direct v7 Xmx960 + trim/mmap-пороги | — | guard-kill vm 348: trim НЕ берёт (in-use память) | 58с |
| 15 | 19:26 | direct v8 Xmx960 + MaxDirectMemory=48m | — | guard-kill vm 353; direct-cap срезал ~55 МБ, но суммы не хватило | 60с |
| 16 | 19:31 | v9-old (гонка patch/launch) | — | остановлена нами + сирота убита вручную | — |
| 17 | 20:18 | direct v9 Xmx975 floor300 | `ComposerTypeRemapper` | **JVM Heap OOM** (943/943.5 cap) | 109с |
| 18 | 20:31 | direct v10 Xmx1000/cc24 floor300 | — | guard-kill vm296: **шум мониторинга (python в cgroup) + внешний провал −19**; конфиг здоров (GC 966→740) | 68с |
| 19 | 20:37 | direct v10b Xmx1000/cc24 + debounce | `shallowCopyCall` (Compose deep-copy) | **JVM Heap OOM** — стена **>966.7** usable | 116с |
| 20 | 20:42 | direct v11 Xmx1015 usable984.6 | — | floor-kill vm296 при cg1148: **cache-dip −20** (MemAvailable dynamics); стена НЕ достигнута (живой 817 рос) | 78с |
| 21 | ~21:00 | **среда: рестарт контейнера платформы** (`up 4 min`) | — | **потерян весь `/var/tmp/dalveter`** (worktree, lab, JDK/Gradle/SDK, runs, gradle-home); спасено JuiceFS-копиями: 35 квитанций + 5 скриптов; восстановление: `worktree prune` + `add --detach` = 1.4с; CI-файлы пережили на ветке | — |
| 22 | 05:2x | **баг инструмента: маскировка ошибок пайпом** | `if git apply -3 … \| tail` → exit=tail=0 | конфликт apply не обнаружен → **маркеры `<<<<<<<` закоммичены и запушены** (run 50980320048=failure); выявлено `git grep '^<<<<<<<'`; исправлено ручным merge + amend + force-push (f4e1485d4). Правило: **никогда `cmd \| tail` в условии** — только `if cmd; then` с перехватом rc | — |
| 23 | 05:2x | баг метододики: двухточечный diff на всём app/ от старого донора | `diff f8dc donor -- app/` = 187 файлов / −8994 строк | накат СТЁР бы 3 дня работы f8dc; откачено `reset --hard` ДО коммита; правило: **файловый two-dot только как тест «уже в базе?», накат — трёхточечным патчем донора** | — |

**Metaspace OOM: 0 случаев. cgroup OOM: только in-process (№2,4). Stall: только до guard'а (№4). После guard'а — ни одного зависания.**

## 3. Исправленные баги инструментов (НЕ повторять)

1. **Единицы `memory.stat`**: `anon` в БАЙТАХ → делить на `1048576` (не 1024). Иначе ложный kill в 0с. Исправлено в `gradle_guard2.py`.
2. **Guard убивал сам себя**: `java_procs()` матчил собственный `sys.argv` (содержит команду ребёнка `.../bin/java ... K2JVMCompiler`). Фикс: главный критерий `comm=='java'` + `pid != getpid()` + исключение `jcmd`. Финальная зачистка теперь не съедает summary.
3. **Сирота K2 переживала guard** (prodOop1): поиск по обрезанному cmdline + killpg по чужой сессии. Фикс: kill по явным PID через `comm=='java'`; перед прогоном всегда проверять `/proc` на java.
4. **Парсинг CLI**: пробелы внутри `-Dorg.gradle.jvmargs=...` рвали аргументы → только записанные bash-файлы/Python argv.
5. **`stop_process` не добивает** `start_new_session`-ребёнка: после stop — всегда ручной sweep java по PID.
6. **Гонка patch/launch** в одном ответе: запуск обогнал запись скрипта. Правило: патч и `start_process` — в РАЗНЫХ ответах (или assert-проверка в launch).
7. **`-Xss256k` → SOE**: K2 требует ≥512k.
8. **GC-флаги не складываются**: разные GC в `JAVA_TOOL_OPTIONS` и CLI → фатально. Сейчас GC не задаётся явно (G1 по умолчанию в Gradle-окружении; в прямом K2 — Serial явно, в одном месте).

## 4. Законы памяти среды (проверенные)

- `vm_avail(MemAvailable) ≈ 1465 МБ − cg_anon_MB` (cg_anon из `/sys/fs/cgroup/user/memory.stat`, байты→МБ).
- **slop Serial**: фактическая ёмкость кучи = `Xmx × 30/31` (≈0.966·Xmx) — slop НЕ коммитится, НЕ считается в cg_anon. Проверено: 742/768, 804/832, 850/880, 897/928, 929/960, 943/975.
- Нативная надстройка прямого K2 конца прогона ≈ **170–190 МБ** = metaspace ~55 + class ~7 + code cache ~33 (cap) + symbol ~25 + GC/thread ~6 + direct ≤48 + malloc ~10. NMT-снимки: `jcmd <pid> VM.native_memory summary`, `VM.metaspace`, `GC.heap_info`.
- `TrimNativeHeapInterval` и `MALLOC_MMAP_THRESHOLD_` НЕ сокращают in-use натив (проверено — не помогает).
- Градиентный рост native 45→56с (~+80…100 МБ) — феномен фазы FIR/начала lowering; стабилизируется к ~70с.

## 5. Живой набор компиляции (важнейший факт)

K2 + Compose-плагин (478 `.kt`, глубокое копирование IR в `ComposerTypeRemapper`/`DeepCopyIrTreeWith*`):
**живой набор ≥ 943 МБ** (v9), фаза OOM — между Compose-lowering и бэкендом. Потолок не найден. In-process НЕВОЗМОЖЕН (AGP+Gradle ≈230 live + компилятор). Gradle-обвязка (client+daemon) ≈476 МБ RSS — не влезает рядом → **прямой запуск K2 с точными аргументами KGP (`.compiler.options`) — единственный рабочий путь**.

## Урок 24 (ЭТАП003, CI v2.2–v2.5): receipt-канал как диагностический стенд
- Квитанция v2.2 дала диагноз (3 FAIL, lint warnings), v2.3 — `--continue` и XML-парсинг lint (errors=0), v2.4 — `testLogging.showStandardStreams=true` (MAP-FIXTURE/MAP-POINTER в градле-логе), v2.5 — компакт SemanticsConfiguration-блобов + контекст-строки дерева.
- Ключевые поля (`tags=`, `keyToIndex=`) обрезались лимитом `l[:280]` — фильтр маркеров обязан сохранять хвост строки и ~40 строк контекста после MAP-*.

## Урок 25 (корневая причина двух Starter-FAIL): Robolectric LEGACY Path.op
- Симптом: `performClick` по toolbar-кнопке в default/LEGACY не открывает диалог (timeout 5000ms), NATIVE проходит; при этом `performSemanticsAction(OnClick)` открывает (tags=1/1) → композиция и Lazy-вставка в порядке, «умирает» только жест.
- Дерево: оверлеев нет, OnClick в семантике есть, тач внутри touchBounds (iInside=1). Жесты в LEGACY в целом работают (AiAssistantDraftUiTest — 15 тестов/26 кликов PASS) → точечная причина.
- Причина: заголовок PlacesScreen — `Surface(shape = RoundedCornerShape(bottomStart=12.dp, bottomEnd=12.dp))` (НЕОДНОРОДНЫЕ углы). В Robolectric ≤4.15 `ShadowLegacyPath` не реализует `Path.op` → hit-test/clip кликабельного внутри irregular-shape рушится (robolectric#9595, фикс PR #10288, merged 21.06.2025; релиз 4.15 = 19.06.2025 — фикс впервые в 4.16).
- Фикс: `gradle/libs.versions.toml` robolectric 4.14.1 → **4.16.1** (CI не offline → android-all качается с Maven Central). Default-тесты остаются LEGACY — сравнение Default/Native честное, Starter* не тронуты.
- Сопутствующие флаки (наблюдались в разных прогонах): `DalveterLaunchTest#allDestinationsAndBackStack` (Selected=true), `JournalVisualMatrixTest#pausedLight` (SQLiteDatabase :memory: re-open) — отслеживать, не путать с детерминированными FAIL.

## Урок 26 (ЭТАП003): ShadowLocationManager доставляет через executor → нужен idle()
- `simulateLocation` → `LocationTransport.invokeOnLocations` → `executor.execute(...)` = пост в main-looper, НЕ инлайн. Тест, который ждёт эффект через `waitUntil`, должен сделать `shadowOf(Looper.getMainLooper()).idle()` ПОСЛЕ simulate (цикл-1 донорского WeatherGpsForegroundUiTest делал, цикл-2 — нет → timeout writes>=1 при listeners=1). Диагностика: GPS-PROBE (nanos-таймлайн + control-доставка) — контрольный listener с явным idle проходил, что и локализовало проблему в доставке, а не в политике/продукте.

## Урок 27: hasVisualOverflow/didOverflowWidth — ложный срабататель Compose
- Симптом: `Text overflow` при lines=1, size=156≤maxWidth=360, softWrap=true, ellipsized=false, maxHeight=Infinity — флаг true при полностью влезающем тексте. Известный баг (muviss-kmp#1240, 04.12.2026: intrinsic 193≤252, lineCount=1, didOverflowWidth=true).
- Фикс в тесте: вместо прокси-флага — прямые проверки усечения: `multiParagraph.width > constraints.maxWidth` (интринсик за границей), `getLineEnd(last, visibleEnd=true) < text.length` (обрезанная последняя строка), `didOverflowHeight`. Зубцы сохранены (реальное усечение ловится), ложное срабативание устранено.

## Флак #3 (подтверждён рераном): BundledLayersAttachedSourceUiTest
- 4be00f1cc: единственный ComposeTimeout 10s (ATTACHED_BEFORE-блок, NATIVE MapView/TileRendererLayer) → реран 447259c2e (пустой коммит, та же конфигурация): **0 failures** — флак подтверждён. Регестр флаков: DalveterLaunchTest, JournalVisualMatrixTest, BundledLayersAttachedSourceUiTest (все — timing/БД/рендер).

## Флаки #4 и #5 (классификация по прогонам)
- **#4 StarterMapRootPointerProbeTest#defaultRootProbe** — «LayoutNode should be attached to an owner» (40b70667f, единственный раз) → прогон 16af4ff62: прошёл → флак (dispose-гонка), не корреляция с gear-портом.
- **#5 WeatherCityPilotReadingsUiTest ×3 — AppNotIdleException «infinite composition loop» 60s** (b44503fe3) — ВСЕ 3 метода класса, хотя в 16af4ff62 (та же продукция, менялся только Home-тест-файл) прошли → реран 64f5dbd25 для классификации. Если подтвердится — класс-уровневый флак (idling при fontScale=2), лечить только при повторении.
- Правило: классовые вспышки (все методы сразу) после единственного файла-изменения в ДРУГОМ классе = подозрение на флак/order, не на регрессию; пустой re-run коммит = дешёвая классификация (dispatch API без auth недоступен → 401).

## Урок 28: литерал `[skip ci]` в ЛЮБОМ месте сообщения коммита гасит весь push-ран
- Коммит-цитата `"...donor [skip ci] tests..."` → GitHub не создал ран вообще (push принят, ветка обновлена, Actions молчит >11 мин). Проверка перед пушем: `git log -1 --format='%B' | grep -c 'skip ci'` = 0. Лечение: `git commit --amend --allow-empty` (пустой коммит требует флага) + `--force` (нет in-progress рана).

## Порт aec31872 (planner dirty-dismiss) откачен — вис на Initial-композиции
- Симптом: PlannerDirtyDismissUiTest 3/3 AppNotIdle 60s, воспроизводится ×2 прогона (7541fe40e, 4ac317440). Стек из XML-текста <failure> (новый экстрактор): ВСЕ методы виснут на `setContent { editor() }` (PlannerDirtyDismissUiTest.kt:60/:50) — диалог не сходится до первого кадра, до ЛЮБЫХ действий.
- Дискриминатор: PlannerScopedSaverRestoreUiTest (тот же `rememberScopedPlannerDraftValue`, синтетический harness) — ПРОХОДИТ → премитив сейверов 676008a0 ок; подозрение на блок aec31872 (SHA-fingerprint remember + originalFingerprint rememberSaveable + двойной AlertDialog) либо на f8dc-диалог в E2E (раньше не композился ни в одном тесте).
- Решение: откат 8d41b8998 (f0e5c3528) — кандидат должен вернуться в зелень; 676008a0 ОСТАВЛЁН (тесты зелёные). Donor-тесты были [skip ci] — донор их никогда не гонял.
- Инструмент (остаётся): экстрактор кадров `at ru.dikora` (макс 3) из XML failure-текста + TestExceptionFormat.FULL — локализует любой будущий AppNotIdle.
