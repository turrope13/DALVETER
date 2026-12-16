import hashlib
import json
import tempfile
import unittest
from pathlib import Path

from audit_android_knowledge_assets import audit


class AndroidKnowledgeAssetsTest(unittest.TestCase):
    def fixture(self, assets):
        photos = assets / "knowledge" / "photos"
        photos.mkdir(parents=True)
        rows = []
        for payload in (b"synthetic cover", b"synthetic second photo"):
            digest = hashlib.sha256(payload).hexdigest()
            path = f"knowledge/photos/{digest}.webp"
            (assets / path).write_bytes(payload)
            rows.append({"assetPath": path, "sha256": digest, "identityReviewed": True})
        cover, second = rows
        cover["gallery"] = [second]
        self.save(assets, cover["assetPath"], cover)
        return cover, second

    def save(self, assets, cover, credits):
        def write(name, content):
            (assets / "knowledge" / name).write_text(json.dumps(content), encoding="utf-8")
        write("catalog-v1.json", {"articles": [{"id": "fixture", "imageAssetPath": cover}]})
        write("photo-credits.json", {"fixture": credits})

    def run_fixture(self, modify, expected):
        with tempfile.TemporaryDirectory() as td:
            assets = Path(td)
            cover, second = self.fixture(assets)
            modify(assets, cover, second)
            self.assertEqual(audit(assets)["issues"], expected)

    def test_linked_cover_and_gallery_are_valid(self):
        self.run_fixture(lambda *_: None, [])

    def test_missing_gallery_file_is_rejected(self):
        self.run_fixture(lambda root, _, row: (root / row["assetPath"]).unlink(),
                         ["missing-photo-file"])

    def test_modified_image_bytes_are_rejected(self):
        self.run_fixture(lambda root, row, _: (root / row["assetPath"]).write_bytes(b"changed"),
                         ["photo-bytes-digest-mismatch"])

    def test_catalog_pointing_to_different_credited_photo_is_rejected(self):
        self.run_fixture(lambda root, cover, other: self.save(root, other["assetPath"], cover),
                         ["catalog-cover-does-not-match-credit"])

    def test_extra_photo_is_reported_not_removed(self):
        def extra(root, *_):
            file = root / "knowledge/photos/extra.webp"
            file.write_bytes(b"not listed in the catalog")
            self.assertIn("unreferenced-photo-file", audit(root)["issues"])
            self.assertTrue(file.is_file())
        self.run_fixture(extra, ["unreferenced-photo-file"])


if __name__ == "__main__":
    unittest.main()
