# ARENA BUILD ENGINE — DALVETER

Постоянная инфраструктурная лаборатория (переживает смену VM: лежит на JuiceFS `/home/user`).
Создана 2026-12-21. Обновлять после каждого значимого изменения.

## 1. Реестр инструментов (проверенные версии и пути)

| Инструмент | Версия/путь | Статус |
|---|---|---|
| JDK | Zulu 17.0.21.1 (17.70.201) `/var/tmp/dalveter/lab/jdk-extract/zulu17.70.201-ca-jdk17.0.21.1-linux_x64` | ✓ `bin/java`, `javap`, `jcmd` (jcmd VM.metaspace/GC.heap_info/VM.native_memory проверены) |
| Gradle | 8.9 `/var/tmp/dalveter/lab/gradle-dist/gradle-8.9/bin/gradle` | ✓ (конфигурация задач, javac, тесты) |
| Android SDK | `/var/tmp/dalveter/lab/android-sdk` (build-tools 34.0.0, platforms android-35) | ✓ |
| Kotlin | 2.0.21 (K2), `kotlin-compiler-embeddable` + coroutines 1.6.4 из gradle-home | ✓ прямой K2JVMCompiler |
| Robolectric JARs | `/var/tmp/dalveter/lab/robolectric-sdks` (SDK [26],[27],[34],[26..35]) — `offline_inputs.py robolectric` → verified:true | ✓ |
| Рабочий worktree | `/var/tmp/dalveter/wt/base-f8dc` detached `f8dc7d312d63ab0385e71ed73fb45a1ba7d06940` | ✓ ext4 |
| GRADLE_USER_HOME | `/var/tmp/dalveter/gradle-home` (~298 МБ modules-2, prod-зависимости) | ✓ |

⚠️ `/var/tmp` НЕ переживает смену VM — после каждой VM восстанавливать по §6.

## 2. Проверенные конфигурации (лестница, выбирать автоматически)

Пол (`min_vm_avail`) и `cg_anon_max` связаны: `cg_max = 1465 − floor`. **floor=300 (решение пользователя 2026-12-21)** → `cg_max=1165`.

| Ступень | usable (Xmx×30/31) | Xmx | native | cg_peak | vm | Итог |
|---|---|---|---|---|---|---|
| A | 742 | 768 | ~280 | — | ≥441 | JVM Heap OOM (lowering) |
| B | 804 | 832 | ~230 | — | — | JVM Heap OOM (бэкенд) |
| C | 850 | 880 | ~213 | — | — | JVM Heap OOM (deep-copy) |
| D | 897 | 928 | ~188 | 1094 | 361–366 | JVM Heap OOM (deep-copy) |
| E | 929 | 960 | ~170 (direct48) | 1111 | 353 | guard-kill (floor360) |
| F | 943 | 975 | ~178 | 1133 | 313–315 | JVM Heap OOM (deep-copy, floor300) |
| **G (текущая)** | **967.7** | **1000** | est ~170 (cc24+direct48) | est ~1150 | est ~315 | запускается |

Константы прямого K2 (все ступени): `SerialGC, TieredStopAtLevel=1, CICompilerCount=2, ActiveProcessorCount=2, MaxMetaspaceSize=192m, Xss512k, MaxHeapFreeRatio=30/MinHeapFreeRatio=10, NativeMemoryTracking=summary, TrimNativeHeapInterval=3000, MaxDirectMemorySize=48m, MALLOC_ARENA_MAX=2, MALLOC_MMAP_THRESHOLD_=65536`, env без `JAVA_TOOL_OPTIONS`.

## 3. Как запускать (пошагово)

```bash
# 0) превильт: НЕТ java, выход пуст
python3 -c "import os;print([p for p in os.listdir('/proc') if p.isdigit() and open(f'/proc/{p}/comm').read().strip()=='java'])"
find /var/tmp/dalveter/wt/base-f8dc/app/build/tmp/kotlin-classes/debug -type f | wc -l   # должно быть 0
# 1) компиляция (guard: floor/cg заданы внутри run_k2_prod.py)
python3 /var/tmp/dalveter/lab/run_k2_prod.py          # ← запускать ТОЛЬКО через start_process отдельным ответом
# 2) мониторинг (каждые 60–120с, лёгким bash)
grep -E '^\[GUARD' /var/tmp/dalveter/runs/prodK2.log | tail -8
# 3) после успеха: javac через Gradle с -x compileDebugKotlin (см. §5)
```

Артефакты прогона: `/var/tmp/dalveter/runs/prodK2.{log,summary.txt}`, `prodK2-gc.log`.
**ВСЕГДА копировать в `/home/user/.cache/dalveter-runs/` ДО очистки.**

## 4. Guard (память)

`/var/tmp/dalveter/lab/gradle_guard2.py <wd> <log> <summary> <cg_max> <floor> <env.json> -- <cmd...>`:
чтение `/proc/meminfo` + `memory.stat` через предоткрытые fd БЕЗ fork, строка `[GUARD Ns] roles cg_anon vm_avail` каждые 5с с flush, kill при `cg>max OR vm<floor`, финальный sweep всех `java` (кроме self/jcmd), summary с числом `.class`/APK. jcmd-диагностика на 45с и 65с (`VM.metaspace`, `GC.heap_info`, `VM.native_memory summary`).

## 5. После первой успешной компиляции (следующие шаги)

1. `:app:compileDebugJavaWithJavac -x :app:compileDebugKotlin` через Gradle (guard, floor300): javac 5 java-файлов, классpath = kotlin-classes + R.jar + deps.
2. KSP уже UP-TO-DATE (generated java на месте).
3. Тесты: `compileDebugUnitTestKotlin/JavaWithJavac` с `-x :app:compileDebugKotlin` + оба init-скрипта, `--offline`, `unshare -rn` + `/usr/bin/ip link set lo up` (0 внешних маршрутов), worker 512m, forkEvery=32.
4. lintDebug отдельно.
5. ИНКРЕМЕНТАЛЬНАЯ компиляция заработает только после ПЕРВОЙ успешной полной (up-to-date history) — беречь `app/build`!

## 6. Восстановление среды после смены VM (чек-лист)

1. JDK/Gradle/SDK/robolectric: если `/var/tmp/dalveter/lab` пуст — распаковать из `/home/user/.cache/dalveter-lab/` (оригиналы toolchain).
2. worktree: `git -C /home/user/dalveter worktree add /var/tmp/dalveter/wt/base-f8dc f8dc7d312d63ab0385e71ed73fb45a1ba7d06940`
3. gradle-home: если пуст — прогреть prod-зависимости (`--offline` точечно) или восстановить из бэкапа.
4. Скрипты guard/runner/env: лежат в `/var/tmp/dalveter/lab/` — ПЕРЕСОЗДАТЬ из копий `/home/user/dalveter-infra/scripts/` (если там есть).
5. Проверить `offline_inputs.py robolectric "$DV_ROBOLECTRIC_DIR"` → verified:true.

## 7. Резервный сценарий сборки (если локально невозможно)

- GitHub Actions: репозитории `turrope13/DALVETER` и `DALVETER-test-builds`; публичные репозитории → Actions бесплатны (безлимит для public). Требуется push-доступ (токен) — проверять наличие, НЕ раскрывая.
- Мастер-копия: Drive-папка `14MVj2fcbgc5x2cQTC6-toB2HL7n04X4C`.
- Зеркало зависимостей: `DALVETER_CI_MAVEN_MIRROR=1` (в env сборок).
- Артефакты/квитанции: `/home/user/.cache/dalveter-runs/`, git bundle под `/home/user/`.

## 8. Ограничения (обязательные)

0 ₽; без платных API/кредитов; без Work/Codex/DroidBridge/**Figma**; без обхода региональных ограничений; без раскрытия токенов; main не менять без согласования; непроверенные релизы не публиковать; результаты не выдумывать; `NOT_RUN ≠ FAIL ≠ PASS`; APK/AAB/release запрещены (packaging блокируется init-скриптами).
