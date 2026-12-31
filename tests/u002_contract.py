"""Static checks complement the device matrix. Run from the repository root."""
from pathlib import Path
import unittest

ui = Path("app/src/main/java/ru/dikora/app/ui")
def screen(name):
    return (ui / "screens" / (name + ".kt")).read_text()

class ReferenceContracts(unittest.TestCase):
    def test_offline_metadata_can_wrap(self):
        entry = screen("OfflineCenterScreen").split("fun OfflineEntryCard")[1].split("fun OfflineInsightCard")[0]
        self.assertTrue("FlowRow(" in entry)

    def test_shared_dialogs(self):
        for name in ("DalveterLicensesDialog", "AppearanceScreen", "BackupCenterSection"):
            with self.subTest(name=name):
                self.assertTrue("ReferenceDialog(" in screen(name))

    def test_equal_nested_thumbnails(self):
        for name in ("ReleaseV109NatureLibrary", "ReleaseV1Shell"):
            with self.subTest(name=name):
                self.assertTrue("ReferencePhotoRow(" in screen(name))

    def test_route_stop_grouping(self):
        self.assertRegex(screen("ReleaseV111LocalRouteScreen").split("key(point.id) {")[1][:90], r"ReferenceCard")

    def test_filter_target(self):
        self.assertTrue("ReferenceFilter(" in screen("CommunityScreen"))
        self.assertTrue("heightIn(min = 48.dp)" in screen("ReferenceComponents"))

    def test_catalog_favorite_filter(self):
        browser = screen("ReleaseV1Shell").split("fun ReleaseV102SpeciesBrowser")[1]
        self.assertTrue("loadPublicCatalog()" in browser)
        self.assertTrue("u002-favorites" in browser)
        self.assertTrue("article.id in" in browser)

if __name__ == "__main__":
    unittest.main(verbosity=2)
