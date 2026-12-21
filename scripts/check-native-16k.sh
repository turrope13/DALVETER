#!/usr/bin/env bash
set -euo pipefail

if (( $# != 1 )) || [[ ! -d "$1" ]]; then
    echo "Использование: $0 <каталог нативных библиотек выбранной сборки>" >&2
    exit 2
fi

check_program_headers() {
    python3 -I -c 'import re
import sys

PAGE = 0x4000
ADDRESS_SPACE = 1 << 64
HEX = re.compile(r"0x[0-9a-fA-F]{1,16}")
FLAGS = re.compile(r"R?W?E?")

def inspect(lines):
    loads = []
    relro = None
    for line in lines:
        fields = line.split()
        if not fields or fields[0] not in ("LOAD", "GNU_RELRO"):
            continue
        kind = fields[0]
        # --wide prints one entry per line; GNU readelf may split R E, LLVM may
        # print RW together. The final field is p_align, not part of p_flags.
        if (not 7 <= len(fields) <= 10 or
                not all(HEX.fullmatch(field) for field in [*fields[1:6], fields[-1]]) or
                not FLAGS.fullmatch("".join(fields[6:-1]))):
            raise ValueError(f"Некорректные поля сегмента {kind}")
        offset, start, _, filesz, memsz = (int(field, 16) for field in fields[1:6])
        end = start + memsz
        if filesz > memsz or offset + filesz >= ADDRESS_SPACE or end >= ADDRESS_SPACE:
            raise ValueError(f"Некорректный диапазон сегмента {kind}")
        flags = "".join(fields[6:-1])
        if kind == "LOAD":
            align = int(fields[-1], 16)
            if align < PAGE or align & (align - 1) or (start - offset) % align:
                raise ValueError("Несовместимый сегмент LOAD: смещение, адрес или выравнивание")
            loads.append((start, end, "W" in flags))
        else:
            if relro is not None or not memsz:
                raise ValueError("Неоднозначный или пустой сегмент GNU_RELRO")
            relro = (start, end, filesz)
    if not loads:
        raise ValueError("Сегменты LOAD отсутствуют")
    # An ELF without RELRO has no RELRO boundary to test. This is not a
    # hardening check and does not create a policy requiring the segment.
    if relro is None:
        return "RELRO_ABSENT"
    start, end, filesz = relro
    writable = [(lo, hi) for lo, hi, can_write in loads if can_write and lo < hi]
    owners = [hi for lo, hi in writable if lo <= start < hi]
    if len(owners) != 1 or start + filesz > owners[0]:
        raise ValueError("GNU_RELRO не соответствует одному записываемому сегменту LOAD")
    owner_end = owners[0]
    # Android 15 Bionic linker_phdr.cpp protects whole pages, rounding the
    # RELRO start down and the end up. LLVM may count trailing page padding
    # in p_memsz, but that padding cannot outgrow the last page of the owning LOAD.
    protect_lo = start - start % PAGE
    protect_hi = (end + PAGE - 1) & -PAGE
    owner_page_end = (owner_end + PAGE - 1) & -PAGE
    if protect_hi >= ADDRESS_SPACE or protect_hi > owner_page_end:
        raise ValueError("GNU_RELRO выходит за последнюю страницу своего сегмента LOAD")

    def hits_writable(lo, hi):
        return any(max(lo, rw_lo) < min(hi, rw_hi) for rw_lo, rw_hi in writable)

    # Every mapped writable byte outside the declared RELRO, including
    # bytes in a distinct LOAD on either rounded page, must stay writable.
    if hits_writable(protect_lo, start):
        raise ValueError("GNU_RELRO защищает записываемые данные перед началом сегмента")
    if hits_writable(min(end, owner_end), protect_hi):
        raise ValueError("GNU_RELRO защищает записываемые данные после сегмента")
    return "RELRO_PASS"

try:
    print("  " + inspect(sys.stdin))
except ValueError as exc:
    sys.exit(f"  {exc}")'
}

list=$(mktemp)
trap 'rm -f -- "$list"' EXIT
# Do not hide find errors in process substitution.
find "$1" -type f -name '*.so' -print0 > "$list"
status=0
count=0
while IFS= read -r -d '' library; do
    (( count += 1 ))
    echo "$library"
    if ! headers=$(LC_ALL=C readelf --wide --program-headers "$library"); then
        status=1
        continue
    fi
    if ! check_program_headers <<< "$headers"; then
        status=1
    fi
    if ! readelf --wide --dynamic "$library" | awk '/NEEDED/ { print "  " $NF }'; then
        status=1
    fi
done < "$list"

if (( count == 0 )); then
    echo "В каталоге нет библиотек .so" >&2
    exit 2
fi

exit "$status"
