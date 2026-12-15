#!/system/bin/sh
# Deterministic header-only test suite; no image decoder required.
set -eu
parser=$(cd "$(dirname "$0")/.." && pwd -P)/webp-header.awk
check() {
  name=$1; size=$2; budget=$3; expected_rc=$4; expected_row=$5; shift 5
  rc=0
  row=$(printf '%s\n' "$*" | LC_ALL=C awk -v size="$size" -v limit="$budget" -f "$parser") || rc=$?
  [ "$rc" = "$expected_rc" ] && [ "$row" = "$(printf '%b' "$expected_row")" ] || {
    echo "$name FAIL: exit=$rc row=$row" >&2; exit 1;
  }
  printf '%s PASS (exit %s)\n' "$name" "$rc"
}
check vp8 30 100000 0 'OK\t100\t200\t80000' 82 73 70 70 22 0 0 0 87 69 66 80 86 80 56 32 10 0 0 0 0 0 0 157 1 42 100 0 200 0
check vp8l 26 100000 0 'OK\t2\t3\t24' 82 73 70 70 18 0 0 0 87 69 66 80 86 80 56 76 5 0 0 0 47 1 128 0 0
check vp8x 30 100000 0 'OK\t256\t128\t131072' 82 73 70 70 22 0 0 0 87 69 66 80 86 80 56 88 10 0 0 0 16 0 0 0 255 0 0 127 0 0
check over 30 100 1 'OVER_BUDGET\t100\t200\t80000' 82 73 70 70 22 0 0 0 87 69 66 80 86 80 56 32 10 0 0 0 0 0 0 157 1 42 100 0 200 0
check boundary 30 20000 0 'OK\t100\t200\t80000' 82 73 70 70 22 0 0 0 87 69 66 80 86 80 56 32 10 0 0 0 0 0 0 157 1 42 100 0 200 0
check wrong_size 32 100000 2 'INVALID\t0\t0\t0' 82 73 70 70 22 0 0 0 87 69 66 80 86 80 56 32 10 0 0 0 0 0 0 157 1 42 100 0 200 0
check truncated 30 100000 2 'INVALID\t0\t0\t0' 82 73 70 70 22 0 0 0 87 69 66 80 86 80 56 32 10 0 0 0
check zero_dimension 30 100000 2 'INVALID\t0\t0\t0' 82 73 70 70 22 0 0 0 87 69 66 80 86 80 56 32 10 0 0 0 0 0 0 157 1 42 0 0 200 0
check bad_version 26 100000 2 'INVALID\t0\t0\t0' 82 73 70 70 18 0 0 0 87 69 66 80 86 80 56 76 5 0 0 0 47 1 128 0 32
check invalid_reserved 30 100000 2 'INVALID\t0\t0\t0' 82 73 70 70 22 0 0 0 87 69 66 80 86 80 56 88 10 0 0 0 16 1 0 0 255 0 0 127 0 0
echo 'PASS: 10 header fixtures'
