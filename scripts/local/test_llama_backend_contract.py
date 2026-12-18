#!/usr/bin/env python3
"""Host source contract for LlamaCppRuntime fail-closed backend init. Not Android JNI proof."""
from __future__ import annotations

from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ARCH = ROOT / "app/src/main/java/ru/dikora/app/data/ai/AiProviderArchitecture.kt"
JNI = ROOT / "app/src/main/cpp/llama_jni.cpp"
CMAKE = ROOT / "app/src/main/cpp/CMakeLists.txt"
TEST = ROOT / "app/src/test/java/ru/dikora/app/data/ai/AiIntelligenceCoreTest.kt"


def must(cond: bool, msg: str) -> None:
    if not cond:
        raise SystemExit(f"FAIL {msg}")


def main() -> None:
    arch = ARCH.read_text(encoding="utf-8")
    jni = JNI.read_text(encoding="utf-8")
    cmake = CMAKE.read_text(encoding="utf-8")
    test = TEST.read_text(encoding="utf-8")

    must("object LlamaCppRuntime" in arch, "LlamaCppRuntime object missing")
    must("fun initializeBackend(): Boolean" in arch, "initializeBackend missing")
    must("if (!isNativeLoaded) return false" in arch, "initializeBackend must fail closed without .so")
    must("nativeInit(\"\")" in arch, "initializeBackend must call nativeInit")
    must("catch (_: LinkageError)" in arch, "initializeBackend must swallow LinkageError")
    must("if (!LlamaCppRuntime.initializeBackend())" in arch, "checkReadiness must require backend init")
    must("val backendOk = runtimeOk && LlamaCppRuntime.initializeBackend()" in arch, "diagnostics must track backendOk")
    must("!backendOk ->" in arch, "diagnostics must fail closed when backend init fails")
    must("dikora_llama_jni" in arch, "Kotlin loadLibrary name mismatch")
    must("dikora_llama_jni" in cmake, "CMake library name mismatch")
    must("Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeInit" in jni, "JNI nativeInit missing")
    must("llama_backend_init" in jni, "JNI backend init missing")
    must("dikora::bounded_batch" in jni, "JNI must cap decode batch for weak devices")
    must("ctx_params.n_ubatch = ctx_params.n_batch;" in jni, "b4445 requires n_ubatch <= n_batch; keep them equal")
    must("llama_new_context_with_model" in jni, "pinned b4445 still uses llama_new_context_with_model")
    must("llama_init_from_model" not in jni, "do not call post-b4445 llama_init_from_model")
    must("llama_n_vocab" in jni, "pinned b4445 uses llama_n_vocab")
    must("if (!modelEntry || modelEntry->is_closing.load()) return JNI_FALSE;" in jni, "nativeIsEog must not fake EOG when model is missing")
    must("requiredRamBytes + 1_200_000_000L" in arch, "RAM overhead must stay measured 1.2 GB")
    must("900_000_000L" not in arch, "do not loosen 0.5B RAM gate without measurements")
    must("assertFalse(LlamaCppRuntime.initializeBackend())" in test, "JVM test must assert fail-closed init")
    print("PASS llama backend fail-closed source contract")


if __name__ == "__main__":
    main()
