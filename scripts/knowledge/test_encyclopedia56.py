"""Acceptance checks that use only the offline assets and public evidence snapshot."""
import json
import unittest
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "app/src/main/assets/knowledge"
TAXA = {"FISH", "PLANTS", "FUNGI", "INSECTS", "ARACHNIDS", "REPTILES",
        "AMPHIBIANS", "BIRDS", "MAMMALS"}


class Encyclopedia56(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        doc = json.loads((ASSETS / "catalog-v1.json").read_text(encoding="utf-8"))
        cls.rows = {x["id"]: x for x in doc["articles"]}
        cls.credits = json.loads((ASSETS / "photo-credits.json").read_text(encoding="utf-8"))

    def test_scoped_evidence_is_present_without_blanket_verification(self):
        for row in self.rows.values():
            if row["category"] in TAXA and not row["isArchived"]:
                self.assertTrue(row["evidence"], row["id"])
                if row["catalogRevision"] == 56:
                    self.assertNotEqual("VERIFIED", row["sourceStatus"])
        for key in ["fish-whitefish", "mammals-bat", "plants-willow", "arachnids-wolf-spiders"]:
            self.assertFalse(self.rows[key].get("scientificName"))
            self.assertTrue(self.rows[key]["synonyms"])

    def test_check_new_taxon_keys_against_occurrence_scope(self):
        for row in self.rows.values():
            if row["catalogRevision"] != 56:
                continue
            for item in row.get("evidence", []):
                if item["kind"] == "RUSSIAN_OCCURRENCES" and item["checkedOn"] == "2026-12-27":
                    u = urlsplit(item["sourceUrl"])
                    self.assertEqual("api.gbif.org", u.hostname)
                    q = parse_qs(u.query)
                    self.assertEqual(["RU"], q["country"])
                    self.assertEqual(["0"], q["limit"])
                    self.assertTrue(q["taxon_key"][0].isdigit())
        self.assertEqual("https://www.gbif.org/species/5240323",
                         self.rows["fungi-destroying-angel"]["sourceUrl"])

    def test_new_species_are_distinct_and_sourced(self):
        for key in ["mammal-caspian-seal", "bird-harlequin-duck", "bird-king-eider",
                    "bird-little-bustard", "fish-arctic-char", "fish-tugun",
                    "plant-dwarf-lily", "plant-large-slipper", "fungi-red-cage",
                    "fungi-coral-tooth", "fungi-brown-rollrim"]:
            row = self.rows[key]
            self.assertTrue(row["scientificName"] and row["regions"] and row["subjects"])
            self.assertEqual({"TAXONOMY", "RUSSIAN_OCCURRENCES"},
                             {item["kind"] for item in row["evidence"]})
            self.assertTrue(row["sourceUrl"].startswith("https://"))
            self.assertNotIn("gbif.org", row["sourceUrl"])

    def test_new_photo_attribution_and_replaced_covers(self):
        for key in ["fish-bream", "fish-chub", "bird-great-spotted-woodpecker",
                    "fish-greenland-halibut", "fish-herring", "fungi-puffball"]:
            self.assertIn("inaturalist.org/photos/", self.credits[key]["sourceUrl"])
        for key, credit in self.credits.items():
            if "inaturalist.org/photos/" not in credit["sourceUrl"]:
                continue
            photo_id = credit["sourceUrl"].rstrip("/").split("/")[-1]
            self.assertIn("/photos/" + photo_id + "/", credit["originalUrl"])
            self.assertEqual("CC-BY-4.0", credit["license"])
            self.assertIn(self.rows[key]["scientificName"], credit["description"])

    def test_field_alerts(self):
        rollrim = self.rows["fungi-brown-rollrim"]
        self.assertIn("Ядовитый", rollrim["summary"])
        self.assertIn("safety-mushroom-poisoning", rollrim["relatedIds"])
        urgent = self.rows["safety-hypothermia-field"]
        self.assertIn("112", urgent["summary"])
        self.assertIn("Не растирай", urgent["body"])
        self.assertIn("safety-cold-water", urgent["relatedIds"])
        self.assertNotIn("+2…+10", urgent["body"])

    def test_safety_advice_is_scoped(self):
        water = self.rows["guide-water-purification-field"]
        self.assertIn("химическ", water["summary"])
        self.assertNotIn("универсальный", water["body"])
        self.assertIn("112", self.rows["guide-navigation-without-gps"]["body"])
        self.assertNotIn("переправы", self.rows["guide-knots-camp-basics"]["summary"])
        for key in ["guide-water-purification-field", "guide-navigation-without-gps",
                    "guide-fire-in-rain", "gear-first-aid-kit"]:
            self.assertEqual(["SAFETY_GUIDANCE"], [e["kind"] for e in self.rows[key]["evidence"]])
