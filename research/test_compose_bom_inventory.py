import unittest
from compose_bom_inventory import resolve

CATALOG={"versions":{"composeBom":"2024.12.01"},"libraries":{"ui":{"module":"androidx.compose.ui:ui"},"other":{"module":"a:b"}}}
POM=b'<project xmlns="http://maven.apache.org/POM/4.0.0"><groupId>androidx.compose</groupId><artifactId>compose-bom</artifactId><version>2024.12.01</version><dependencyManagement><dependencies><dependency><groupId>androidx.compose.ui</groupId><artifactId>ui</artifactId><version>1.7.6</version></dependency></dependencies></dependencyManagement></project>'
class BomTests(unittest.TestCase):
    def test_resolve(self):
        result=resolve(CATALOG,POM)
        self.assertEqual(result["queries"],[{"package":{"ecosystem":"Maven","name":"androidx.compose.ui:ui"},"version":"1.7.6"}])
        self.assertEqual(result["unresolved_aliases"],["other"])
    def test_wrong_bom(self):
        with self.assertRaises(ValueError):
            resolve(CATALOG,POM.replace(b"2024.12.01",b"2024.01.01"))
    def test_unresolved_property(self):
        self.assertEqual(resolve(CATALOG,POM.replace(b"1.7.6",b"\${version}"))["unresolved_aliases"],["other","ui"])
if __name__=="__main__":
    unittest.main()
