# DALVETER ENGINEERING SKILLS (ЭТАП015 §5-6)
Формат — как в research/agent-lab/SKILLS_LIBRARY.md (Purpose/Entry/Sequence/Checks/Errors/Tools/Output).
Источники: Kotlin/kotlin-agent-skills (Apache-2.0), haidrrrry/compose-kotlin-agent-skills (MIT, banned-antipatterns v2.2.0),
встроенные проверки precheck V5. Механически НЕ применяются: каждое правило сверяется с архитектурой DALVETER
(наш стиль = MVVM + StateFlow, не strict MVI; AGP/Kotlin версии НЕ обновлять механически — §19).

## E01. kotlin-compose-ci-safety
- **Purpose**: устранить главные источники падений CI и багов UI до отправки в ран
- **Entry**: изменение Kotlin/Compose файла
- **Sequence**: banned-antipatterns чеклист → сверка с фактическими API версий (libs.versions.toml) → precheck
- **Checks/criteria**:
  1. State: `_state.update { }` вместо `_state.value =` (атомарность) — StateFlow-мутации в VM
  2. Сбор: `collectAsStateWithLifecycle()` в Composable (батарея); `collectAsState()` только для не-Android-контекста
  3. Экранное состояние — в ViewModel (StateFlow), не в `remember { mutableStateOf }` (выживает rotation)
  4. Строки: `stringResource(R.string.*)`, без хардкода в UI
  5. Списки: `items(list, key = { it.id })` + contentType; сортировка ДО items (не внутри)
  6. Корутины: `viewModelScope`, без `GlobalScope`; без `runBlocking` на main
  7. Room: без `fallbackToDestructiveMigration()` в проде — явные Migration (§12 data integrity)
  8. Modifier-порядок: padding → clip → background → clickable
  9. Nav-args: примитивы/id, не целые объекты (process death)
- **Known errors**: не вводить strict MVI/Hilt/Navigation3, если в проекте уже своя архитектура — противоречие = НЕ применять (§6)
- **Tools**: precheck.py; grep-сигнатуры по HEAD перед правкой; сверка версий в gradle/libs.versions.toml
- **Output format**: changed files → precheck PASS → targeted CI

## E02. version-exact-api
- **Purpose**: не подставлять API новых версий в существующий проект (§9 Kotlin Documentation Engine)
- **Entry**: намерение использовать «новый» API (Kotlin/Compose/Room/AGP)
- **Sequence**: прочитать libs.versions.toml → найти сигнатуру в этой версии (исходники в ~/.gradle кэше или docs)
  → если сигнатуры нет — использовать существующий путь → фиксировать в отчёте
- **Checks/criteria**: Kotlin/AGP/Compose/Room/KSP/SDK версии НЕ меняются без отдельного задания (§19)
- **Known errors**: collectAsStateWithLifecycle требует lifecycle-runtime-compose в classpath — проверить зависимость;
  Material3-компоненты из «2026 библиотек» могут отсутствовать в BOM 2024.12.01
- **Tools**: libs.versions.toml, grep по gradle/libs, ctx_query.py search
- **Output format**: версия подтверждена → код; не подтверждена → BLOCKED в отчёте

## E03. room-sqlite-integrity
- **Purpose**: безопасные миграции/транзакции/индексы (§12 Room & SQLite Engine)
- **Entry**: правка Entity/DAO/миграции
- **Sequence**: схема (экспорт) → DAO-запросы → индексы → миграция (auto vs explicit) → EXPLAIN на тестовой базе
- **Checks/criteria**: version+1 у миграции; тест миграции (Room testing); foreign keys; без SQL-конкатенации
  (параметризованные запросы); cancellation поддержана; работа только с ТЕСТОВЫМИ базами (§12)
- **Known errors**: destructive fallback; пропущенный индекс на FK-колонке; DAO без @Transaction при нескольких запросах
- **Tools**: Room schema exports, sqlite3 CLI (тестовые db), ctx_query для поиска DAO
- **Output format**: migration test PASS → precheck → CI

## E04. native-jni-cmake
- **Purpose**: стабильность JNI/NDK/CMake (§13 Native C++ Intelligence Engine)
- **Entry**: правка C++/JNI/CMake
- **Sequence**: compile_commands.json (host) → clangd-диагностика → JNI-сигнатуры (Java/Kotlin ↔ C++) →
  ABI/ARM64 → управление памятью (Release/области) → отмена/потоки → CMake-версии
- **Checks/criteria**:JNIEnv не хранится между вызовами; local refs освобождаются; NULL-проверки;
  потокобезопасность (mutex для KV-cache); пин llama.cpp НЕ трогать (§24); отдельно host vs Android toolchain
- **Known errors**: утечка GetStringUTFChars; вызов Java из не-JNIEnv-потока; CMake: ABI-фильтр без arm64-v8a
- **Tools**: clangd (host), grep javap-сигнатур, check-native-jni.sh
- **Output format**: diagnostics 0 → precheck → CI

## E05. token-context-discipline
- **Purpose**: минимальный контекст задачи (§32-34 token-lab)
- **Entry**: начало задачи
- **Sequence**: ctx_query (search/sym) → прочитать только нужный диапазон → SKILLS-карточка по запросу (не вся библиотека)
  → коммит/отчёт
- **Checks/criteria**: не читать весь файл, если хватает symbol→range; бенчмарки: ratio<1 = net gain, иначе passthrough (§6)
- **Known errors**: полный checkout больших файлов «на всякий случай»; копирование чужих инструкций без проверки
- **Tools**: ctx_query.py, SKILLS-карточки по триггеру
- **Output format**: задача выполнена с зафиксированным объёмом прочитанного контекста

## Coverage map (§6: 35 направлений vs библиотеки)
- Процессные 01-20 → research/agent-lab/SKILLS_LIBRARY.md (без дублей)
- Кодовые E01-E05 → этот файл (первый приоритет §41-D)
- Остальные направления (Maestro/Perfetto/RuStore/DepMgmt...) → карточки добавляются ПО МЕРЕ РЕАЛЬНОЙ задачи,
  а не списком (§35: не тратить этап на настройку инструментов)
