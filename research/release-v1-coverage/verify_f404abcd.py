#!/usr/bin/env python3
"""Offline audit of the immutable delivered V1 baseline; never asserts old legal counts on HEAD."""
import csv
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import sys

BASE = "f404abcd43e302c0b75b13bb69e6780b0efdbbd5"
JAVA = "app/src/main/java/ru/dikora/app/"
FILES = {
    "directory": (JAVA + "data/profile/HomeRegionCatalog.kt", "d8708001e753d0686fcda1b1b07c1b3cc50c5bc0"),
    "hunt0": (JAVA + "data/knowledge/HuntingRuleNotices.kt", "8153ccee499305c8eb70e29e5cfbb997fc18a7d2"),
    "hunt1": (JAVA + "data/knowledge/HuntingRegionalNoticesExpansion.kt", "10ca5b93bd79b14b8a4e88815e0a74aa8173cf0f"),
    "hunt2": (JAVA + "data/knowledge/HuntingAdditionalRegionalNotices.kt", "402863f6ba278da2e9623fe6b164f7ff063cc6f4"),
    "fish0": (JAVA + "ui/screens/ReleaseV1FishingRules.kt", "aa4788b82ec5771ffc6cd9e48b6be748f003f9c7"),
    "fish1": (JAVA + "ui/screens/ReleaseV1FishingRegionalSources.kt", "f34073ffd3521cdd3b1b39474ba22488f4b0db73"),
    "catalog": ("app/src/main/assets/knowledge/catalog-v1.json", "4d00adb4a556507c99cd64bc83fd0e5dac93f590"),
}
MATRIX_HASH = "cd39a7da90aff9343e33c4aaf3b515c16a6c10eecc4e71451cbb4bcd12932806"
INDEX_HASH = "0b807db5852d1b6bb0ce39bd9ccf127c084837dcab7dd816ef9d1ec2ca931226"
HEADER = "selector_id\tselector_label\tdenominator_type\thunting_rows\thunting_distinct_species\thunting_dated_rows\thunting_undated_rows\thunting_primary_act_rows\thunting_without_any_notice\tfishing_rows\tfishing_general_water_rows\tfishing_species_rows\tfishing_distinct_explicit_species\tfishing_cards_with_any_row\tfishing_cards_without_row\tfishing_primary_order_rows\tfishing_advisory_with_primary_reference_rows\tfishing_advisory_only_rows"
ANIMALS = {"BIRDS", "MAMMALS", "INSECTS", "ARACHNIDS", "AMPHIBIANS", "REPTILES"}

def need(ok, what):
    if not ok:
        raise ValueError(what)

def sha(data):
    return hashlib.sha256(data).hexdigest()

def git_blob(data):
    return hashlib.sha1(("blob %d\0" % len(data)).encode() + data).hexdigest()

def section(s, start, end=None):
    a = s.index(start)
    return s[a:s.index(end, a) if end else len(s)]

def calls(s, names):
    """Balanced Kotlin calls, accounting for quoted strings and escapes; pinned grammar only."""
    pattern = r"\b(" + "|".join(names) + r")\("
    for match in re.finditer(pattern, s):
        depth, quoted, escaped = 1, False, False
        for i in range(match.end(), len(s)):
            c = s[i]
            if quoted:
                if escaped:
                    escaped = False
                elif c == "\\":
                    escaped = True
                elif c == '"':
                    quoted = False
            elif c == '"':
                quoted = True
            elif c == "(":
                depth += 1
            elif c == ")":
                depth -= 1
                if depth == 0:
                    yield match.group(1), s[match.end():i]
                    break
        else:
            raise ValueError("unbalanced Kotlin call")

def derive(inputs):
    dirs = sorted(re.findall(r"^((?:RU|APP)-[A-Z]+)\|(.+)$", inputs["directory"], re.M))
    need(len(dirs) == len(set(x[0] for x in dirs)) == 89, "selector IDs")
    need(sha("\n".join(x[0] for x in dirs).encode()) ==
         "d0420d0923e0e44a58dfbc6159a29f0fdaf959018070093c092609b20c7a4d5a", "selector identity")
    catalog = json.loads(inputs["catalog"])
    raw = catalog["articles"]
    active = [x for x in raw if x["isOfflineAvailable"] and not x["isArchived"]]
    animals = {x["id"] for x in active if x["category"] in ANIMALS}
    fish = {x["id"] for x in active if x["category"] == "FISH"}
    need(catalog["revision"] == 59 and sum(x["category"] in ANIMALS for x in raw) == 420
         and len(animals) == 419 and len(fish) == 71, "R59 active species")

    hunt = []
    def add_hunt(s, fun, rid, provenance, fixed_id=None):
        for _, args in calls(s, [fun]):
            aid = fixed_id or re.match(r'^"([^"]+)"', args)[1]
            hunt.append((rid, aid, provenance))
    add_hunt(section(inputs["hunt0"], "private val noticeRows"), "moscowNotice", "RU-MOS", "dated")
    expanded = section(inputs["hunt1"], "internal val regionalHuntingNoticeRows")
    add_hunt(expanded, "kurganCalendar", "RU-KGN", "undated")
    add_hunt(expanded, "tyumenCalendar", "RU-TYU", "undated")
    add_hunt(expanded, "ivanovoBearNotice", "RU-IVA", "dated", "mammal-brown-bear")
    direct_hunting = list(calls(expanded, ["HuntingRuleNotice"]))
    need(len(direct_hunting) == 1 and
         'articleId = "mammal-moose"' in direct_hunting[0][1] and
         'regionId = "RU-KGN"' in direct_hunting[0][1] and
         'publishedOn = "2026-12-22"' in direct_hunting[0][1], "direct Kurgan notice")
    hunt.append(("RU-KGN", "mammal-moose", "dated"))
    extra = section(inputs["hunt2"], "internal val additionalRegionalHuntingNoticeRows")
    add_hunt(extra, "irkutsk", "RU-IRK", "primary")
    add_hunt(extra, "sverdlovsk", "RU-SVE", "primary", "mammals-wild-boar")
    add_hunt(extra, "kabardinoBalkaria", "RU-KB", "primary")
    need(len(hunt) == 80 and all(aid in animals for _, aid, _ in hunt), "hunting rows and article identity")

    fish_rows = []
    def ids(args):
        return set(re.findall(r'"(fish-[\w-]+)"', args))
    fish0, fish1 = inputs["fish0"], inputs["fish1"]
    direct = list(calls(section(fish0, "private val releaseV1FishingRuleRows =", "internal fun releaseV1FishingRulesFor("), ["ReleaseV1FishingRule"]))
    direct += list(calls(section(fish1, "internal val releaseV1VolgaOrderRows"), ["ReleaseV1FishingRule"]))
    for _, args in direct:
        rid = re.search(r"ReleaseV1FishingRegion\.(\w+)", args)[1]
        name = re.match(r'^"([^"]+)"', args)[1]
        provenance = "order" if re.search(r"\border(?:693|557|570)\b", args) else "advisory"
        fish_rows.append((rid, name, ids(args), provenance))
    guides = section(fish1, "internal val releaseV1MoscowRegionalRows", "private const val volgaDocs")
    blocks = list(re.finditer(r'guide\(ReleaseV1FishingRegion\.(\w+), "([^"]+)"\) \{', guides))
    need(len(blocks) == 16, "guide regions")
    for j, b in enumerate(blocks):
        body = guides[b.end():blocks[j+1].start() if j+1 < len(blocks) else len(guides)]
        for fun, args in calls(body, ["general", "winter", "species", "burbot"]):
            aid = {"fish-burbot"} if fun == "burbot" else ids(args)
            name = fun if fun in {"winter", "burbot"} else re.match(r'^"([^"]+)"', args)[1]
            fish_rows.append((b[1], b[1].lower() + "-" + name, aid, "advisory_primary_ref"))
    need(len(fish_rows) == len({x[1] for x in fish_rows}) == 91 and
         all(aids <= fish for _, _, aids, _ in fish_rows), "fishing rows and article identity")
    mapping = dict(re.findall(r'"(RU-[A-Z]+)" to ReleaseV1FishingRegion\.(\w+)',
                              section(fish0, "private val fishingRegionByDirectoryId", "internal fun releaseV1FishingPlaces")))
    need(len(mapping) == 22, "regional fishing mapping")

    def values(rid, water=False):
        h = [x for x in hunt if x[0] == rid]
        hp = {x[1] for x in h}
        hs = [len(h), len(hp), sum(x[2] != "undated" for x in h),
              sum(x[2] == "undated" for x in h), sum(x[2] == "primary" for x in h),
              len(animals) - len(hp)]
        f = [x for x in fish_rows if x[0] == ("CASPIAN" if water else mapping.get(rid))]
        fp = set().union(*(x[2] for x in f))
        gen = sum(not x[2] for x in f)
        any_count = len(fish) if gen else len(fp)
        fs = [len(f), gen, len(f) - gen, len(fp), any_count, len(fish) - any_count,
              sum(x[3] == "order" for x in f), sum(x[3] == "advisory_primary_ref" for x in f),
              sum(x[3] == "advisory" for x in f)]
        return ["NA"] * 6 + fs if water else hs + fs

    rows = [HEADER]
    for rid, label in dirs:
        rows.append("\t".join(map(str, [rid, label, "REGION_SELECTOR"] + values(rid))))
    rows.append("\t".join(map(str, ["WATER-CASPIAN", "Каспийское море (водоём)", "WATER_ONLY"] +
                             values("WATER-CASPIAN", True))))
    return ("\n".join(rows) + "\n").encode()

def main():
    root = Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()
    inputs = {}
    for key, (path, expected) in FILES.items():
        data = subprocess.check_output(["git", "-C", str(root), "show", f"{BASE}:{path}"])
        need(git_blob(data) == expected, f"source blob mismatch: {path}")
        inputs[key] = data.decode("utf-8")
    calculated = derive(inputs)
    here = Path(__file__).resolve().parent
    stored = (here / "f404abcd-baseline.tsv").read_bytes()
    source_index = (here / "f404abcd-source-index.tsv").read_bytes()
    need(sha(calculated) == MATRIX_HASH and stored == calculated, "baseline matrix mismatch")
    need(sha(source_index) == INDEX_HASH, "source index byte mismatch")
    rows = list(csv.DictReader(io.StringIO(source_index.decode()), delimiter="\t"))
    need(sum(int(x["unique_rule_rows"]) for x in rows if x["domain"] == "HUNTING") == 80
         and sum(int(x["unique_rule_rows"]) for x in rows if x["domain"] == "FISHING") == 91,
         "source index unique rows")
    need(all(x["url"].startswith("https://") for x in rows), "source index URL scheme")
    print("COVERAGE_BASELINE_OK commit=" + BASE + " selectors=89 water=1 huntingRows=80 fishingRows=91 matrixSha256=" + MATRIX_HASH)
    print("No current-law, legal eligibility, jurisdiction or physical-device claim.")

if __name__ == "__main__":
    main()
