import unittest
from photo_policy import LICENSE_PATHS, app_accepts_license, license_findings, safe_https, valid_license_url

class PhotoPolicyTest(unittest.TestCase):
    def test_allowed_license_versions(self):
        for code, path in LICENSE_PATHS.items():
            with self.subTest(code=code):
                self.assertTrue(valid_license_url(code, "https://creativecommons.org" + path))
                self.assertTrue(valid_license_url(code, "https://creativecommons.org" + path + "/deed.en"))

    def test_rejects_wrong_license_and_untrusted_url(self):
        for url in (
            "https://creativecommons.org/licenses/by-sa/4.0",
            "https://creativecommons.org/licenses/by/3.0",
            "https://creativecommons.org/licenses/by/4.0?",
            "https://creativecommons.org/licenses/by/4.0#",
            "https://creativecommons.org:8443/licenses/by/4.0",
            "https://creativecommons.org@example.org/licenses/by/4.0",
            "https://creativecommons.org/licenses/by/4.0/deed.en/extra",
        ):
            with self.subTest(url=url):
                self.assertFalse(valid_license_url("CC-BY-4.0", url))
        self.assertFalse(valid_license_url("CC-BY-NC-4.0", "https://creativecommons.org/licenses/by-nc/4.0"))

    def test_app_accepts_the_same_deeds_and_rejects_a_file_page(self):
        for code, path in LICENSE_PATHS.items():
            url = "https://creativecommons.org" + path
            self.assertTrue(app_accepts_license(code, url))
        self.assertFalse(app_accepts_license("Public domain", "https://commons.wikimedia.org/wiki/File:Example.jpg"))

    def test_app_license_must_match_exact_supported_deed_version(self):
        for code, path in (
            ("CC BY-SA 4.0", "/licenses/by-sa/2.0"),
            ("CC-BY-BOGUS", "/licenses/by/.."),
            ("CC-BY-SA-4.0", "/licenses/by-sa/999.0"),
            ("CC-BY-4.0", "/licenses/by/4.0?"),
        ):
            with self.subTest(code=code, path=path):
                self.assertFalse(app_accepts_license(code, "https://creativecommons.org" + path))
        for url in (
            "HTTPS://creativecommons.org/licenses/by/4.0",
            "https://CREATIVECOMMONS.ORG/licenses/by/4.0",
            "https://creativecommons.org:0443/licenses/by/4.0",
            "https://creativecommons.org/licenses/by/%34.0",
        ):
            with self.subTest(url=url):
                self.assertFalse(app_accepts_license("CC-BY-4.0", url))
        self.assertTrue(app_accepts_license("CC BY-SA 4.0", "https://creativecommons.org/licenses/by-sa/4.0/deed.en"))
        self.assertTrue(app_accepts_license("CC0", "https://creativecommons.org/publicdomain/zero/1.0/"))

    def test_app_license_length_matches_kotlin_limit(self):
        prefix = "https://creativecommons.org/licenses/by/4.0/deed."
        at_limit = prefix + "a" * (4096 - len(prefix))
        self.assertTrue(app_accepts_license("CC-BY-4.0", at_limit))
        self.assertFalse(app_accepts_license("CC-BY-4.0", at_limit + "a"))

    def test_findings_name_the_article_when_the_deed_does_not_match(self):
        catalog = {"articles": [{"id": "bird", "imageAssetPath": "knowledge/photos/bird.webp"}]}
        credits = {"bird": {"assetPath": "knowledge/photos/bird.webp", "license": "CC-BY-4.0",
                            "licenseUrl": "https://commons.wikimedia.org/wiki/File:Bird.jpg"}}
        self.assertEqual(["bird: cover license 'CC-BY-4.0' does not match 'https://commons.wikimedia.org/wiki/File:Bird.jpg'"],
                         license_findings(catalog, credits))
        credits["bird"]["licenseUrl"] = "https://creativecommons.org/licenses/by/4.0"
        self.assertEqual([], license_findings(catalog, credits))

    def test_rejects_whitespace_and_credentials(self):
        for url in (" https://example.org/a", "https://example.org/a\n",
                    "https://example.org/a b", "https://user@example.org/a"):
            self.assertFalse(safe_https(url))
        self.assertTrue(safe_https("https://example.org/a%20b"))

if __name__ == "__main__":
    unittest.main()
