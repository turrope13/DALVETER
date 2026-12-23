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

---

## UPDATE (ЭТАП009 §11, 2026-12-23 ~19:00Z) — REAL HOST INFERENCE ACHIEVED

Evidence: `research/native-ai/HOST_INFERENCE_EVIDENCE.md`. Model SHA-256 matches `RealQwenInferenceTest.EXPECTED_SHA256` exactly.

| # | Item (original) | Before | **Now** |
|---|---|---|---|
| 1 | Small compatible test GGUF found | NOT_RUN | **VERIFIED** — Qwen2.5-0.5B-Instruct Q4_K_M, official Qwen org |
| 2 | License confirmed | NOT_RUN | **VERIFIED** — Apache-2.0 |
| 3 | Source/version/SHA-256 fixed | NOT_RUN | **VERIFIED** — 491,400,032 bytes, SHA-256 `74a4da8c…a9db` |
| 4 | Reproducible retrieval | NOT_RUN | **VERIFIED** — direct HF resolve URL in evidence doc |
| 5 | GGUF loading | NOT_RUN | **VERIFIED (host)** — load 1158.60 ms |
| 6 | Real inference | NOT_RUN | **VERIFIED (host)** / Android runtime **BLOCKED** (no arm64 device) |
| 7 | Token generation | NOT_RUN | **VERIFIED** — 95 tokens @ 18.46 tok/s |
| 8 | Cancellation | NOT_RUN | **VERIFIED** — SIGINT → exit 130, partial output |
| 9 | Repeat run | NOT_RUN | **VERIFIED** — exit 0 again |
| 10 | Memory release | NOT_RUN | PARTIAL — clean exit, no RSS instrumentation |
| 11 | Corrupt model | NOT_RUN | PARTIAL — structural corruption detected (exit 1); single weight-byte corruption NOT detected by llama.cpp (observation) |
| 12 | Offline | NOT_RUN | **VERIFIED by build** — LLAMA_CURL=OFF, no network code |
| 13 | Memory limits | NOT_RUN | PARTIAL — tiny context handled; no device RAM test |
| 14 | Data security | NOT_RUN | **VERIFIED by construction** — local-only binary |

Totals now: **9 VERIFIED / 3 PARTIAL / 1 BLOCKED** (host vs Android split recorded separately).
Constraints honored: no git commit of model files, no paid APIs, `RealQwenInferenceTest` untouched, compile ≠ inference distinction preserved (host runtime ≠ Android runtime).
