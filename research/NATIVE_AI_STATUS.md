# NATIVE AI — фактический статус проверки (ЭТАП008 §7)

Workflow: `.github/workflows/dalveter-ai-studio-native-parity.yml` (успешный прогон `1cd28c5fa`, ЭТАП007).
Что он **фактически выполняет**: (1) `scripts/ci/test-native-verification.sh` — хостовые тесты ELF-верификатора (16KB alignment, RELRO-кейсы); (2) `gradlew -PdalveterNativeAi=true -PdalveterNativeAbi=arm64-v8a :app:assembleDebug` — сборка нативной части (NDK 26.3, CMake 3.22.1); (3) `scripts/check-native-jni.sh` — сверка JNI-символов в .so; (4) sha256 артефактов.

**Успешный workflow ≠ реальный инференс.** Статусы по 12 пунктам §7:

| # | Пункт | Статус | Основание |
|---|---|---|---|
| 1 | Native build | **VERIFIED** | `assembleDebug` с флагом — SUCCESS `1cd28c5fa` |
| 2 | CMake configuration | **VERIFIED** | CMake 3.22.1 + NDK 26.3 отработали в сборке |
| 3 | JNI integration | **VERIFIED** | `check-native-jni.sh` — JNI-символы в .so сверены |
| 4 | ABI compatibility | **VERIFIED** | arm64-v8a собран; ELF-тесты (alignment/RELRO) зелёные |
| 5 | Native library loading | **PARTIAL** | ELF-свойства проверены на хосте; загрузка на устройстве — NOT_RUN |
| 6 | GGUF loading | **NOT_RUN** | модель в CI не загружалась |
| 7 | Real inference | **NOT_RUN** | `RealQwenInferenceTest` — skipped BY DESIGN (не удалять); BY DESIGN объясняет пропуск, но не подтверждает инференс |
| 8 | Cancellation | **NOT_RUN** | сценарий отмены генерации не выполнялся |
| 9 | Memory management | **NOT_RUN** | освобождение памяти/нехватка RAM не проверялись |
| 10 | Android runtime | **NOT_RUN** | эмулятор/устройство в native CI не подключались |
| 11 | Offline inference | **NOT_RUN** | сценарий «без интернета» не выполнялся |
| 12 | User data protection | **PARTIAL** | JVM-тесты защиты данных есть в сьюте; в native-ране не проверялись |

Итого: **4 VERIFIED, 2 PARTIAL, 6 NOT_RUN**. Статусы НЕ объединяются в один «VERIFIED».

## Следующий шаг (§7) — как проверить реальный инференс бесплатно

1. **Тестовая модель**: подобрать маленькую совместимую GGUF (≤500 МБ) с подтверждённой лицензией (например, Qwen2.5-0.5B-Instruct GGUF, Apache-2.0, или TinyLlama/Mistral-7B quant Q2 — зависит от формата движка); источник = официальный Hugging Face / репозиторий автора; **SHA-256 фиксируется в scripts** и сверяется при загрузке; модель НЕ коммитится в git (491MB GGUF под запретом — правило §8).
2. **Загрузка/генерация/отмена/повтор/освобождение**: локально на устройстве/эмуляторе (без сборки нового APK — используется уже собранный `assembleDebug` из CI-artifact, либо разрешённая ЭТАП005/006 схема test-сборок); статусы фиксируются отдельно.
3. **RealQwenInferenceTest не удалять**: он остаётся skipped BY DESIGN до момента, когда сценарий реально выполним (модель на месте).
4. Платные AI API — запрещены; вся проверка = локальный инференс + CI.

## Ограничения

- APK/AAB-сборки без отдельного разрешения не выполняются (§21); practical Android-проверка — только по разрешённой test-only схеме.
- Результаты НЕ выдаются за выполненные: пока6 пунктов NOT_RUN.
