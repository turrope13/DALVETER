"""Fully synthetic inputs. Signatures use a disposable in-memory key for the interoperability test."""
import argparse
import json
from pathlib import Path
from tempfile import TemporaryDirectory
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import ec
from .collector import collect
from .model import validate
from .packages import SIGN, apply, build, encode, read

DAY = "2026-01-15"
URL = "https://example.org/d001/fixture"


def fixture(key="lab-perch", version=1, title="Окунь", category="species", values=None):
    fields = values or dict(group="FISH", title=title, summary="Учебная карточка", body="Синтетическое описание.")
    return validate(dict(schema=1, id=key, category=category, region="RU-TOM", scope="Учебная выборка",
                         source=URL, document="D001 synthetic", version=version, published="2026-01-10",
                         detected="2026-01-12", checked=DAY, effective=DAY, ends=None, fresh_until="2027-01-15",
                         status="confirmed", review=dict(ticket="lab-1", proof=URL, point="§1"),
                         values=fields, origin={k: dict(url=URL, point="§1." + k) for k in fields}))


def run(root):
    root.mkdir(exist_ok=True, parents=True)
    key = ec.generate_private_key(ec.SECP256R1())
    public = key.public_key()
    (root / "trusted-public.der").write_bytes(public.public_bytes(
        serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo))
    a, b = fixture(), fixture("lab-pike", title="Щука")
    renamed = dict(fixture(version=2, title="Окунь речной"), effective="2026-01-14")
    cancelled = dict(b, version=2, status="cancelled", review=dict(ticket="lab-2", proof=URL, point="§2"))
    report = []
    with TemporaryDirectory() as work:
        for version, base, changes in [(62, 0, [a, b]), (63, 62, [renamed]), (64, 63, [cancelled])]:
            # Raw observations do not confer approval. Only pre-reviewed fixture objects enter the signer.
            observed = collect(Path(work), "fixture", URL, "json", encode([
                {"id": row["id"], "title": row["values"]["title"], "version": row["version"]}
                for row in ([a, b] if version == 62 else [renamed, b] if version == 63 else [renamed])]))
            package = build(changes, version, base, DAY, lambda data: key.sign(data, SIGN))
            directory = root / str(version)
            directory.mkdir(exist_ok=True)
            for name, value in package.items():
                (directory / name).write_bytes(value)
            diff = apply(Path(work) / "db", read(directory), public, DAY)
            report.append(dict(version=version, collection=observed["status"], discovered=observed["changes"],
                               approved=diff, bytes=sum(map(len, package.values()))))
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    if args.out.exists():
        parser.error("choose an unused output directory")
    print(json.dumps(run(args.out), ensure_ascii=False, indent=2))
