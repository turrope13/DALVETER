"""Generate compact offline place labels from Natural Earth v5.1.2 (public domain)."""
from pathlib import Path
import hashlib, io, json, struct, sys, zipfile

SOURCE = "https://naturalearth.s3.amazonaws.com/10m_cultural/ne_10m_populated_places.zip"
LICENSE = "https://www.naturalearthdata.com/about/terms-of-use/"
SHA256 = "cd149186f03d2603e0410da399b980a4357d0ac32d3a2305a49ed3dffcc41d7b"
STEM = "ne_10m_populated_places"

def generate(raw):
    if hashlib.sha256(raw).hexdigest() != SHA256:
        raise ValueError("Unexpected Natural Earth archive")
    with zipfile.ZipFile(io.BytesIO(raw)) as z:
        if z.testzip() is not None:
            raise ValueError("Invalid archive")
        dbf, shp = (z.read(STEM + ext) for ext in (".dbf", ".shp"))
    count, start, stride = struct.unpack_from("<IHH", dbf, 4)
    if start + stride * count > len(dbf):
        raise ValueError("Truncated attribute table")
    fields, off = {}, 1
    for pos in range(32, start - 1, 32):
        key = dbf[pos:pos+11].split(bytes(1))[0].decode("ascii").lower()
        size = dbf[pos+16]
        fields[key] = slice(off, off+size)
        off += size
    if off != stride or dbf[start-1] != 13:
        raise ValueError("Unexpected DBF layout")
    rows, controls, ids = [], {}, set()
    pos = 100
    for i in range(count):
        rec, words = struct.unpack_from(">ii", shp, pos)
        typ, lon, lat = struct.unpack_from("<idd", shp, pos+8)
        if rec != i+1 or words != 10 or typ != 1 or not (-180 <= lon <= 180 and -90 <= lat <= 90):
            raise ValueError("Unexpected point record")
        pos += 8 + 2*words
        row = dbf[start+i*stride:start+(i+1)*stride]
        def value(field):
            return row[fields.get(field, slice(0,0))].decode("utf-8").strip()
        if row[:1] == b"*" or value("adm0_a3") != "RUS":
            continue
        name = value("name")
        label = value("name_ru") or name
        key = value("ne_id")
        if not label or not key.isascii() or not key.isdecimal() or key in ids:
            raise ValueError("Invalid identity or label")
        ids.add(key)
        coords = (round(lat, 6), round(lon, 6))
        record = {"id": "ne:"+key, "name": label, "lat": coords[0], "lon": coords[1]}
        if (admin1 := value("adm1name")) and admin1 != "-99":
            record["admin1"] = admin1
        rows.append(record)
        if name in {"Kaliningrad", "Anadyr", "Uelen", "Provideniya"}:
            controls[name] = coords
    expected = {"Kaliningrad": (54.700006, 20.497343), "Anadyr": (64.736990, 177.474996),
                "Uelen": (66.154139, -169.810584), "Provideniya": (64.423495, -173.225794)}
    if pos != len(shp) or len(rows) != 585 or controls != expected:
        raise ValueError(f"Unexpected geographic coverage: {controls!r}")
    root = {"source": SOURCE, "sourceSHA256": SHA256, "license": LICENSE,
            "version": "5.1.2", "coverage": "sampled-populated-places-not-complete",
            "places": sorted(rows, key=lambda x:x["id"])}
    return (json.dumps(root, ensure_ascii=False, sort_keys=True, separators=(",",":"))+"\n").encode()

if __name__ == "__main__":
    result = generate(Path(sys.argv[1]).read_bytes())
    Path(sys.argv[2]).write_bytes(result)
