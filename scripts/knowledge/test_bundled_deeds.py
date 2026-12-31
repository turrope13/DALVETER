import unittest
from photo_policy import bundled_license_url, valid_license_url

class BundledDeeds(unittest.TestCase):
    def test_jurisdictions_do_not_change_import(self):
        for version in ('2.0/de', '3.0/de', '3.0/nl'):
            code = 'CC-BY-SA-' + version.upper().replace('/', '-')
            link = 'https://creativecommons.org/licenses/by-sa/' + version
            self.assertTrue(bundled_license_url(code, link))
            self.assertFalse(valid_license_url(code, link))
            for invalid in (link[:-2], link + '?', link + '#', link[:-2] + 'fr',
                            link.replace('org/', 'org.example/')):
                self.assertFalse(bundled_license_url(code, invalid))

    def test_mark_is_not_cc_zero(self):
        mark = 'https://creativecommons.org/publicdomain/mark/1.0/'
        self.assertTrue(bundled_license_url('PUBLIC-DOMAIN', mark))
        self.assertFalse(bundled_license_url('CC0-1.0', mark))
        self.assertFalse(bundled_license_url('PUBLIC-DOMAIN', mark.replace('mark','zero')))
