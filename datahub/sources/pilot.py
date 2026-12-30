"""Rebuild the editorial reference index from local V130 files only."""
import csv
import io
import re
import sys
from pathlib import Path
from urllib.parse import urlsplit

HERE = Path(__file__).resolve().parent
APP = HERE.parents[1] / "app/src/main/java/ru/dikora/app"
UI = APP / "ui/screens"


def render(headers, rows):
    stream = io.StringIO()
    writer = csv.writer(stream, lineterminator="\n")
    writer.writerow(headers.split())
    writer.writerows(rows)
    return stream.getvalue()


def build():
    with (HERE / "regions.csv").open(encoding="utf-8") as file:
        regions = {r["id"]: r for r in csv.DictReader(file)}
    rules = (UI / "ReleaseV1FishingRules.kt").read_text()
    links = []
    matrix = {key: dict(acts=["acts"], basins=[], registers=["fns"], news=[]) for key in regions}

    def add(key, category, url, scope, origin):
        ids = sorted(scope)
        if not ids or not url.startswith("https://") or urlsplit(url).username or "$" in url:
            raise ValueError(key)
        for rid in ids:
            matrix[rid][category].append(key)
        links.append((key, category, url, "*" if len(ids) == len(regions) else "|".join(ids),
                      origin, "unverified", "manual_only", "unknown", "unknown"))

    add("egrul", "registers", "https://egrul.nalog.ru/index.html", regions, "FNS public registry entry")
    regional = dict(re.findall(r'"(RU-[A-Z]+)" to ReleaseV1FishingRegion\.([A-Z_]+)', rules))
    documents = dict(re.findall(r'"([^"]+)" to "(dv|severnye|ach|vk|zapadnye|zs|vs|bajkal)"', rules))
    if len(documents) != 8 or "$file.pdf" not in rules:
        raise ValueError("review basin catalogue")
    prefix = re.search(r'(https://fish.gov.ru/[^"]+/)\$file.pdf', rules)[1]
    buckets = {slug: [] for slug in documents.values()}
    # Navigation candidates only. Multi-basin regions may have additional waters.
    special = {"severnye": "MURMANSK ARKHANGELSK KARELIA KOMI",
               "dv": "SAKHALIN", "ach": "VORONEZH VOLGOGRAD KRASNODAR TULA",
               "zapadnye": "KALININGRAD LENINGRAD PETERSBURG NOVGOROD PSKOV",
               "vk": """MOSCOW BELGOROD BRYANSK VLADIMIR VOLOGDA IVANOVO KALUGA KOSTROMA KURSK
                   NIZHNY OREL RYAZAN SMOLENSK TAMBOV TVER TULA YAROSLAVL ASTRAKHAN KALMYKIA
                   SAMARA TATARSTAN BASHKORTOSTAN UDMURTIA MARI_EL CHUVASHIA MORDOVIA PENZA
                   SARATOV ORENBURG KIROV PERM DAGESTAN CHECHNYA KABARDINO_BALKARIA NORTH_OSSETIA VOLGOGRAD"""}
    for rid, token in regional.items():
        choices = [slug for slug, names in special.items() if token in names.split()]
        if not choices:
            raise ValueError("review region " + token)
        for slug in choices:
            buckets[slug].append(rid)
    buckets["dv"].append("RU-CHU")
    buckets["zs"].append("RU-TOM")
    buckets["vs"].append("RU-SA")
    buckets["bajkal"].extend(["RU-BU", "RU-IRK"])
    for name, slug in documents.items():
        add("basin-" + slug, "basins", prefix + slug + ".pdf", buckets[slug], "ReleaseV1FishingRules.kt / " + name)
    sources = {"voronezh2026": "RU-VOR", "volgograd2026": "RU-VGG", "krasnodar2026": "RU-KDA",
               "kaliningrad2026": "RU-KGD", "samara2026": "RU-SAM", "tatarstan2026": "RU-TA",
               "murmanskSource": "RU-MUR", "sakhalinSource": "RU-SAK", "NENETS_SEASON": "RU-NEN",
               "IRKUTSK_SOURCE": "RU-IRK", "SVERDLOVSK_SOURCE": "RU-SVE"}
    paths = sorted(UI.glob("ReleaseV1Fishing*.kt")) + sorted((APP / "data/knowledge").glob("Hunting*.kt"))
    for path in paths:
        for name, url in re.findall(r'const val (\w+) = "(https://[^"]+)"', path.read_text()):
            if name in sources:
                add(name, "acts" if name.endswith("_SOURCE") else "news", url,
                    [sources.pop(name)], path.name + "/" + name)
    if sources:
        raise ValueError(sources)
    for rid, key in [("RU-KGN", "kurgan"), ("RU-IVA", "ivanovo")]:
        matrix[rid]["news"].append(key)
    rows = [(rid, regions[rid]["name"], *("|".join(items) or "unknown" for items in cols.values()),
             "unknown") for rid, cols in matrix.items()]
    return {"pilot-links.csv": render("id category url scope provenance terms access stable_api web_checked", links),
            "pilot-regions.csv": render("id name acts basin_candidates registers regional_news legal_coverage", rows)}


if __name__ == "__main__":
    for name, data in build().items():
        if sys.argv[1:] == ["--write"]:
            (HERE / name).write_bytes(data.encode())
        if (HERE / name).read_bytes() != data.encode():
            sys.exit("Review drift in " + name)
        print(name, len(data.splitlines()) - 1)
