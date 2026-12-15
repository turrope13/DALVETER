"""Verify local pinned tools. Extract only the AAR entries consumed by the build."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import xml.etree.ElementTree as ET
import zipfile

out = Path(os.environ["DV_DIAGNOSTIC"])
tools = Path(__file__).with_name("tools.json")
for name, entry in json.loads(tools.read_text()).items():
    file = out / name
    file.parent.mkdir(exist_ok=True, parents=True)
    if not file.is_file():
        raise FileNotFoundError(f"Provision the locked tool locally: {name}")
    with file.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != entry["sha256"]:
            raise ValueError(f"Hash mismatch: {name}")
aapt = out / "aapt2"
with zipfile.ZipFile(out / "aapt.jar") as source:
    aapt.write_bytes(source.read("aapt2"))
aapt.chmod(0o700)

jars, overlays, packages = [], [], set()
for index, path in enumerate((out / "runtime.txt").read_text().splitlines()):
    if path.endswith(".jar"):
        jars.append(path)
        continue
    if not path.endswith(".aar"):
        raise ValueError(path)
    target = out / "libraries" / str(index)
    target.mkdir(parents=True)
    with zipfile.ZipFile(path) as aar:
        package = ET.fromstring(aar.read("AndroidManifest.xml")).get("package")
        if package:
            packages.add(package)
        for name in aar.namelist():
            if name.endswith("/"):
                continue
            if name == "classes.jar" or (name.startswith("libs/") and name.endswith(".jar")):
                jars.append(aar.extract(name, target))
            elif name.startswith("res/"):
                aar.extract(name, target)
    if (target / "res").exists():
        subprocess.run([aapt, "compile", "--dir", target / "res", "-o", target / "res.zip"], check=True)
        overlays.append(str(target / "res.zip"))
(out / "cp").write_text(os.pathsep.join(jars))
(out / "packages").write_text(":".join(sorted(packages)))
(out / "overlays").write_text("\n".join(reversed(overlays)) + "\n")
