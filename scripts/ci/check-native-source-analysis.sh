#!/usr/bin/env bash
# Source-only verification: no linking, Gradle, APK, model or device.
set -euo pipefail
root=$(git rev-parse --show-toplevel)
cd "$root"
src=app/src/main/cpp
upstream="$src/llama.cpp"
test -s "$upstream/include/llama.h"
test -s "$upstream/ggml/include/ggml.h"
java_home=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")
test -s "$java_home/include/jni.h"
test -s "$java_home/include/linux/jni_md.h"
common=(-I"$src" -I"$upstream/include" -I"$upstream/ggml/include")
clang++ --version
clang++ -std=c++17 -fsyntax-only -Wall -Wextra "${common[@]}" \
    -I"$java_home/include" -I"$java_home/include/linux" "$src/llama_jni.cpp"
echo "PASS actual host JNI and pinned llama headers"
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
test -n "$sdk" && test -d "$sdk"
ndk="$sdk/ndk/26.3.11579264"
toolchain="$ndk/toolchains/llvm/prebuilt/linux-x86_64"
compiler="$toolchain/bin/aarch64-linux-android26-clang++"
if [[ ! -x "$compiler" ]]; then
    manager="$sdk/cmdline-tools/latest/bin/sdkmanager"
    if [[ ! -x "$manager" ]]; then
        manager=$(command -v sdkmanager)
    fi
    # Existing runner-accepted SDK licenses only.
    "$manager" --sdk_root="$sdk" "ndk;26.3.11579264" </dev/null
fi
grep -Eq '^Pkg[.]Revision[[:space:]]*=[[:space:]]*26[.]3[.]11579264[[:space:]]*$' "$ndk/source.properties"
sysroot="$toolchain/sysroot/usr/include"
test -s "$sysroot/jni.h"
test -s "$sysroot/android/log.h"
"$compiler" --version
"$compiler" -std=c++17 -fsyntax-only -Wall -Wextra "${common[@]}" "$src/llama_jni.cpp"
echo "PASS actual Android ARM64 JNI, log and pinned llama headers"
# Compiler syntax above is the hard gate for ALL includes (including system libraries).
# Cppcheck does not need C++ standard-library headers for its semantic models.
# Keep full configuration diagnostics visible, then independently gate warning,
# performance, portability and error diagnostics; no code/rule suppressions.
cppcheck --std=c++17 --check-config "${common[@]}" \
    -I"$java_home/include" -I"$java_home/include/linux" -I"$sysroot" "$src/llama_jni.cpp"
cppcheck --std=c++17 --platform=unix64 --enable=warning,performance,portability \
    --error-exitcode=2 -U__ANDROID__ "${common[@]}" \
    -I"$java_home/include" -I"$java_home/include/linux" "$src/llama_jni.cpp"
cppcheck --std=c++17 --platform=unix64 --enable=warning,performance,portability \
    --error-exitcode=2 -D__ANDROID__=1 -D__ANDROID_API__=26 "${common[@]}" \
    -I"$sysroot" -I"$sysroot/aarch64-linux-android" "$src/llama_jni.cpp"
echo "PASS Cppcheck host and Android configurations (source only)"
