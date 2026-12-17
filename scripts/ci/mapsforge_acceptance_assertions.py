"""Pure checks for a prospective Mapsforge device acceptance; no ADB or network."""
import math
import re
import xml.etree.ElementTree as ET

def app_pid(raw):
    value=raw.strip()
    return int(value) if re.fullmatch(r"[1-9]\d*",value) else None

def has_app_crash(raw, package):
    return bool(re.search(r"(?m)^\s*Process:\s*"+re.escape(package)+r",\s*PID:\s*[1-9]\d*\s*$",raw))

def read_viewport(xml, map_id):
    if not re.fullmatch(r"[0-9a-f-]{36}",map_id):
        return None
    root=ET.fromstring(xml)
    if root.tag!="map":
        return None
    values={}
    prefix="viewport."+map_id+"."
    for node in root:
        name=node.get("name","")
        if not name.startswith(prefix):
            continue
        field=name[len(prefix):]
        if field in values:
            return None
        values[field]=(node.tag,node.get("value") if node.tag!="string" else node.text)
    if not {"lat","lon","zoom","rotation"}<=values.keys():
        return None
    if [values[k][0] for k in ("lat","lon","zoom","rotation")]!=["string","string","int","float"]:
        return None
    try:
        lat,lon,zoom,rotation=(float(values["lat"][1]),float(values["lon"][1]),
                             int(values["zoom"][1]),float(values["rotation"][1]))
    except (TypeError,ValueError):
        return None
    if not (-90<=lat<=90 and -180<=lon<=180 and 0<=zoom<=22 and math.isfinite(rotation)):
        return None
    return lat,lon,zoom,rotation

def zoomed_once(before, after, delta):
    if delta not in {-1,1} or before is None or after is None:
        return False
    # A toolbar zoom preserves the center and rotation; tolerate float serialization only.
    return after[2]==before[2]+delta and all(math.isclose(after[i],before[i],rel_tol=0.0,abs_tol=1e-5)
                                            for i in (0,1,3))

def same_viewport(before, after):
    return before is not None and after is not None and before[2]==after[2] and all(
        math.isclose(before[i],after[i],rel_tol=0.0,abs_tol=1e-5) for i in (0,1,3))
