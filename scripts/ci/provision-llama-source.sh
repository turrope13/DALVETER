#!/usr/bin/env bash
set -euo pipefail

root=$(git rev-parse --show-toplevel)
target="$root/app/src/main/cpp/llama.cpp"
commit=c07d437bbd417f42b122e767ad42b3298767dca0
tree=7c5456dd885cd2a53d71400869c9c0de6423d24a
test ! -e "$target" && test ! -L "$target" || {
    echo "Refusing to overwrite existing llama.cpp source" >&2
    exit 1
}
tmp=$(mktemp -d "$root/app/src/main/cpp/.llama-provision.XXXXXX")
trap 'rm -rf -- "$tmp"' EXIT
export GIT_TERMINAL_PROMPT=0
git init -q "$tmp/repository"
git -C "$tmp/repository" remote add origin https://github.com/ggml-org/llama.cpp.git
git -C "$tmp/repository" -c credential.helper= fetch --no-tags --depth=1 origin "$commit"
test "$(git -C "$tmp/repository" rev-parse FETCH_HEAD)" = "$commit"
test "$(git -C "$tmp/repository" rev-parse 'FETCH_HEAD^{tree}')" = "$tree"
mkdir "$tmp/source"
git -C "$tmp/repository" archive "$commit" | tar -xf - -C "$tmp/source"
test -s "$tmp/source/CMakeLists.txt"
test -s "$tmp/source/include/llama.h"
test "$(git hash-object "$tmp/source/LICENSE")" = acb96ce78e0486e9dc7602cdcdd2f491c34f335a
cmp "$tmp/source/LICENSE" "$root/app/src/main/assets/licenses/llama-cpp-b4445-mit.txt"
mv -T -- "$tmp/source" "$target"
printf 'Provisioned llama.cpp %s, tree %s\n' "$commit" "$tree"
