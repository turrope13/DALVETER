#!/usr/bin/env bash
set -euo pipefail
scripts=$(cd "$(dirname "$0")/.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
mkdir -p "$scratch/bin" "$scratch/build/first" "$scratch/build/second"
export PATH="$scratch/bin:$PATH"
export MOCK_SYMBOLS="$scratch/symbols"
export MOCK_MODE=valid
cat > "$MOCK_SYMBOLS" <<'SYMBOLS'
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeInit T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeLoadModel T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeCreateContext T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeTokenize T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeEval T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeSampleNext T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeTokenPiece T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeIsEog T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeFreeContext T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeFreeModel T 0 1
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeGetModelArch T 0 1
SYMBOLS
cat > "$scratch/bin/readelf" <<'MOCK'
#!/usr/bin/env bash
case "$2" in
    --file-header)
        echo '  Class: ELF64'
        if [[ "$MOCK_MODE" == wrong_arch && "$3" == */second/* ]]; then
            echo '  Machine: Advanced Micro Devices X86-64'
        else
            echo '  Machine: AArch64'
        fi ;;
    --program-headers)
        case "$MOCK_MODE" in
            bad_align) echo '  LOAD 0x0 0x0 0x0 0x1 0x1 R E 0x1000' ;;
            malformed) echo '  LOAD 0x0 0x0 0x0 0x1 0x1 R E invalid' ;;
            incongruent) echo '  LOAD 0x4000 0x0 0x0 0x1 0x1 R E 0x8000' ;;
            no_load) echo '  NOTE 0x0 0x0 0x0 0x1 0x1 R 0x4000' ;;
            relro_*)
                echo '  Type           Offset   VirtAddr           PhysAddr           FileSiz MemSiz  Flg Align'
                echo '  LOAD           0x000000 0x0000000000000000 0x0000000000000000 0x000680 0x000680 R E 0x4000'
                case "$MOCK_MODE" in
                    relro_own_prefix)
                        echo '  LOAD 0x004000 0x0000000000004000 0x0 0x4000 0x4000 RW 0x4000'
                        echo '  GNU_RELRO 0x4800 0x4800 0x0 0x3800 0x3800 R 0x1' ;;
                    relro_previous_page|relro_previous_writable)
                        case "$MOCK_MODE" in
                            relro_previous_page) echo '  LOAD 0x001000 0x0000000000001000 0x0 0x3000 0x3000 RW 0x4000' ;;
                            relro_previous_writable) echo '  LOAD 0x004000 0x0000000000004000 0x0 0x600 0x600 RW 0x4000' ;;
                        esac
                        echo '  LOAD 0x000680 0x0000000000004680 0x0 0x1000 0x2980 RW 0x4000'
                        echo '  GNU_RELRO 0x680 0x4680 0x0 0x980 0x3980 R 0x1' ;;
                    relro_last_page_padding|relro_excess_padding)
                        echo '  LOAD 0x000680 0x0000000000004680 0x0 0x1d8 0x980 RW 0x4000'
                        if [[ "$MOCK_MODE" == relro_last_page_padding ]]; then
                            echo '  GNU_RELRO 0x680 0x4680 0x0 0x1d8 0x3980 R 0x1'
                        else
                            echo '  GNU_RELRO 0x680 0x4680 0x0 0x1d8 0x7980 R 0x1'
                        fi ;;
                    relro_aligned_padding|relro_cover_next)
                        echo '  LOAD 0x000680 0x0000000000004680 0x0 0x1000 0x2980 RW 0x4000'
                        echo '  GNU_RELRO 0x680 0x4680 0x0 0x980 0x3980 R 0x1'
                        if [[ "$MOCK_MODE" == relro_cover_next ]]; then
                            echo '  LOAD 0x003000 0x0000000000007000 0x0 0x200 0x200 RW 0x4000'
                        fi ;;
                    relro_dedicated|relro_adjacent_writable|relro_separate)
                        echo '  LOAD           0x000680 0x0000000000004680 0x0000000000004680 0x0001d8 0x000980 RW  0x4000'
                        echo '  GNU_RELRO      0x000680 0x0000000000004680 0x0000000000004680 0x0001d8 0x000980 R   0x1'
                        case "$MOCK_MODE" in
                            relro_adjacent_writable) echo '  LOAD 0x001000 0x0000000000005000 0x0 0x100 0x100 RW 0x4000' ;;
                            relro_separate) echo '  LOAD 0x004000 0x0000000000008000 0x0 0x100 0x100 RW 0x4000' ;;
                        esac ;;
                    *)
                        echo '  LOAD           0x000680 0x0000000000004680 0x0000000000004680 0x001000 0x004980 R W 0x4000'
                        case "$MOCK_MODE" in
                            relro_aligned) echo '  GNU_RELRO 0x680 0x4680 0x4680 0x980 0x3980 R 0x1' ;;
                            relro_weak) echo '  GNU_RELRO 0x680 0x4680 0x4680 0x980 0x980 R 0x1' ;;
                            relro_malformed) echo '  GNU_RELRO 0x680 0x4680 0x4680 0x980 invalid R 0x1' ;;
                            relro_no_owner) echo '  GNU_RELRO 0x680 0xc680 0xc680 0x980 0x3980 R 0x1' ;;
                            relro_overflow) echo '  GNU_RELRO 0x680 0xffffffffffffffff 0x0 0x1 0x2 R 0x1' ;;
                            relro_duplicate)
                                echo '  GNU_RELRO 0x680 0x4680 0x4680 0x980 0x3980 R 0x1'
                                echo '  GNU_RELRO 0x680 0x4680 0x4680 0x980 0x3980 R 0x1' ;;
                            *) exit 99 ;;
                        esac ;;
                esac ;;
            *) echo '  LOAD 0x0 0x0 0x0 0x1 0x1 R E 0x4000' ;;
        esac ;;
    --dynamic) echo '  (NEEDED) Shared library: [libc.so]' ;;
    *) exit 99 ;;
esac
MOCK
cat > "$scratch/bin/nm" <<'MOCK'
#!/usr/bin/env bash
[[ "$1" == -D && "$2" == --defined-only && "$3" == --format=posix ]] || exit 99
if [[ "$MOCK_MODE" == partial_symbol && "$4" == */second/* ]]; then
    sed '1s/ T /_extra T /' "$MOCK_SYMBOLS"
elif [[ "$MOCK_MODE" == undefined_symbol && "$4" == */second/* ]]; then
    sed '1s/ T / U /' "$MOCK_SYMBOLS"
else
    cat "$MOCK_SYMBOLS"
fi
MOCK
chmod +x "$scratch/bin/readelf" "$scratch/bin/nm"
touch "$scratch/build/first/libdikora_llama_jni.so" "$scratch/build/second/libdikora_llama_jni.so"
for mode in valid relro_aligned relro_aligned_padding relro_dedicated relro_separate \
    relro_previous_page relro_last_page_padding; do
    export MOCK_MODE="$mode"
    result=$(bash "$scripts/check-native-jni.sh" "$scratch/build")
    printf '%s\n' "$result"
    if [[ "$mode" == valid ]]; then
        [[ "$(grep -Fxc '  RELRO_ABSENT' <<< "$result")" == 2 ]]
        ! grep -Fxq '  RELRO_PASS' <<< "$result" || exit 1
    else
        [[ "$(grep -Fxc '  RELRO_PASS' <<< "$result")" == 2 ]]
        ! grep -Fxq '  RELRO_ABSENT' <<< "$result" || exit 1
    fi
done
for mode in wrong_arch partial_symbol undefined_symbol bad_align malformed incongruent no_load \
    relro_weak relro_adjacent_writable relro_malformed relro_no_owner relro_overflow relro_duplicate \
    relro_cover_next relro_own_prefix relro_previous_writable relro_excess_padding; do
    export MOCK_MODE="$mode"
    if bash "$scripts/check-native-jni.sh" "$scratch/build"; then
        echo "Unexpected acceptance: $mode" >&2
        exit 1
    fi
done
mkdir "$scratch/empty"
if bash "$scripts/check-native-jni.sh" "$scratch/empty"; then exit 1; fi
echo 'Native verification policy tests passed'
