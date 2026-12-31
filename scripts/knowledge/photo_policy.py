"""Photo metadata contract shared by staging, import and offline CI audit."""
import re
from urllib.parse import urlsplit

LICENSE_PATHS = {
    "CC-BY-2.0": "/licenses/by/2.0",
    "CC-BY-2.5": "/licenses/by/2.5",
    "CC-BY-SA-2.0": "/licenses/by-sa/2.0",
    "CC-BY-SA-2.5": "/licenses/by-sa/2.5",
    "CC0-1.0": "/publicdomain/zero/1.0",
    "CC-BY-3.0": "/licenses/by/3.0",
    "CC-BY-4.0": "/licenses/by/4.0",
    "CC-BY-SA-3.0": "/licenses/by-sa/3.0",
    "CC-BY-SA-4.0": "/licenses/by-sa/4.0",
    "Public-domain": "/publicdomain/mark/1.0",
}
# Existing Android bundles use these exact jurisdiction paths. Do not extend
# LICENSE_PATHS, which is also the allowlist for the separate import pipeline.
BUNDLED_LICENSE_PATHS = {
    **LICENSE_PATHS,
    "CC-BY-SA-2.0-DE": "/licenses/by-sa/2.0/de",
    "CC-BY-SA-3.0-DE": "/licenses/by-sa/3.0/de",
    "CC-BY-SA-3.0-NL": "/licenses/by-sa/3.0/nl",
    "PUBLIC-DOMAIN": "/publicdomain/mark/1.0",
}
MAX_PHOTOS_PER_ARTICLE = 32

def safe_https(value):
    if not isinstance(value, str) or not value or any(c.isspace() or ord(c) < 32 for c in value):
        return False
    try:
        url = urlsplit(value)
        return (url.scheme == "https" and bool(url.hostname)
                and url.username is None and url.password is None
                and url.port in (None, 443))
    except ValueError:
        return False

def valid_license_url(code, value):
    return _matches(code, value, LICENSE_PATHS)

def bundled_license_url(code, value):
    return _matches(code, value, BUNDLED_LICENSE_PATHS) and app_accepts_license(code, value)

def _matches(code, value, paths):
    if not isinstance(code, str) or code not in paths or not safe_https(value):
        return False
    url = urlsplit(value)
    return (url.hostname == "creativecommons.org"
            and "?" not in value and "#" not in value
            and re.fullmatch(re.escape(paths[code]) + r"(?:/deed\.[a-zA-Z-]+)?/?", url.path) is not None)

def app_accepts_license(code, value):
    """Same deed rules as KnowledgePhotoMetadata.knowledgeLicenseMatches."""
    if not isinstance(code, str):
        return False
    key = code.strip().upper().replace(" ", "-")
    if key == "CC0":
        key = "CC0-1.0"
    if key == "PUBLIC-DOMAIN":
        key = "Public-domain"
    if not isinstance(value, str) or len(value) > 4096 or not safe_https(value) or not value.startswith("https://"):
        return False
    if urlsplit(value).netloc not in ("creativecommons.org", "creativecommons.org:443"):
        return False
    return _matches(key, value, BUNDLED_LICENSE_PATHS)

def license_findings(catalog, credits):
    """Problems that would hide a photo or break the offline license audit."""
    articles = {article["id"]: article for article in catalog.get("articles", [])}
    findings = []
    for article in catalog.get("articles", []):
        cover = article.get("imageAssetPath")
        if not cover or not str(cover).startswith("knowledge/photos/"):
            continue
        row = credits.get(article["id"])
        if not isinstance(row, dict) or row.get("assetPath") != cover:
            findings.append(f"{article['id']}: cover has no matching credit")
    for ident, credit in credits.items():
        if ident not in articles:
            findings.append(f"{ident}: credit without an article")
            continue
        gallery = credit.get("gallery", [])
        if not isinstance(gallery, list):
            findings.append(f"{ident}: gallery is not a list")
            gallery = []
        for index, photo in enumerate([credit, *gallery]):
            if not isinstance(photo, dict):
                findings.append(f"{ident}: photo {index} is not an object")
                continue
            code, url = photo.get("license"), photo.get("licenseUrl")
            label = "cover" if index == 0 else f"gallery {index}"
            if not _matches(code, url, BUNDLED_LICENSE_PATHS):
                findings.append(f"{ident}: {label} license {code!r} does not match {url!r}")
            elif not app_accepts_license(code, url):
                findings.append(f"{ident}: {label} license would be rejected by the app")
    return findings
