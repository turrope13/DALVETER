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
test_dir="$root/scripts/ci/android-real-qwen"
work=$(mktemp -d "$RUNNER_TEMP/dalveter-real-qwen-android.XXXXXX")
umask 077
unset HF_TOKEN HUGGING_FACE_HUB_TOKEN HF_HUB_TOKEN
pkg=org.dalveter.smoke.jni
export ANDROID_AVD_HOME="$work/avd"
export ANDROID_SERIAL=emulator-5554
adb="$sdk/platform-tools/adb"
emu_pid=""
emu_group_ready=0
# shellcheck source=scripts/ci/android-real-qwen/ordered_cleanup.sh
source "$test_dir/ordered_cleanup.sh"
request_emulator_exit() {
    timeout 15 "$adb" uninstall "$pkg" >/dev/null 2>&1 || true
    timeout 15 "$adb" emu kill >/dev/null 2>&1
}
cleanup() {
    local primary=$?
    trap - EXIT
    local result=0
    dalveter_finish_runner "$primary" "$emu_pid" "$emu_group_ready" "$work" request_emulator_exit 120 40 30 || result=$?
    exit "$result"
}
trap cleanup EXIT

mkdir -p "$ANDROID_AVD_HOME" "$work"/{class,dex,payload/lib/x86_64}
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
    -I "$platform"
(cd "$work/payload" && zip -q -0 "$work/unsigned.apk" classes.dex lib/x86_64/libdikora_llama_jni.so)
"$build_tools/zipalign" -P 16 -f 4 "$work/unsigned.apk" "$work/aligned.apk"
"$java_home/bin/keytool" -genkeypair -keystore "$work/test-only.keystore" -storepass android \
    -keypass android -alias isolated-test-key -keyalg RSA -keysize 2048 -validity 1 \
    -dname CN=DALVETER-runner-only >/dev/null 2>&1
"$build_tools/apksigner" sign --ks "$work/test-only.keystore" --ks-pass pass:android \
    --key-pass pass:android --out "$work/android-jni-smoke.apk" "$work/aligned.apk"
"$build_tools/apksigner" verify "$work/android-jni-smoke.apk"

printf 'no\n' | "$AVD_MANAGER" create avd --force --name dalveter-jni --package 'system-images;android-35;google_apis;x86_64'
"$sdk/emulator/emulator" -accel-check
# A private session lets cleanup wait for QEMU/helper descendants that
# outlive the launcher. Confirm the group before allowing cleanup to signal it.
setsid bash -c 'printf "%s\n" "$" > "$1"; shift; exec "$@"' bash "$work/emulator-group" \
    "$sdk/emulator/emulator" -avd dalveter-jni -port 5554 -no-window -no-audio -no-boot-anim \
    -no-snapshot -gpu swiftshader_indirect -accel on -memory 3072 -cores 2 > "$work/emulator.log" 2>&1 &
emu_pid=$!
for ((attempt=0; attempt<30; attempt++)); do
    if [[ -s "$work/emulator-group" ]]; then
        if [[ "$(cat "$work/emulator-group")" == "$emu_pid" ]]; then emu_group_ready=1; fi
        break
    fi
    sleep 0.1
done
if ((emu_group_ready != 1)); then
    echo "Could not confirm isolated emulator process group" >&2
    exit 1
fi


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
# Deny runtime networking at both emulator radio and app permission layers.
timeout 30 "$adb" shell cmd connectivity airplane-mode enable
timeout 30 "$adb" shell svc wifi disable
timeout 30 "$adb" shell svc data disable
test "$(timeout 10 "$adb" shell settings get global airplane_mode_on | tr -d '\r')" = 1
"$build_tools/aapt2" dump permissions "$work/android-jni-smoke.apk" > "$work/permissions.txt"
if grep -q 'android.permission.INTERNET' "$work/permissions.txt"; then
    echo "Unexpected INTERNET permission in isolated test manifest" >&2
    exit 1
fi
echo "Android API 35 x86_64 booted; normal signed instrumentation installed; offline gate ready"
fixture="$work/verified.gguf"
headers="$work/hf-head.txt"
base='https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF'
revision='9217f5db79a29953eb74d5343926648285ec7e67'
filename='qwen2.5-0.5b-instruct-q4_k_m.gguf'
expect_size=491400032
expect_sha='74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db'
curl -q --fail --silent --show-error --proto '=https' --max-time 20 --max-filesize 15000 \
  "$base/raw/$revision/LICENSE" | sha256sum --check <(printf '%s  -\n' '832dd9e00a68dd83b3c3fb9f5588dad7dcf337a0db50f7d9483f310cd292e92e')
curl -q --fail --silent --show-error --proto '=https' --max-time 25 --head \
  "$base/resolve/$revision/$filename" > "$headers"
signed_url=$(python3 - "$headers" "$revision" "$expect_size" "$expect_sha" <<'PY'
import sys
from urllib.parse import urlsplit
raw_path, revision, size, sha = sys.argv[1:]
headers = {}
with open(raw_path, encoding="latin-1") as response:
    for line in response:
        k, sep, value = line.partition(":")
        if sep:
            headers[k.lower()] = value.strip()
assert headers.get("x-repo-commit") == revision, "unexpected origin revision"
assert headers.get("x-linked-size") == size, "unexpected linked size"
assert headers.get("x-linked-etag", "").strip('"') == sha, "unexpected LFS SHA-256"
target = urlsplit(headers.get("location", ""))
assert target.scheme == "https" and not target.username and not target.password and target.port is None
assert target.hostname in {"us.aws.cdn.hf.co", "eu.aws.cdn.hf.co", "cas-bridge.xethub.hf.co", "cdn-lfs.hf.co", "cdn-lfs-us-1.hf.co"}
assert target.query and not target.fragment, "missing signed CDN request"
print(target.geturl())
PY
)
# Exactly one GET of the model, no retries, no redirects, no cache.
curl -q --fail --silent --show-error --proto '=https' --retry 0 --max-time 240 \
  --speed-time 30 --speed-limit 131072 --max-filesize "$expect_size" \
  --output "$fixture" "$signed_url"
unset signed_url
test "$(stat -c '%s' "$fixture")" = "$expect_size"
printf '%s  %s\n' "$expect_sha" "$fixture" | sha256sum --check --strict
test "$(head -c4 "$fixture")" = GGUF
# Stream directly into a normally installed test app's private directory, never shared storage.
timeout 180 "$adb" shell -T "run-as $pkg sh -c 'umask 077; mkdir -p files && cat > files/verified.gguf'" < "$fixture"
rm -f -- "$fixture" "$headers"
echo "Pinned model copied only to isolated private test storage"
timeout 180 "$adb" shell am instrument -w -r \
    "$pkg/ru.dikora.app.data.ai.AndroidJniSmoke" | tr -d '\r' | tee "$work/result.txt"
grep -Fx 'INSTRUMENTATION_CODE: -1' "$work/result.txt"
grep -Fx 'INSTRUMENTATION_RESULT: dalveter_real_qwen=ANDROID_35_X86_64_ART_JNI_PASS' "$work/result.txt"
grep -Fx "INSTRUMENTATION_RESULT: fixture_sha256=$expect_sha" "$work/result.txt"
grep -Ex 'INSTRUMENTATION_RESULT: generated_counts=([1-9]|1[0-9]|2[0-4]),([1-9]|1[0-9]|2[0-4])' "$work/result.txt"
grep -Fx 'INSTRUMENTATION_RESULT: cancel_after=1' "$work/result.txt"
timeout 15 "$adb" shell -T "run-as $pkg sh -c 'test ! -e files/verified.gguf'"
timeout 15 "$adb" uninstall "$pkg"
test ! -d app/build/outputs/apk
test ! -d app/build/outputs/bundle
