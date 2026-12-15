# DALVETER AI 010 — runtime integration

## Evidence and scope
- Base archive 005 SHA-256 verified before edits. Prior JVM tests retained; no GitHub changes, no paid API or service.
- `RuntimeSession`, `SessionBackend`, `RunBudget`, `LlamaRuntimeProvider`, `LiteRtRuntimeProvider` are JVM implementations with injected binding interfaces, NOT native inference implementations. `GgufProbe` inspects only the 24-byte little-endian v2/v3 header, not tensors or metadata offsets.
- Host has Kotlin/JVM, C++ and CMake; no installed llama-cli, llama.h, LiteRT-LM library, Android NDK or GGUF weights found in the inspected locations. No actual model execution, GPU, APK, Android lifecycle or device performance test.

## External documentation reviewed
- llama.cpp Android build: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
- LiteRT-LM Android Kotlin API: https://developers.google.com/edge/litert-lm/android
- LiteRT-LM version/Kotlin compatibility: https://github.com/google-ai-edge/LiteRT-LM/blob/main/docs/api/kotlin/getting_started.md
Use a pinned dependency revision after inspecting the actual Android app build. General LiteRT Interpreter is not a substitute for LiteRT-LM. No dependency added to Android Gradle.

## Integration contract
1. Host supplies `ModelFiles.acquire`: app-private immutable model file lease, checked SHA-256, size and trusted artifact metadata; release after session close. Never resolve arbitrary paths from prompt/media. A preliminary GGUF header check is insufficient for admission.
2. Implement `LlamaNativeBinding` using a pinned llama.cpp Android NDK build and ABI-compatible native library. `supports` requires exact artifact/runtime verification, not just model name or GGUF extension. `openGguf` must close partially acquired native resources on failure. Model context, sampler and handles belong to one worker session. Apply correct chat template before actual token counting; include media/special tokens, enforce requested output token limit during decoding. Poll budget during model loading, prefill and decode. No network or prompt logs.
3. Implement `LiteRtLmBinding` against a compatible pinned LiteRT-LM SDK, use compatible `.litertlm` artifact; lifecycle must close conversation and engine even if prepare/generate fails. Marshal streaming callbacks to the same worker, no automatic tool calls or network. If SDK cannot provide exact input token counts or enforce limits, do not mark that capability verified. Check Kotlin metadata compatibility before adding dependency.
4. Provide only supported bindings to coordinator, no hard-coded Evidence for real models. Default registry remains discovery-only; missing binding fails closed. Keep existing Intelligence search and analytics as fallback; don't generate advice masquerading as verified knowledge.
5. UI must discard or mark incomplete streamed deltas on Failed. Session callbacks synchronous, same thread; no callback after return. Host must serialize work, keep busy until native call truly exits, and close on screen/app lifecycle. Timeout is cooperative, not a kill switch: an unresponsive native call may block; process isolation/hard-stop design remains open. `RuntimeLimits` default 2048 tokens, 120s, 2 threads are provisional, not validated optimal values.
6. Existing coordinator maps typed errors without exception payload. Enum additions may require updating exhaustive Android when expressions. Compile all consumers and verify migration. Runtime session must not retain prompts, media, or state after close.

## Acceptance on real Android — open
- pin and build dependency, record revision/license/ABI; validate actual model file hash and capability;
- real Russian text generation, templates, context bound, cancellation during load/prefill/decode, repeated close, native errors and memory exhaustion;
- real device CPU/GPU measurements, battery/thermal limits, airplane mode and absence of unexpected network/logging;
- unsupported model/device fallback, test both backends independently; photo/audio excluded until dedicated capability validation.

## Test command
`bash check.sh` compiles JVM source and executes retained + new synthetic tests. See RESULTS.txt. Passing fixture tests cannot attest real model execution.
