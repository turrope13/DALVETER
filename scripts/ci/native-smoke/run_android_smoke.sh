#!/usr/bin/env bash
set -euo pipefail

root=$(git rev-parse --show-toplevel)
cd "$root"
: "${ANDROID_HOME:?}" "${JAVA_HOME_17_X64:?}" "${RUNNER_TEMP:?}"
sdk=$ANDROID_HOME
java_home=$JAVA_HOME_17_X64
build_tools="$sdk/build-tools/35.0.0"
ndk="$sdk/ndk/26.3.11579264"
cmake="$sdk/cmake/3.22.1/bin/cmake"
test_dir="$root/scripts/ci/native-smoke"
work=$(mktemp -d "$RUNNER_TEMP/dalveter-jni-android.XXXXXX")
export ANDROID_AVD_HOME="$work/avd"
export ANDROID_SERIAL=emulator-5554
adb="$sdk/platform-tools/adb"
emu_pid=""
cleanup() {
    if [[ -n "$emu_pid" ]]; then
        timeout 15 "$adb" emu kill >/dev/null 2>&1 || true
        kill "$emu_pid" >/dev/null 2>&1 || true
    fi
    rm -rf -- "$work"
}
trap cleanup EXIT

mkdir -p "$ANDROID_AVD_HOME" "$work"/{asset,class,dex,payload/lib/x86_64}
printf 'no\n' | "$AVD_MANAGER" create avd --force --name dalveter-jni --package 'system-images;android-35;google_apis;x86_64'
"$sdk/emulator/emulator" -accel-check
"$sdk/emulator/emulator" -avd dalveter-jni -port 5554 -no-window -no-audio -no-boot-anim \
    -no-snapshot -gpu swiftshader_indirect -accel on -memory 3072 -cores 2 > "$work/emulator.log" 2>&1 &
emu_pid=$!

python3 "$test_dir/synthetic_llama.py" "$work/asset/synthetic.gguf"
sha=bfa3ec1e279469297f4e5a473dd319dd876c1bdd1ba4f42371356692674ba311
printf '%s  %s\n' "$sha" "$work/asset/synthetic.gguf" | sha256sum --check --strict
bash scripts/ci/provision-llama-source.sh
"$cmake" -S app/src/main/cpp -B "$work/native" -G Ninja \
    "-DCMAKE_TOOLCHAIN_FILE=$ndk/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI=x86_64 -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static \
    -DCMAKE_BUILD_TYPE=Release -DGGML_OPENMP=ON \
    "-DCMAKE_MAKE_PROGRAM=$(command -v ninja)"
"$cmake" --build "$work/native" --target dikora_llama_jni --parallel 2
lib="$work/native/libdikora_llama_jni.so"
test -s "$lib"
readelf -h "$lib" | grep -E 'Machine:.*X86-64'
cp "$lib" "$work/payload/lib/x86_64/libdikora_llama_jni.so"

platform="$sdk/platforms/android-35/android.jar"
"$java_home/bin/javac" --release 8 -cp "$platform" -d "$work/class" \
    "$test_dir/LlamaCppRuntime.java" "$test_dir/AndroidJniSmoke.java"
"$build_tools/d8" --release --min-api 26 --lib "$platform" --output "$work/dex" \
    "$work/class/ru/dikora/app/data/ai/"*.class
cp "$work/dex/classes.dex" "$work/payload/"
"$build_tools/aapt2" link -o "$work/unsigned.apk" --manifest "$test_dir/AndroidManifest.xml" \
    -I "$platform" -A "$work/asset"
(cd "$work/payload" && zip -q -0 "$work/unsigned.apk" classes.dex lib/x86_64/libdikora_llama_jni.so)
"$build_tools/zipalign" -P 16 -f 4 "$work/unsigned.apk" "$work/aligned.apk"
"$java_home/bin/keytool" -genkeypair -keystore "$work/test-only.keystore" -storepass android \
    -keypass android -alias isolated-test-key -keyalg RSA -keysize 2048 -validity 1 \
    -dname CN=DALVETER-runner-only >/dev/null 2>&1
"$build_tools/apksigner" sign --ks "$work/test-only.keystore" --ks-pass pass:android \
    --key-pass pass:android --out "$work/android-jni-smoke.apk" "$work/aligned.apk"
"$build_tools/apksigner" verify "$work/android-jni-smoke.apk"

deadline=$((SECONDS + 360))
while (( SECONDS < deadline )); do
    if [[ "$(timeout 10 "$adb" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then
        break
    fi
    if ! kill -0 "$emu_pid" 2>/dev/null; then
        tail -60 "$work/emulator.log"
        exit 1
    fi
    sleep 3
done
test "$(timeout 10 "$adb" shell getprop sys.boot_completed | tr -d '\r')" = 1
test "$(timeout 10 "$adb" shell getprop ro.build.version.sdk | tr -d '\r')" = 35
test "$(timeout 10 "$adb" shell getprop ro.product.cpu.abi | tr -d '\r')" = x86_64
timeout 90 "$adb" install "$work/android-jni-smoke.apk"
timeout 90 "$adb" shell am instrument -w -r \
    org.dalveter.smoke.jni/ru.dikora.app.data.ai.AndroidJniSmoke | tr -d '\r' | tee "$work/result.txt"
grep -Fx 'INSTRUMENTATION_CODE: -1' "$work/result.txt"
grep -Fx 'INSTRUMENTATION_RESULT: dalveter_native_smoke=ANDROID_35_X86_64_GENERATED_XX' "$work/result.txt"
grep -Fx "INSTRUMENTATION_RESULT: fixture_sha256=$sha" "$work/result.txt"
test ! -d app/build/outputs/apk
test ! -d app/build/outputs/bundle
