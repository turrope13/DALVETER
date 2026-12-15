#!/usr/bin/env python3
"""Independent host-only cross-check using GeographicLib 2.1 (MIT/X11)."""
import importlib.metadata
import json
import math
import random
import subprocess
import tempfile
from pathlib import Path
from geographiclib.geodesic import Geodesic

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / 'app/src/main/java/ru/dikora/app'
R = 6371008.8


def cases():
    rng = random.Random(20261214)
    yield from [(55.75,37.62,59.93,30.31),(69,179.9,69,-179.9),
                (80,0,80,179),(90,0,90,120),(55,37,55,37),
                (50,100,50.00001,100.00001),(0,0,0,180)]
    for lat in (42.,55.75,69.,82.,89.999,89.999999,90.,-90.):
        for lon in (-180.,-143.,0.,37.,180.):
            for pole in (-90.,90.):
                for target_lon in (-180.,0.,180.):
                    yield (lat,lon,pole,target_lon)
        if abs(lat) < 90:
            for eps in (0.001,0.00001,0.0000001,0.000000001):
                yield (lat,37.,-lat+eps,-143.+eps)
                yield (lat,179.999999,-lat+eps,-0.000001+eps)
            for west,east in [(-180.,math.nextafter(180.,0.)),(math.nextafter(-180.,0.),180.),(-180.,180.)]:
                yield (lat,west,lat,east)
                yield (lat,east,lat,west)
    for _ in range(1000):
        yield (rng.uniform(42,82),rng.uniform(-180,180),rng.uniform(42,82),rng.uniform(-180,180))


def main():
    version = importlib.metadata.version('geographiclib')
    if version != '2.1':
        raise RuntimeError('Expected audited reference version 2.1, got '+version)
    rows = list(cases())
    with tempfile.TemporaryDirectory() as d:
        jar = Path(d)/'geodesy.jar'
        subprocess.run(['kotlinc','-jvm-target','17',str(SRC/'data/PlaceCoordinates.kt'),
                        str(SRC/'data/map/OfflineGeodesy.kt'),str(ROOT/'scripts/lab/GeodesyOracleBridge.kt'),
                        '-include-runtime','-d',str(jar)],check=True,timeout=90)
        proc = subprocess.run(['java','-jar',str(jar)],input=''.join(','.join(map(str,c))+'\n' for c in rows),
                              text=True,capture_output=True,check=True,timeout=30)
    output = proc.stdout.splitlines()
    if len(output) != len(rows):
        raise RuntimeError('Output count mismatch')
    sphere = Geodesic(R,0)
    max_sphere = max_rel = max_bearing = max_wgs84 = 0.
    checked_bearings = missing_bearings = tiny_checked = 0
    for case,row in zip(rows,output):
        distance,bearing = row.split(','); distance = float(distance)
        spherical = sphere.Inverse(*case); ellipsoid = Geodesic.WGS84.Inverse(*case)
        ref = spherical['s12']; err = abs(distance-ref); max_sphere = max(max_sphere,err)
        assert math.isfinite(distance) and distance >= 0 and err <= 0.0001, (case,err)
        if 0 < ref < 1e-6:
            assert abs(distance-ref) <= max(1e-12,ref*1e-5), (case,distance,ref)
            tiny_checked += 1
        if ellipsoid['s12'] > 1e-6:
            delta = abs(distance-ellipsoid['s12']); max_wgs84 = max(max_wgs84,delta)
            rel = delta/ellipsoid['s12']; max_rel = max(max_rel,rel)
            assert rel <= 0.006, (case,rel)
        # The app intentionally suppresses ill-conditioned or ambiguous bearings.
        unavailable = ref/R < 1e-10 or math.pi-ref/R < 1e-7 or abs(case[0]) == 90.
        if unavailable:
            assert bearing == 'null', (case,bearing)
            missing_bearings += 1
        else:
            assert bearing != 'null', (case,bearing)
            actual = float(bearing)
            assert math.isfinite(actual) and 0 <= actual < 360, (case,bearing)
            # Very short and nearly antipodal directions are sensitive to numeric conditioning.
            if ref >= 1. and math.pi*R-ref >= 100.:
                b_err = abs((actual-spherical['azi1']+180)%360-180)
                max_bearing = max(max_bearing,b_err); checked_bearings += 1
                assert b_err <= 1e-5, (case,b_err)
    print(json.dumps({'reference':'GeographicLib '+version,'cases':len(rows),'bearing_checks':checked_bearings,
        'expected_missing_bearings':missing_bearings,'tiny_distance_checks':tiny_checked,
        'max_spherical_error_m':max_sphere,'max_spherical_bearing_error_deg':max_bearing,
        'max_wgs84_absolute_difference_m':max_wgs84,'max_wgs84_relative_difference':max_rel,
        'scope':'Synthetic host-only spherical geometry, not GPS accuracy or road distance'},indent=2))


if __name__ == '__main__':
    main()
