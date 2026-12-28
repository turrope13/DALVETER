#!/usr/bin/env bash
set -euo pipefail
umask 077
: "${ORIGINAL_ANDROID_HOME:?}" "${RUNNER_TEMP:?}" "${ANDROID_HOME:?}"
unset HF_TOKEN HUGGING_FACE_HUB_TOKEN HF_HUB_TOKEN
sdk="$ORIGINAL_ANDROID_HOME"
adb="$sdk/platform-tools/adb"
pkg=ru.dikora.app.acceptancepilot
testpkg=ru.dikora.app.acceptancepilot.test
testclass=ru.dikora.app.data.ai.QwenActualDeviceAcceptanceTest
appapk=app/build/outputs/apk/debug/app-debug.apk
testapk=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
work=$(mktemp -d "$RUNNER_TEMP/qwen-actual-device.XXXXXX")
export ANDROID_AVD_HOME="$work/avd" ANDROID_SERIAL=emulator-5554
emu_pid=""
cleanup() {
  local rc=$? bad=0
  set +e
  if [[ -n "$emu_pid" ]]; then
    timeout 20 "$adb" uninstall "$testpkg" >/dev/null 2>&1 || true
    timeout 20 "$adb" uninstall "$pkg" >/dev/null 2>&1 || true
    timeout 20 "$adb" emu kill >/dev/null 2>&1 || true
    local end=$((SECONDS+60))
    while kill -0 "$emu_pid" 2>/dev/null && ((SECONDS<end)); do sleep 2; done
    if kill -0 "$emu_pid" 2>/dev/null; then
      kill -TERM "$emu_pid" 2>/dev/null || true
      bad=1
    else
      wait "$emu_pid" 2>/dev/null || true
    fi
  fi
  rm -rf -- "$work" app/build/outputs/apk || bad=1
  if [[ -e "$work" ]]; then bad=1; fi
  if ((bad)); then echo "QWEN_TEARDOWN_FAILED"; ((rc==0)) && rc=1
  else echo "QWEN_TEARDOWN_PASS"; fi
  exit "$rc"
}
trap cleanup EXIT
mkdir -p "$ANDROID_AVD_HOME"
test -c /dev/kvm
if [[ ! -r /dev/kvm || ! -w /dev/kvm ]]; then sudo setfacl -m "u:$(id -un):rw" /dev/kvm; fi
test -r /dev/kvm && test -w /dev/kvm
manager="$sdk/cmdline-tools/latest/bin/sdkmanager"
if [[ ! -x "$manager" ]]; then manager=$(find "$sdk/cmdline-tools" -type f -path '*/bin/sdkmanager' | head -1); fi
test -x "$manager"
"$manager" --sdk_root="$sdk" 'emulator' 'platform-tools' 'system-images;android-35;google_apis;x86_64' </dev/null
test -s "$appapk" && test -s "$testapk"
bt="$ANDROID_HOME/build-tools/35.0.1"
"$bt/apksigner" verify "$appapk"
"$bt/apksigner" verify "$testapk"
"$bt/aapt" dump badging "$appapk" > "$work/app-badging"
"$bt/aapt" dump badging "$testapk" > "$work/test-badging"
grep -Fq "package: name='$pkg'" "$work/app-badging"
grep -Fq "package: name='$testpkg'" "$work/test-badging"
grep -Fq "instrumentation: name='android.test.InstrumentationTestRunner' targetPackage='$pkg'" "$work/test-badging"
test "$(unzip -Z1 "$appapk" | grep -E '^lib/.+\.so$' | sed -E 's#lib/([^/]+)/.*#\1#' | sort -u)" = x86_64
mkdir -p "$work/native"
unzip -q "$appapk" 'lib/x86_64/*.so' -d "$work/native"
lib="$work/native/lib/x86_64/libdikora_llama_jni.so"
test -s "$lib"
headers=$(LC_ALL=C readelf --wide --file-header "$lib")
grep -Eq '^[[:space:]]*Class:[[:space:]]+ELF64[[:space:]]*$' <<< "$headers"
grep -Eq '^[[:space:]]*Machine:[[:space:]]+Advanced Micro Devices X86-64[[:space:]]*$' <<< "$headers"
exports=$(nm -D --defined-only --format=posix "$lib")
required=(Init LoadModel CreateContext Tokenize Eval SampleNext TokenPiece IsEog FreeContext FreeModel GetModelArch)
cmp <(printf 'Java_ru_dikora_app_data_ai_LlamaCppRuntime_native%s\n' "${required[@]}" | LC_ALL=C sort) \
    <(awk '$1 ~ /^Java_ru_dikora_app_data_ai_LlamaCppRuntime_native/ && $2 ~ /^[TW]$/ {print $1}' <<< "$exports" | LC_ALL=C sort)
echo "QWEN_X86_JNI_SYMBOLS exact11 elf64X86=1"
"$bt/zipalign" -c -P 16 4 "$appapk"
printf 'no\n' | ANDROID_HOME="$sdk" ANDROID_SDK_ROOT="$sdk" "$(dirname "$manager")/avdmanager" create avd --force --name qwen-device --package 'system-images;android-35;google_apis;x86_64'
ANDROID_HOME="$sdk" ANDROID_SDK_ROOT="$sdk" "$sdk/emulator/emulator" -accel-check
ANDROID_HOME="$sdk" ANDROID_SDK_ROOT="$sdk" "$sdk/emulator/emulator" -avd qwen-device -port 5554 -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -accel on -memory 4096 -cores 2 > "$work/emulator.log" 2>&1 &
emu_pid=$!
deadline=$((SECONDS+360))
while ((SECONDS<deadline)); do
  if [[ "$(timeout 10 "$adb" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" = 1 ]]; then break; fi
  kill -0 "$emu_pid" 2>/dev/null || { echo "QWEN_EMULATOR_EXIT"; exit 1; }
  sleep 3
done
test "$(timeout 10 "$adb" shell getprop sys.boot_completed | tr -d '\r')" = 1
test "$(timeout 10 "$adb" shell getprop ro.build.version.sdk | tr -d '\r')" = 35
test "$(timeout 10 "$adb" shell getprop ro.product.cpu.abi | tr -d '\r')" = x86_64
timeout 30 "$adb" shell cmd connectivity airplane-mode enable
timeout 30 "$adb" shell svc wifi disable
timeout 30 "$adb" shell svc data disable
test "$(timeout 10 "$adb" shell settings get global airplane_mode_on | tr -d '\r')" = 1
timeout 90 "$adb" install "$appapk"
timeout 90 "$adb" install "$testapk"
echo "QWEN_DEVICE_INSTALLED exactPackage=1 API35=1 abiX86=1 radiosOff=1 noUpload=1"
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
  --output "$fixture" "$signed_url" 2>"$work/model-download.err" || { echo "MODEL_DOWNLOAD_FAILED"; exit 1; }
unset signed_url
test "$(stat -c '%s' "$fixture")" = "$expect_size"
printf '%s  %s\n' "$expect_sha" "$fixture" | sha256sum --check --strict
test "$(head -c4 "$fixture")" = GGUF
# Host download only; transfer into owned fresh emulator package.
timeout 180 "$adb" shell -T "run-as $pkg sh -c 'umask 077; mkdir -p files/ai_models && cat > files/ai_models/qwen2.5-0.5b-instruct-q4.gguf'" < "$fixture"
rm -f -- "$fixture" "$headers"
run_case() {
  local method=$1 output=$2
  timeout 540 "$adb" shell am instrument -w -r -e class "$testclass#$method" "$testpkg/android.test.InstrumentationTestRunner" > "$output" || return 1
  tr -d '\r' < "$output" > "$output.clean"
  grep -Fxq 'INSTRUMENTATION_CODE: -1' "$output.clean" &&
    grep -Eq '^OK \(1 test\)$' "$output.clean" &&
    ! grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' "$output.clean"
}
timeout 10 "$adb" logcat -c
runtime=0
if run_case testActualRuntimeCancellationLocalRefusalAndMissingFallback "$work/runtime"; then runtime=1; fi
timeout 15 "$adb" logcat -d -v raw -s DALVETER_QWEN_ACCEPT:I '*:S' > "$work/runtime-markers"
grep -E '^QWEN_RUNTIME_(STREAM pass=1 callbacksPositive=1 durablePair=1 unverified=1|CANCEL pass=1 callbacks=1 stale=0|REFUSAL pass=1 callbacks=0|FALLBACK pass=1 callbacks=0 offline=1)$' "$work/runtime-markers" || true
if [[ "$runtime" != 1 ]]; then
  grep -E "java[.]lang[.]IllegalStateException: (package|abi|airplane|network|fixture|readiness|clear|local|consent|fresh|stream|pair|provenance|cancel|refusal route|refusal evidence|hide fixture|missing readiness|missing fallback|missing provenance|restore fixture)$" "$work/runtime.clean" 2>/dev/null || true
  echo "QWEN_RUNTIME_NOT_ACCEPTED"; exit 1
fi
for marker in 'QWEN_RUNTIME_STREAM pass=1 callbacksPositive=1 durablePair=1 unverified=1' 'QWEN_RUNTIME_CANCEL pass=1 callbacks=1 stale=0' 'QWEN_RUNTIME_REFUSAL pass=1 callbacks=0' 'QWEN_RUNTIME_FALLBACK pass=1 callbacks=0 offline=1'; do
  test "$(grep -Fxc "$marker" "$work/runtime-markers")" = 1
done
echo "QWEN_ACTUAL_APP_RUNTIME_PASS exact1 stages4 x86_64 only"
timeout 10 "$adb" logcat -c
quality=0
if run_case testIndependentKnownAnswerQuality "$work/quality"; then quality=1; fi
timeout 15 "$adb" logcat -d -v raw -s DALVETER_QWEN_ACCEPT:I '*:S' > "$work/quality-markers"
grep -Ex '^QWEN_QUALITY cases=2 correct=[012]$' "$work/quality-markers" || true
if [[ "$quality" = 1 ]] && [[ "$(grep -Fxc 'QWEN_QUALITY cases=2 correct=2' "$work/quality-markers")" = 1 ]]; then
  echo "QWEN_QUALITY_PASS narrowArithmetic2Only"
else
  echo "QWEN_QUALITY_HOLD noGeneralAcceptance"
  exit 1
fi
