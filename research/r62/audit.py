"""Run from the repository root. Read only bundled assets, never personal storage."""
from collections import Counter
import csv, json, hashlib, subprocess, re
from pathlib import Path
from datetime import datetime, timezone
base = "c34299ccd792f5b91e152b1aecc319011339d686"
root = Path("app/src/main/assets")
out = Path(__file__).parent
catalog = root/"knowledge/catalog-v1.json"
original = json.loads(subprocess.check_output(["git","show",base+":"+str(catalog)]))
data = json.loads(catalog.read_bytes())
rows = data["articles"]
credits = json.loads((root/"knowledge/photo-credits.json").read_bytes())
ids = [a["id"] for a in rows]
assert data["revision"] == 61 and len(rows)==len(set(ids))==1000
assert ids == [a["id"] for a in original["articles"]]
assert sum(a["isArchived"] for a in rows)==1
def norm(s):
    return " ".join((s or "").casefold().replace("ё","е").split())
names = Counter(norm(a['title']) for a in rows)
latin = Counter(norm(a.get('scientificName')) for a in rows)
photos, cards, sources = [], [], []
hashes = Counter(p["sha256"] for v in credits.values() for p in [v,*v.get("gallery",[])])
for a in rows:
    key = a['id']
    c = credits.get(key)
    flags = []
    sci = a.get("scientificName")
    if not re.search("[а-я]",norm(a["title"])): flags.append("check_ru")
    if names[norm(a["title"])]>1: flags.append("duplicate_title")
    if not sci: flags.append("no_scientific_name")
    if sci and latin[norm(sci)]>1: flags.append("shared_scientific_name")
    if not a.get("sourceUrl"): flags.append("missing_url")
    if not a.get("verifiedAt"): flags.append("undated")
    if (c or {}).get("assetPath") != (a.get("imageAssetPath") or None): flags.append("primary_mismatch")
    series = [c,*c.get("gallery",[])] if c else []
    if len(series)>3: flags.append("oversize")
    for n,p in enumerate(series,1):
        path = root/p["assetPath"]
        valid = path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest()==p["sha256"]
        ok = valid and hashes[p["sha256"]]==1 and p.get("identityReviewed") and all(p.get(k) for k in ("author","license","sourceUrl","licenseUrl"))
        if not ok: flags.append("photo_review")
        photos.append([key,n,p["assetPath"],p["sha256"],valid,hashes[p["sha256"]],p.get("identityReviewed"),p.get("author"),p.get("sourceUrl"),p.get("license"),p.get("licenseUrl"),"metadata_only" if ok else "HOLD"])
    if not series: photos.append([key,0,*[""]*9,"absent"])
    cards.append([key,a["category"],a["title"],sci,"|".join(a.get("synonyms") or []),a["isArchived"],a["sourceStatus"],len(series),",".join(sorted(set(flags))),"manual_review"])
    checked = datetime.fromtimestamp(a["verifiedAt"]/1000, timezone.utc).date() if a.get("verifiedAt") else ""
    sources.append([key,"catalog",a.get("sourceTitle"),a.get("sourceUrl"),checked,"unconfirmed","HOLD"])
    if key == "bird-great-spotted-woodpecker":
        assert sci == "Dendrocopos major" and a["sourceUrl"] == "https://api.gbif.org/v1/species/2477968"
        sources.append([key,"canonicalName only, Dendrocopos major","GBIF Backbone Taxonomy doi:10.48580/d477p",
                        a["sourceUrl"],"2026-12-31","http://creativecommons.org/licenses/by/4.0/legalcode","name_match_only"])
    for e in a.get("evidence") or []:
        sources.append([key,e["kind"],"",e.get("sourceUrl"),e.get("checkedOn"),"unconfirmed","HOLD"])
for name,header,items in [
 ("CATALOG_AUDIT","id category title scientific synonyms archived bundled_status photos flags review",cards),
 ("PHOTO_AUDIT","id position asset sha256 matches uses identity_in_metadata author url license terms rights",photos),
 ("SOURCE_MATRIX","id scope publisher_or_title url checked_date license current_use",sources)]:
    with (out/(name+".csv")).open("w",newline="") as f:
        w=csv.writer(f,lineterminator="\n")
        w.writerow(header.split())
        w.writerows(items)
print(Counter(r[7] for r in cards),Counter(r[-1] for r in photos),Counter(r[-2] for r in cards),len(sources),len(set(credits)-set(ids)))
