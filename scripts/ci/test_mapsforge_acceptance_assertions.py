import unittest
import xml.etree.ElementTree as ET
from mapsforge_acceptance_assertions import app_pid,has_app_crash,read_viewport,same_viewport,zoomed_once
ID="49dfda77-9851-4c90-ac99-cc31279f3a9b"
OTHER="49dfda77-9851-4c90-ac99-cc31279f3a9c"

def pref(map_id=ID, zoom=11, lat="54.3", lon="20.4", rotation="0.0", duplicate=False):
    r=ET.Element("map")
    k="viewport."+map_id+"."
    for n,v in (("lat",lat),("lon",lon)):
        ET.SubElement(r,"string",name=k+n).text=v
    ET.SubElement(r,"int",name=k+"zoom",value=str(zoom))
    ET.SubElement(r,"float",name=k+"rotation",value=rotation)
    if duplicate:
        ET.SubElement(r,"int",name=k+"zoom",value=str(zoom))
    return ET.tostring(r,encoding="unicode")

class AcceptanceEvidenceTest(unittest.TestCase):
    def test_exact_positive_single_pid(self):
        self.assertEqual(app_pid(" 1235\n"),1235)
        for wrong in ("","0","-3","1234 1235","1235 label"):
            self.assertIsNone(app_pid(wrong))

    def test_bare_crash_buffer_exact_app(self):
        self.assertTrue(has_app_crash("FATAL EXCEPTION: main\nProcess: ru.dikora.app, PID: 2931\n","ru.dikora.app"))
        self.assertFalse(has_app_crash("Process: ru.dikora.app:other, PID: 2931\n","ru.dikora.app"))
        self.assertFalse(has_app_crash("Process: com.google.android.apps.nexuslauncher, PID: 2931\n","ru.dikora.app"))

    def test_read_only_keys_match_the_exact_map_identity(self):
        self.assertEqual(read_viewport(pref(),ID),(54.3,20.4,11,0.0))
        self.assertIsNone(read_viewport(pref(),OTHER))
        self.assertIsNone(read_viewport(pref(),"online-osm-v1"))

    def test_bounds_duplicate_and_nonfinite_rejected(self):
        for raw in (pref(duplicate=True),pref(lat="nan"),pref(lon="181"),pref(zoom=23),pref(rotation="inf")):
            self.assertIsNone(read_viewport(raw,ID))

    def test_zoom_exactly_one_increment_with_stable_center_and_rotation(self):
        before=read_viewport(pref(),ID)
        self.assertTrue(zoomed_once(before,read_viewport(pref(zoom=12),ID),1))
        self.assertTrue(zoomed_once(before,read_viewport(pref(zoom=10),ID),-1))
        self.assertFalse(zoomed_once(before,read_viewport(pref(zoom=13),ID),1))
        self.assertFalse(zoomed_once(before,read_viewport(pref(zoom=12,lat="54.8"),ID),1))
        self.assertFalse(zoomed_once(before,read_viewport(pref(zoom=12),ID),0))

    def test_same_viewport_for_cold_restart_not_missing_record(self):
        a=read_viewport(pref(),ID)
        self.assertTrue(same_viewport(a,read_viewport(pref(lat="54.3000001"),ID)))
        self.assertFalse(same_viewport(a,read_viewport(pref(zoom=12),ID)))
        self.assertFalse(same_viewport(a,None))

if __name__=="__main__":
    unittest.main()
