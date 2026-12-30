"""D001 editorial model. This module has no automatic path from discovery to approval."""
from datetime import date
from pathlib import Path
import csv
from urllib.parse import urlsplit
from jsonschema import Draft202012Validator, FormatChecker

# Fields in values. A multi-valued condition is a separate record with its own scope.
FIELDS = {
    "reference": "title summary body",
    "legal_link": "kind issuer citation clause title url",
    "directory_price": "organization_id service amount currency quoted_on basis",
    "act": "number edition issuer title text",
    "hunting": "species area season notice clause",
    "fishing": "sector basin species season quota restriction clause",
    "ground": "area operator registry_id legal_status",
    "organization": "legal_name public_site business_channel",
    "price": "service amount currency basis",
    "species": "group title summary body",
    "photo": "article_id asset_url sha256 author license license_url attribution",
    "news": "headline summary issuer importance",
    "map": "bounds dataset edition format sha256 license license_url",
}
STATES = ["discovered", "review", "confirmed", "conflict", "stale", "cancelled"]
TEXT = {"type": "string", "minLength": 1, "maxLength": 8192, "pattern": r"\S"}
DAY = {"type": "string", "format": "date"}
URL = {"type": "string", "format": "uri", "pattern": "^https://", "maxLength": 2048}
ID = {"type": "string", "pattern": "^[a-z0-9][a-z0-9._-]{0,95}$"}


def closed(fields):
    return {"type": "object", "properties": fields, "required": list(fields), "additionalProperties": False}


def fields(category):
    spec = {name: TEXT for name in FIELDS[category].split()}
    for key in ("public_site", "asset_url", "license_url", "business_channel", "url"):
        if key in spec:
            spec[key] = URL  # only public organisational web forms
    if "sha256" in spec:
        spec["sha256"] = {"type": "string", "pattern": "^[0-9a-f]{64}$"}
    if category == "legal_link":
        spec["kind"] = {"enum": ["enacted", "draft", "guidance", "agency_news"]}
    if category == "directory_price":
        spec.update(organization_id=ID, amount={"type": "string", "pattern": "^(0|[1-9][0-9]{0,8})([.][0-9]{1,2})?$"},
                    currency={"enum": ["RUB"]}, quoted_on=DAY)
    if category == "fishing":
        spec["sector"] = {"enum": ["recreational", "commercial"]}
    if category == "species":
        spec["group"] = {"enum": ["FISH", "BIRDS", "MAMMALS", "PLANTS", "FUNGI", "INSECTS",
                                   "AMPHIBIANS", "REPTILES", "ARACHNIDS"]}
    if category == "news":
        spec["importance"] = {"enum": ["ordinary", "important"]}
    return spec


with Path(__file__).with_name("sources").joinpath("regions.csv").open(encoding="utf-8") as registry:
    REGIONS = ["RU"] + [r["id"] for r in csv.DictReader(registry)]

SCHEMA = closed({
    "schema": {"const": 1}, "id": ID, "category": {"enum": list(FIELDS)},
    "region": {"enum": REGIONS},
    "scope": TEXT, "source": URL, "document": TEXT,
    "version": {"type": "integer", "minimum": 1, "maximum": 2147483647},
    "published": DAY, "detected": DAY, "checked": DAY, "effective": DAY,
    "ends": {"anyOf": [DAY, {"type": "null"}]}, "fresh_until": DAY,
    "status": {"enum": STATES},
    "review": {"anyOf": [{"type": "null"}, closed({"ticket": ID, "proof": URL, "point": TEXT})]},
    "values": {"type": "object"}, "origin": {"type": "object"},
})
SCHEMA["$schema"] = "https://json-schema.org/draft/2020-12/schema"
SCHEMA["oneOf"] = [
    {"properties": {"category": {"const": cat}, "values": closed(fields(cat)),
                    "origin": closed({k: closed({"url": URL, "point": TEXT}) for k in fields(cat)})}}
    for cat in FIELDS
]
VALIDATOR = Draft202012Validator(SCHEMA, format_checker=FormatChecker())


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def check_url(value):
    url = urlsplit(value)
    require(url.scheme == "https" and url.hostname and url.username is None and url.port in (None, 443)
            and not any(c.isspace() or c == "\\" for c in value), "invalid HTTPS source")


def validate(row):
    error = next(VALIDATOR.iter_errors(row), None)
    if error:
        raise ValueError("schema: " + error.json_path)
    require(type(row["version"]) is int and type(row["schema"]) is int, "integer required")
    require(row["detected"] <= row["checked"] <= row["fresh_until"], "invalid check interval")
    require(row["ends"] is None or row["effective"] <= row["ends"], "invalid validity interval")
    check_url(row["source"])
    for item in row["origin"].values():
        check_url(item["url"])
    for field, spec in fields(row["category"]).items():
        if spec == URL:
            check_url(row["values"][field])
    if row["category"] == "directory_price":
        require(row["values"]["quoted_on"] <= row["checked"], "price not yet observed")
    if row["status"] in ("confirmed", "cancelled"):
        require(row["review"] and row["published"] <= row["checked"], "missing editorial evidence")
    if row["review"]:
        check_url(row["review"]["proof"])
    return row


def decision(row, on):
    validate(row)
    day = date.fromisoformat(on).isoformat()
    if row["status"] not in ("confirmed", "cancelled"):
        return row["status"]
    if day < row["checked"] or day < row["effective"]:
        return "future"
    if day > row["fresh_until"] or (row["ends"] and day > row["ends"]):
        return "stale"
    return row["status"]


def reconcile(rows):
    """Same stable identity, overlapping edition, inconsistent assertions: quarantine both."""
    groups = {}
    for row in rows:
        validate(row)
        groups.setdefault((row["id"], row["version"]), []).append(row)
    for group in groups.values():
        conflicts = any(any(r[k] != group[0][k] for k in
                             ("category", "status", "values", "effective", "ends", "region", "scope"))
                        for r in group[1:])
        if conflicts:
            yield from (dict(r, status="conflict", review=None) for r in group)
        else:
            yield group[0]


def alerts(old, new, region, consent, on):
    if not consent or not region:
        return []
    return [r["id"] for r in reconcile(new) if r["region"] == region and decision(r, on) == "confirmed"
            and (r["category"] in ("hunting", "fishing", "act") or
                 (r["category"] == "news" and r["values"]["importance"] == "important"))
            and (r["id"] not in old or (r["version"] > old[r["id"]]["version"] and any(old[r["id"]][k] != r[k]
                for k in ("values", "scope", "region", "effective", "ends", "status"))))]


if __name__ == "__main__":
    import json
    print(json.dumps(SCHEMA, ensure_ascii=False, indent=2))
