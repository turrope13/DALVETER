#!/usr/bin/env bash
# Reproducible DALVETER headless toolchain for source/JVM checks only.
# No APK/AAB, emulator, native build, paid service or automatic SDK license acceptance.
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
tools=${DALVETER_TOOLS_DIR:-"$HOME/.cache/dalveter-tools"}
downloads="$tools/downloads"
sdk="$tools/android-sdk"
mkdir -p "$downloads" "$sdk"

for command_name in curl unzip tar python3 git; do
    command -v "$command_name" >/dev/null || {
        echo "Required command is missing: $command_name" >&2
        exit 1
    }
done

verify() {
    local file=$1 algorithm=$2 expected=$3
    case "$algorithm" in
        sha256) printf '%s  %s\n' "$expected" "$file" | sha256sum -c --status ;;
        sha1) printf '%s  %s\n' "$expected" "$file" | sha1sum -c --status ;;
        *) echo "Unsupported checksum algorithm: $algorithm" >&2; return 1 ;;
    esac
}

download() {
    local file=$1 url=$2 algorithm=$3 expected=$4
    local path="$downloads/$file"
    if [[ -f "$path" ]]; then
        verify "$path" "$algorithm" "$expected" || {
            echo "Checksum mismatch for cached $path; refusing to use it" >&2
            return 1
        }
        return 0
    fi
    local pending="$path.part.$$"
    rm -f -- "$pending"
    if ! curl --fail --silent --show-error --location --retry 2 \
        --proto '=https' --proto-redir '=https' --connect-timeout 15 --max-time 600 \
        "$url" -o "$pending"; then
        rm -f -- "$pending"
        return 1
    fi
    if ! verify "$pending" "$algorithm" "$expected"; then
        echo "Checksum mismatch for downloaded $url" >&2
        rm -f -- "$pending"
        return 1
    fi
    mv -f -- "$pending" "$path"
}

# Temurin JDK 17.0.21.1+2; checksum published by Adoptium.
download jdk17.tar.gz \
    'https://github.com/adoptium/temurin17-binaries/releases/download/jdk-17.0.21.1%2B2/OpenJDK17U-jdk_x64_linux_hotspot_17.0.21.1_2.tar.gz' \
    sha256 0b0ac5eab6db6abaec68c9913bcddb31321e5da411c45073d520d9c125e6f7b4
# Kotlin compiler 2.0.21, matching gradle/libs.versions.toml.
download kotlin-compiler-2.0.21.zip \
    'https://github.com/JetBrains/kotlin/releases/download/v2.0.21/kotlin-compiler-2.0.21.zip' \
    sha256 0352c0a45bd22f80f6b26e485cd04da8047baa5de54865281fb9f89a4a7bcf2a
# Official Android repository artifacts. Android repository metadata uses SHA-1.
download commandlinetools-linux.zip \
    'https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip' \
    sha1 004febf4fc1c08a429c3a8bb9811ce5b48c69652
download platform-35.zip \
    'https://dl.google.com/android/repository/platform-35_r02.zip' \
    sha1 0bb560a90a7a2cbd0dd8348224d518b638fe7949
download build-tools-34.zip \
    'https://dl.google.com/android/repository/build-tools_r34-linux.zip' \
    sha1 d6d58e0c6925a9e4d9a541e84cd1f405c2f9d2a9
download build-tools-35.zip \
    'https://dl.google.com/android/repository/build-tools_r35_linux.zip' \
    sha1 2cfaa0bbb2336e9ec18ed3ecea84fa2e2af607bc
download platform-tools.zip \
    'https://dl.google.com/android/repository/platform-tools_r37.0.3-linux.zip' \
    sha1 e1579b288a7ae4e9bc28dedec6a154d78b3c04ed

if [[ ! -x "$tools/jdk17/bin/java" ]]; then
    rm -rf -- "$tools/jdk17"
    mkdir -p "$tools/jdk17"
    tar -xzf "$downloads/jdk17.tar.gz" -C "$tools/jdk17" --strip-components=1
fi

if [[ ! -x "$tools/kotlinc-bin/bin/kotlinc" ]]; then
    rm -rf -- "$tools/kotlinc" "$tools/kotlinc-bin"
    unzip -q "$downloads/kotlin-compiler-2.0.21.zip" -d "$tools/kotlinc"
    mv -- "$tools/kotlinc/kotlinc" "$tools/kotlinc-bin"
    rm -rf -- "$tools/kotlinc"
fi

if [[ ! -x "$sdk/cmdline-tools/latest/bin/sdkmanager" ]]; then
    rm -rf -- "$sdk/cmdline-tools"
    mkdir -p "$sdk/cmdline-tools"
    tmp=$(mktemp -d)
    unzip -q "$downloads/commandlinetools-linux.zip" -d "$tmp"
    mv -- "$tmp/cmdline-tools" "$sdk/cmdline-tools/latest"
    rm -rf -- "$tmp"
fi

extract_android() {
    local archive=$1 target=$2 marker=$3
    if [[ -f "$target/$marker" ]]; then return 0; fi
    rm -rf -- "$target"
    mkdir -p "$(dirname "$target")"
    local tmp child
    tmp=$(mktemp -d)
    unzip -q "$archive" -d "$tmp"
    child=$(find "$tmp" -mindepth 1 -maxdepth 1 -type d -print -quit)
    [[ -n "$child" ]] || { echo "No package directory in $archive" >&2; rm -rf -- "$tmp"; return 1; }
    mv -- "$child" "$target"
    rm -rf -- "$tmp"
}

extract_android "$downloads/platform-35.zip" "$sdk/platforms/android-35" source.properties
extract_android "$downloads/build-tools-34.zip" "$sdk/build-tools/34.0.0" source.properties
extract_android "$downloads/build-tools-35.zip" "$sdk/build-tools/35.0.0" source.properties
extract_android "$downloads/platform-tools.zip" "$sdk/platform-tools" adb

{
    printf 'export DALVETER_TOOLS_DIR=%q\n' "$tools"
    printf 'export JAVA_HOME=%q\n' "$tools/jdk17"
    printf 'export ANDROID_HOME=%q\n' "$sdk"
    printf 'export ANDROID_SDK_ROOT=%q\n' "$sdk"
    printf 'export PATH="$JAVA_HOME/bin:$DALVETER_TOOLS_DIR/kotlinc-bin/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"\n'
    printf 'export GRADLE_USER_HOME=%q\n' "$tools/gradle-home"
    printf 'export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Dfile.encoding=UTF-8"\n'
} > "$tools/env.sh"

printf 'DALVETER headless tools ready: %s\n' "$tools"
printf 'Source env.sh, then use -PdalveterNativeAi=false and gradle/verify-no-packaging.init.gradle.\n'
printf 'Project: %s\n' "$root"
