"""Offline cross-checks for data that the Android client actually receives."""
import json
from pathlib import Path
import unittest
from photo_policy import app_accepts_license

ROOT = Path(__file__).resolve().parents[2] / "app/src/main/assets/knowledge"


class Encyclopedia55(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        doc = json.loads((ROOT / "catalog-v1.json").read_text(encoding="utf-8"))
        cls.rows = {x["id"]: x for x in doc["articles"]}
        assert len(cls.rows) == len(doc["articles"])
        cls.credits = json.loads((ROOT / "photo-credits.json").read_text(encoding="utf-8"))

    def test_links_and_unique_scientific_names(self):
        names = set()
        for key, row in self.rows.items():
            aliases = row.get("synonyms", [])
            self.assertEqual(len(aliases), len({s.lower().replace("ё", "е") for s in aliases}))
            for other in row.get("relatedIds", []):
                self.assertNotEqual(other, key)
                self.assertFalse(self.rows[other]["isArchived"])
                self.assertIn(key, self.rows[other]["relatedIds"])
            if row.get("scientificName") and not row["isArchived"]:
                name = row["scientificName"].casefold()
                self.assertNotIn(name, names)
                names.add(name)

    def test_field_comparisons_and_warnings(self):
        for dangerous, similar in (("death-cap", "field-mushroom"), ("funeral-bell", "honey-fungus"),
                                   ("false-morel", "morel"), ("panther-cap", "blusher")):
            row = self.rows["fungi-" + dangerous]
            self.assertIn("fungi-" + similar, row["relatedIds"])
            self.assertIn("safety-mushroom-poisoning", row["relatedIds"])
        self.assertNotIn("плюшевый", self.rows["fungi-deadly-webcap"]["title"].lower())
        for row in self.rows.values():
            if row["category"] == "FUNGI":
                self.assertIn("фото", row["body"].lower(), row["id"])

    def test_ported_deeds_are_exact(self):
        for version, country in (("2.0", "de"), ("3.0", "de"), ("3.0", "nl")):
            url = f"https://creativecommons.org/licenses/by-sa/{version}/{country}"
            self.assertTrue(app_accepts_license(f"CC-BY-SA-{version}-{country.upper()}", url))
            self.assertFalse(app_accepts_license(f"CC-BY-SA-{version}", url))
            self.assertFalse(app_accepts_license(f"CC-BY-SA-{version}-{country.upper()}", url + "/extra"))

    def test_added_species_have_evidence_images_and_scope(self):
        for key in ("mammal-manul", "bird-siberian-crane", "fish-amur-sleeper",
                    "plant-lady-slipper", "fungi-austrian-cup"):
            item = self.rows[key]
            self.assertTrue(item["subjects"] and item["regions"] and item["seasonalNotes"])
            self.assertEqual({"TAXONOMY", "RUSSIAN_OCCURRENCES"}, {e["kind"] for e in item["evidence"]})
            self.assertEqual(item["imageAssetPath"], self.credits[key]["assetPath"])
            self.assertTrue(item["isOfflineAvailable"])

    def test_android_deeds_match_offline_policy(self):
        from check_licenses import APP_MATCHER, matcher_drift
        source = APP_MATCHER.read_text(encoding="utf-8")
        self.assertEqual([], matcher_drift(source))
        self.assertEqual(["CC-BY-SA-3.0-NL"], matcher_drift(
            source.replace("/licenses/by-sa/3.0/nl", "/licenses/by-sa/3.0/de")))
        self.assertEqual(["CC-BY-2.5"], matcher_drift(
            source.replace('"CC-BY-2.5"', '"CC-BY-2.6"')))
