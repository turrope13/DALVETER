# Navigation reference probe — 2026-12-15
Executed locally in OpenJDK 21.0.12.1. Both Java input files were recreated from fetched repository text and verified with git hash-object against the exact upstream and stored blob SHAs:
- CheapRuler.java 454b2b964efb64e353c388214c148fa02a35527c
- CheapAngleMeter.java 36b6c33c76e17b7c01d683222e99eebac073db36
Compilation succeeded. Runtime exit code 1; 4 pass / 4 fail.

```
PASS same_point actual=0.000000
PASS moscow_0.01_deg_north actual=1113.386704
PASS east_destination_roundtrip actual=999.982948
PASS bearing_wrap_difference actual=2.000000
FAIL normalize_negative_full_turn actual=360.000000
FAIL chukotka_antimeridian actual=16951204.280142
FAIL latitude_scaled_bearing actual=45.000000
FAIL north_pole actual=NaN
SUMMARY checks=8 failures=4
```

These are isolated utility API limitations under DALVETER's desired contract, not a failure of the complete routing application. Do not import these methods as-is for unrestricted geographic inputs. Prefer existing verified geodesic routines, or test a replacement against antimeridian, polar, invalid-input and coincident-point cases. CheapRuler also cites Mapbox cheap-ruler ISC license; verify exact original revision and notices before use. No Android or APK tests.
