"""Offline regression checks for Commons staging."""
import unittest
import hashlib
import tempfile
from pathlib import Path
from urllib.request import Request
from fetch_commons import approved_url, page_selector, SameHostRedirect, fetch

class CommonsStagingTest(unittest.TestCase):
    def test_numeric_id_and_title(self):
        self.assertEqual(page_selector({"pageId": "123"}), {"pageids": "123"})
        self.assertEqual(page_selector({"fileTitle": "File:Esox Lucius.jpg"}), {"titles": "File:Esox Lucius.jpg"})

    def test_invalid_or_ambiguous_source(self):
        for row in ({}, {"pageId": "-1"}, {"pageId": "01"},
                    {"fileTitle": "File:A|File:B"}, {"fileTitle": "https://example.org"},
                    {"pageId": "1", "fileTitle": "File:A.jpg"}):
            with self.subTest(row=row), self.assertRaises(ValueError):
                page_selector(row)

    def test_redirect_cannot_leave_wikimedia(self):
        host = "upload.wikimedia.org"
        handler = SameHostRedirect(host)
        req = Request("https://upload.wikimedia.org/a")
        for url in ("http://upload.wikimedia.org/b", "https://example.org/b",
                    "https://upload.wikimedia.org@example.org/b",
                    "https://upload.wikimedia.org:8443/b"):
            with self.subTest(url=url), self.assertRaises(ValueError):
                handler.redirect_request(req, None, 302, "Found", {}, url)
        self.assertTrue(approved_url("https://upload.wikimedia.org/b", host))
        self.assertEqual(handler.redirect_request(req, None, 302, "Found", {}, "https://upload.wikimedia.org/b").full_url,
                         "https://upload.wikimedia.org/b")

    def test_bad_url_syntax(self):
        for url in ("https://upload.wikimedia.org/a\\b", "https://upload.wikimedia.org/a\n", "https://[broken"):
            self.assertFalse(approved_url(url, "upload.wikimedia.org"))

    def test_cache_regular_file_and_limits(self):
        url = "https://upload.wikimedia.org/a"
        with tempfile.TemporaryDirectory() as root:
            cache=Path(root)
            p=cache/(hashlib.sha256(url.encode()).hexdigest()+".download")
            p.write_bytes(b"abc")
            self.assertEqual(fetch(url,"upload.wikimedia.org",3,cache),p)
            with self.assertRaises(ValueError):
                fetch(url,"upload.wikimedia.org",2,cache)

    def test_cache_rejects_directory_or_link(self):
        url="https://upload.wikimedia.org/a"
        with tempfile.TemporaryDirectory() as root:
            cache=Path(root)
            p=cache/(hashlib.sha256(url.encode()).hexdigest()+".download")
            p.mkdir()
            with self.assertRaises(ValueError):
                fetch(url,"upload.wikimedia.org",10,cache)
            p.rmdir()
            target=cache/"private"
            target.write_bytes(b"secret")
            p.symlink_to(target)
            with self.assertRaises(ValueError):
                fetch(url,"upload.wikimedia.org",10,cache)
            self.assertEqual(target.read_bytes(),b"secret")

if __name__ == "__main__":
    unittest.main()
