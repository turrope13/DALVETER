#!/usr/bin/env python3
"""Independent spherical reference. Test actual production Kotlin, no Android/APK."""
import argparse
import importlib.metadata
import json
import random
import subprocess
import tempfile
from pathlib import Path
from geographiclib.geodesic import Geodesic

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / 'app/src/main/java/ru/dikora/app/data'
R = 6371008.8
SPHERE = Geodesic(R, 0)


def cases():
    rng = random.Random(20261213)
    result = []
    def add(kind, args, expected=None):
        result.append((kind, tuple(args), expected))
    # Stress tiny separations and nearly antipodal pairs where conventional
    # haversine or inverse trigonometric formulas lose significant digits.
    for lat in (0., 55.75, 69., 82., 89.999, -55.75):
        for eps in (1e-3, 1e-5, 1e-7, 1e-9):
            add('inverse', (lat, 37., -lat+eps, -143.+eps))
            add('inverse', (lat, 37., lat+eps, 37.+eps))
    for a,b in ((90.,0.),(-90.,0.),(0.,180.),(80.,179.999)):
        add('inverse', (a,b,a,-b))
    for _ in range(100):
        add('inverse', (rng.uniform(42,82),rng.uniform(-180,180),rng.uniform(42,82),rng.uniform(-180,180)))
    for lat in (55., 69., 80., 89.999, -89.999):
        for lon in (37., 179.9999, -179.9999):
            for azi in (0., 45., 90., 180., 270., 359.999):
                for distance in (0.01, 1000., 500000.):
                    add('direct', (lat,lon,azi,distance))
    # Submeter distances from a pole, including crossing it.
    for lat in (80.,89.999,-80.,-89.999):
        pole=90. if lat>0 else -90.
        distance=SPHERE.Inverse(lat,37.,pole,37.)['s12']
        for offset in (-0.1,-0.01,0.01,0.1):
            add('direct',(lat,37.,0. if lat>0 else 180.,distance+offset))
    for lat in (55.75,69.,80.,89.9):
        for lon in (37.,179.999,-179.999):
            for width in (.3, 1.,10.,100.,1000.):
                # Build a small rectangle using the independent direct engine.
                pts=[(lat,lon)]
                for azi in (90.,0.,270.):
                    p=SPHERE.Direct(*pts[-1],azi,width)
                    pts.append((p['lat2'],p['lon2']))
                for ordered in (pts,pts[::-1]):
                    add('area', tuple(x for p in ordered for x in p))
    # Same meridian can be written with either sign. Check narrow excluded
    # date-line gaps that fixed-interval sampling can otherwise miss.
    add('coverage',(0.,180.,0.,-179.9,-1.,-179.9,1.,180.),'0,1,0')
    add('coverage',(0.,-180.,0.,179.9,-1.,-180.,1.,179.9),'0,1,0')
    add('coverage',(0.,180.,0.,-179.9,-1.,-180.,1.,-179.8),'1,0,0')
    add('coverage',(0.,-180.,0.,179.9,-1.,179.8,1.,180.),'1,0,0')
    add('coverage',(0.,180.,0.,-179.9,-1.,-180.,1.,180.),'1,0,0')
    return result


def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('--baseline',type=Path,help='directory with original three production files')
    args=parser.parse_args()
    assert importlib.metadata.version('geographiclib')=='2.1'
    rows=cases()
    with tempfile.TemporaryDirectory() as d:
        jar=Path(d)/'precision.jar'
        changed=['OfflineGeodesy','RouteArea','OfflineMapCoverage']
        source=[SRC/'PlaceCoordinates.kt',SRC/'map/RouteGeometry.kt']
        source += [(args.baseline or SRC/'map')/(name+'.kt') for name in changed]
        subprocess.run(['kotlinc','-jvm-target','17',*map(str,source),str(ROOT/'scripts/lab/NavigationPrecisionBridge.kt'),'-include-runtime','-d',str(jar)],check=True,timeout=90)
        p=subprocess.run(['java','-jar',str(jar)],input=''.join(kind+','+','.join(map(str,v))+'\n' for kind,v,_ in rows),text=True,capture_output=True,check=True,timeout=30)
    output=p.stdout.splitlines()
    assert len(output)==len(rows)
    worst={'inverse_m':0.,'direct_m':0.,'area_m2':0.,'area_perimeter_m':0.}
    counts={}; failures=[]
    for (kind,v,expected),line in zip(rows,output):
        counts[kind]=counts.get(kind,0)+1
        try:
            if kind=='inverse':
                actual=float(line.split(',')[0]); want=SPHERE.Inverse(*v)['s12']; error=abs(actual-want)
                worst['inverse_m']=max(worst['inverse_m'],error)
                assert error<=0.0001, error
            elif kind=='direct':
                lat,lon=map(float,line.split(',')); ref=SPHERE.Direct(*v)
                error=SPHERE.Inverse(lat,lon,ref['lat2'],ref['lon2'])['s12']
                worst['direct_m']=max(worst['direct_m'],error)
                assert error<=0.0001,error
            elif kind=='area':
                actual,perimeter=map(float,line.split(',')); poly=SPHERE.Polygon()
                for i in range(0,len(v),2): poly.AddPoint(v[i],v[i+1])
                _,per,area=poly.Compute();area=abs(area)
                error=abs(actual-area); per_error=abs(perimeter-per)
                worst['area_m2']=max(worst['area_m2'],error)
                worst['area_perimeter_m']=max(worst['area_perimeter_m'],per_error)
                # GeographicLib polygon accumulation has finite absolute error
                # for very small high-latitude areas; allow 0.02 m² or 2e-6 relative.
                assert error<=max(.02,area*2e-6) and per_error<=.0001,(error,per_error)
            else:
                assert line==expected,(line,expected)
        except (AssertionError,ValueError) as e:
            failures.append({'kind':kind,'input':v,'output':line,'error':str(e)})
    print(json.dumps({'reference':'GeographicLib 2.1 spherical','cases':len(rows),'counts':counts,'passed':len(rows)-len(failures),'failed':len(failures),'worst':worst,'failure_examples':failures[:12],'scope':'Synthetic numerical reference, not measured GPS accuracy or actual map coverage'},indent=2))
    return int(bool(failures))

if __name__=='__main__': raise SystemExit(main())
