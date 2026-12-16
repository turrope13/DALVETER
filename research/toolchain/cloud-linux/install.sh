#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "$0")" && pwd)
dl="$root/downloads"
sdk="$root/sdk"
mkdir -p "$dl" "$sdk"
fetch() {
    local url=$1 file=$2 hash=$3 algo=$4
    if ! printf '%s  %s\n' "$hash" "$file" | "sha${algo}sum" --check --status 2>/dev/null; then
        curl -fsSL --retry 2 --retry-delay 1 --connect-timeout 12 --max-time 200 --proto '=https' --proto-redir '=https' "$url" -o "$file.part" || return 1
        printf '%s  %s\n' "$hash" "$file.part" | "sha${algo}sum" --check || return 1
        mv -- "$file.part" "$file"
    fi
}
zip_install() {
    local url=$1 dest=$2 file=$3 sum=$4 inner=$5
    [[ ! -d $dest ]] || { echo "existing $file"; return; }
    fetch "$url" "$dl/$file" "$sum" 1
    local stage
    stage=$(mktemp -d "$root/extract.XXXXXX")
    unzip -q "$dl/$file" -d "$stage"
    test -f "$stage/$inner/source.properties"
    mkdir -p "$(dirname "$dest")"
    mv -T "$stage/$inner" "$dest"
    rmdir "$stage"
    echo "installed $file"
}
tar_install() {
    local url=$1 dest=$2 file=$3 sum=$4
    [[ ! -d $dest ]] || return
    fetch "$url" "$dl/$file" "$sum" 256
    local stage
    stage=$(mktemp -d "$root/extract.XXXXXX")
    tar -xf "$dl/$file" --strip-components=1 --no-same-owner --no-same-permissions -C "$stage"
    mv -T "$stage" "$dest"
    echo "installed $file"
}
gradle_install() {
    local file=gradle-8.9-bin.zip dest="$root/gradle-8.9" sum=d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab
    [[ ! -d $dest ]] || return
    fetch https://services.gradle.org/distributions/$file "$dl/$file" "$sum" 256 ||
    fetch https://github.com/gradle/gradle-distributions/releases/download/v8.9.0/$file "$dl/$file" "$sum" 256
    local stage
    stage=$(mktemp -d "$root/extract.XXXXXX")
    unzip -q "$dl/$file" -d "$stage"
    mv -T "$stage/gradle-8.9" "$dest"
    rmdir "$stage"
    echo "installed $file"
}
google=https://dl.google.com/android/repository
tar_install 'https://github.com/adoptium/temurin17-binaries/releases/download/jdk-17.0.21.1%2B2/OpenJDK17U-jdk_x64_linux_hotspot_17.0.21.1_2.tar.gz' "$root/jdk-17" temurin-17.tar.gz 0b0ac5eab6db6abaec68c9913bcddb31321e5da411c45073d520d9c125e6f7b4 & pids=($!)
gradle_install & pids+=($!)
zip_install "$google/platform-35_r02.zip" "$sdk/platforms/android-35" platform-35_r02.zip 0bb560a90a7a2cbd0dd8348224d518b638fe7949 android-35 & pids+=($!)
zip_install "$google/build-tools_r35_linux.zip" "$sdk/build-tools/35.0.0" build-tools_r35_linux.zip 2cfaa0bbb2336e9ec18ed3ecea84fa2e2af607bc android-15 & pids+=($!)
zip_install "$google/platform-tools_r37.0.4-linux.zip" "$sdk/platform-tools" platform-tools_r37.0.4-linux.zip ea47cb02c83c6194957d618fe62c3d68bccd7f38 platform-tools & pids+=($!)
zip_install "$google/commandlinetools-linux-13114758_latest.zip" "$sdk/cmdline-tools/19.0" commandlinetools-linux-13114758_latest.zip 5fdcc763663eefb86a5b8879697aa6088b041e70 cmdline-tools & pids+=($!)
zip_install "$google/android-ndk-r26d-linux.zip" "$sdk/ndk/26.3.11579264" android-ndk-r26d-linux.zip fcdad75a765a46a9cf6560353f480db251d14765 android-ndk-r26d & pids+=($!)
cmake_install() {
    local file=cmake-3.22.1-linux.zip dest="$sdk/cmake/3.22.1"
    [[ ! -d $dest ]] || return
    fetch "$google/$file" "$dl/$file" fd0a48b4a758310df8c7aa51f59840ed48fe7ed8 1
    mkdir -p "$(dirname "$dest")"
    local stage
    stage=$(mktemp -d "$root/extract.XXXXXX")
    unzip -q "$dl/$file" -d "$stage"
    test -x "$stage/bin/cmake"
    mv -T "$stage" "$dest"
    echo "installed $file"
}
cmake_install & pids+=($!)
status=0
for pid in "${pids[@]}"; do wait "$pid" || status=1; done
exit "$status"
