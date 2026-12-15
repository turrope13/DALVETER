#!/usr/bin/env python3
"""Check an internally built diagnostic APK. Signature verification is separate."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import struct
import zipfile
import zlib

APP = Path(__file__).resolve().parents[2] / "app"
REQUIRED_CLASSES = (
    "ru/dikora/app/MainActivity",
    "ru/dikora/app/data/journal/JournalDatabase_Impl",
    "ru/dikora/app/data/journal/JournalDao_Impl",
    "ru/dikora/app/ui/map/MbTilesReader",
    "ru/dikora/app/data/weather/OfflineAstronomyKt",
    "androidx/compose/runtime/Composer",
    "org/mapsforge/map/reader/MapFile",
    "androidx/startup/InitializationProvider",
    "androidx/core/app/CoreComponentFactory",
    "ru/dikora/app/data/safety/SafetyBootReceiver",
    "ru/dikora/app/data/safety/SafetyReminderReceiver",
)


def require(ok, detail):
    if not ok:
        raise ValueError(detail)


def check_dex(data, classes):
    def u32(offset):
        return struct.unpack_from("<I", data, offset)[0]

    require(data[:4] == b"dex\n" and u32(32) == len(data), "DEX header")
    require(u32(8) == zlib.adler32(data[12:]), "DEX Adler32")
    require(data[12:32] == hashlib.sha1(data[32:]).digest(), "DEX SHA-1")
    require(u32(96) <= len(data) // 32, "DEX class count")
    for index in range(u32(96)):
        type_id = u32(u32(100) + index * 32)
        string_id = u32(u32(68) + type_id * 4)
        offset = u32(u32(60) + string_id * 4)
        for _ in range(5):
            if data[offset] <= 127:
                break
            offset += 1
        else:
            raise ValueError("Malformed DEX string length")
        name = data[offset + 1:data.index(b"\x00", offset + 1)]
        require(name not in classes, "Duplicate DEX class")
        require(not name.startswith((b"Lorg/junit/", b"Lorg/robolectric/")), "Test library in APK")
        classes.add(name)


def check_elf(data, name):
    require(data[:4] == b"\x7fELF" and data[5] == 1, name)
    if data[4] == 2:
        offset = struct.unpack_from("<Q", data, 32)[0]
        size, count = struct.unpack_from("<HH", data, 54)
        layout = "<IIQQQQQQ"
    else:
        require(data[4] == 1, name)
        offset = struct.unpack_from("<I", data, 28)[0]
        size, count = struct.unpack_from("<HH", data, 42)
        layout = "<IIIIIIII"
    require(size >= struct.calcsize(layout) and offset + size * count <= len(data), name)
    loads = 0
    for i in range(count):
        fields = struct.unpack_from(layout, data, offset + i * size)
        if fields[0] == 1:
            loads += 1
            base = 2 if data[4] == 2 else 1
            require(fields[-1] >= 16384 and (fields[base] - fields[base+1]) % 16384 == 0, name)
    require(loads, name)
    print(name, loads, "aligned LOAD segments")


def verify(apk):
    classes = set()
    with apk.open("rb") as stream, zipfile.ZipFile(apk) as archive:
        items = archive.infolist()
        require(len(items) <= 50000 and sum(i.file_size for i in items) < 1024**3, "APK size")
        require(len(items) == len(set(archive.namelist())), "Duplicate paths")
        for item in items:
            path = PurePosixPath(item.filename)
            require(not path.is_absolute() and ".." not in path.parts and
                    "\\" not in item.filename and item.file_size < 256 * 1024**2, str(path))
            if path.suffix == ".dex":
                check_dex(archive.read(item), classes)
            if path.suffix in (".arsc", ".so"):
                stream.seek(item.header_offset + 26)
                offset = item.header_offset + 30 + sum(struct.unpack("<HH", stream.read(4)))
                alignment = 16384 if path.suffix == ".so" else 4
                require(item.compress_type == zipfile.ZIP_STORED and offset % alignment == 0, str(path))
                if path.suffix == ".so":
                    check_elf(archive.read(item), str(path))
        require(archive.testzip() is None, "ZIP CRC")
        for name in REQUIRED_CLASSES:
            require(("L" + name + ";").encode() in classes, name)
        for name in ("AndroidManifest.xml", "classes.dex", "resources.arsc",
                     "META-INF/services/kotlinx.coroutines.internal.MainDispatcherFactory"):
            require(name in archive.NameToInfo, name)
        assets = [f for f in (APP / "src/main/assets").rglob("*") if f.is_file()]
        for file in assets:
            require(archive.read(file.relative_to(APP / "src/main").as_posix()) == file.read_bytes(), str(file))
        catalog = json.loads(archive.read("assets/knowledge/catalog-v1.json"))
        active = sum(not a.get("isArchived") and a.get("sourceStatus") != "WITHDRAWN"
                     for a in catalog["articles"])
        print("CRC OK. Classes", len(classes), "assets", len(assets),
              "revision", catalog["revision"], "active", active)
    with apk.open("rb") as source:
        print("SHA256", hashlib.file_digest(source, "sha256").hexdigest())


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    verify(parser.parse_args().apk)
