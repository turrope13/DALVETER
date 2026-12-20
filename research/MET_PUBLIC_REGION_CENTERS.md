# Public fallback forecast centers (offline)

Source: Natural Earth 1:10m Populated Places:
https://www.naturalearthdata.com/downloads/10m-cultural-vectors/10m-populated-places/
Data terms: public domain, including commercial use:
https://www.naturalearthdata.com/about/terms-of-use/
Exact source commit: ca96624a56bd078437bca8184e78163e5039ad19 (raw GeoJSON independently redownloaded and matched). Source hash is pinned in the generator. Made with Natural Earth. Forecast
values, if separately requested, still follow MET Norway terms and attribution.

The catalog maps the 83 distinct RU ISO keys in the installed Debian trixie
iso-codes file, not all entries in every administrative roster, and not all
settlements: other/unverified codes return null. Do not equate ISO keys with
political boundaries or infer a forecast for the whole region. A reference
settlement is not necessarily the administrative capital (e.g. Kolomna and
Nazran are explicitly used as reference settlements). The Russian names and
point coordinates are from the identified Natural Earth records; coordinates
are truncated toward zero to four decimals and are approximate public centers.
Where the source contains duplicate town labels (Kirov, Rostov), the manifest
specifies the source region disambiguator. No phone location is used.

Generate the table rows offline from the pinned GeoJSON:
`python3 scripts/local/generate-met-region-centers.py /path/to/places.geojson`.
The original extract is not included in the app. A user must explicitly
request actual weather after the disclosure and pilot gate; lookup, choosing
a region and reading the forecast cache must not dispatch any network request.
