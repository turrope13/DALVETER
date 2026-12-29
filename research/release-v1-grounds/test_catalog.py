"""Offline asset integrity checks; not proof of current legal status or operator availability."""
import json
import re
import sys
import unittest
from datetime import date
from pathlib import Path
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[2]
ASSET = ROOT / "app/src/main/assets/release_v1/hunting_grounds.json"


def https(url):
    p = urlparse(url)
    return p.scheme == "https" and bool(p.hostname) and p.username is None and p.password is None


class CatalogTests(unittest.TestCase):
    def setUp(self):
        self.assertTrue(ASSET.is_file(), "GROUNDS_CATALOG_ASSET_MISSING")
        self.catalog = json.loads(ASSET.read_text(encoding="utf-8"))
        self.entries = self.catalog["entries"]

    def test_partial_coverage_and_unique_ids(self):
        self.assertEqual(self.catalog["schemaVersion"], 1)
        self.assertEqual(self.catalog["coverageStatus"], "PARTIAL")
        self.assertEqual(len(self.entries), 28)
        ids = [e["id"] for e in self.entries]
        self.assertEqual(len(ids), len(set(ids)))
        self.assertEqual(set(ids), {
            "borisovskoe", "tiss", "nazarechye", "energiya-pskov", "povetlujye", "kozhinskoe",
            "belka-tver", "zarechie-yaroslavl", "l-trans-karelia", "volkovskoe", "novokozulskii",
            "dubrovinskoe", "trofey-tatarstan", "meshcherskoe-dorofeevo", "moskvoretskoe-krasnovidovo",
            "manuilovskoe", "kluchi-chelyabinsk",
            "bober-bashkortostan", "krutoe-ryazan", "krasnyi-olen-tyumen", "obdyr-komi",
            "lesnoi-kordon-samara", "novosergievskoe", "anerid-kaluga", "naprudnovskoe-kostroma",
            "vroooir-voronezh", "variant-arkhangelsk", "zateryannyi-kumir-altai",
        })
        self.assertEqual(sum(len(e["contacts"]) for e in self.entries), 45)
        self.assertEqual(sum(len(e["prices"]) for e in self.entries), 53)
        self.assertTrue(all(re.fullmatch(r"[a-z0-9-]+", i) for i in ids))
        self.assertEqual(len(set(e["region"] for e in self.entries)), 27)

    def test_all_entries_have_contact_and_provenance(self):
        for e in self.entries:
            self.assertTrue(all(e[k] for k in ("name", "region", "locality", "operator", "website")))
            self.assertEqual(e["registryStatus"], "UNCONFIRMED")
            self.assertTrue(https(e["website"]))
            self.assertTrue(e["contacts"])
            self.assertTrue(e["sourceUrls"])
            self.assertTrue(all(https(u) for u in e["sourceUrls"]))
            date.fromisoformat(e["checkedAt"])
            for c in e["contacts"]:
                self.assertIn(c["kind"], {"phone", "email"})
                self.assertTrue(c["value"])
                self.assertIn(c["sourceUrl"], e["sourceUrls"])

    def test_price_claims_scoped_and_historical_not_current(self):
        for e in self.entries:
            self.assertTrue(e["prices"])
            for p in e["prices"]:
                self.assertIs(type(p["amountRub"]), int)
                self.assertGreater(p["amountRub"], 0)
                self.assertIn(p["qualifier"], {"PUBLISHED", "FROM", "HISTORICAL"})
                self.assertTrue(p["unit"])
                self.assertTrue(p["label"])
                self.assertTrue(p["period"])
                date.fromisoformat(p["checkedAt"])
                self.assertIn(p["sourceUrl"], e["sourceUrls"])
        self.assertTrue(all(p["qualifier"] == "HISTORICAL" for e in self.entries if e["id"] in {"kozhinskoe", "novosergievskoe"} for p in e["prices"]))

    def test_coordinates_are_only_explicitly_labeled_office(self):
        coords = [(e, e.get("coordinates")) for e in self.entries if e.get("coordinates")]
        self.assertEqual(len(coords), 1)
        e, c = coords[0]
        self.assertEqual(e["id"], "kozhinskoe")
        self.assertEqual(e["locationStatus"], "OFFICE_POINT")
        self.assertEqual(c["kind"], "office")
        self.assertTrue(-90 <= c["latitude"] <= 90 and -180 <= c["longitude"] <= 180)
        self.assertIn(c["sourceUrl"], e["sourceUrls"])
        date.fromisoformat(c["checkedAt"])
        self.assertTrue(all(e.get("boundarySourceUrl") is None for e in self.entries))

if __name__ == "__main__":
    unittest.main()
