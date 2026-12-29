# DALVETER release v1 — map data and hunting-ground boundary readiness

Audit date: 2026-12-29. Exact inherited source: 1e4feac08bb63e5515a0d6d63623c1870d2cc754.

## Available without downloads

The inherited `dv_starter_basemap.xml` is a bundled 1:110m Natural Earth physical overview of northern Eurasia. It is not a street/terrain map or a navigation product. The exact existing provenance record is `research/STARTER_BASEMAP_PROVENANCE.md`. Natural Earth publishes its map datasets in the public domain, including commercial use: https://www.naturalearthdata.com/about/terms-of-use/ (terms page opened 2026-12-29). No change to dataset or engine.

The first version uses this existing resource before network access. The new map screen has no import/download controls. A directory contact point is shown on the overview only if within the image extent; it is not a boundary or permission to hunt.

The previous full app's offline Mapsforge map requires a separate imported file. Its code remains intact but is not part of the release-v1 map UI. Detailed offline national coverage is NOT available. Existing specific Chukotka pilot is a debug preview rather than general offline data.

## Detailed on-demand map

Existing `OnlineTileClient.kt` blob a914ba6f417ee5aeea60f8fc30f25050c4599390 uses public OSM raster TLS URL, DALVETER/version identification, 32 MiB Android HTTP caching, bounded visible-tile loading, response byte-size guards, no redirects and server cooldown handling. Existing renderer supplies attribution. No new provider activated automatically. The new screen requires explicit per-view online choice, identifies external exposure of IP/address and interpreted viewport, and links OSM copyright. It does NOT download entire regions or store archives.

Official OSMF policy opened on 2026-12-29: https://operations.osmfoundation.org/policies/tiles/ — public interactive viewing with appropriate attribution/cache/identification is allowed within the policy; bulk offline prefetch is prohibited, use is best-effort, no SLA. Public-tile deployment acceptance still requires checking actual device request headers, cache behavior, visible attribution, and availability on intended networks. No live requests made by this audit. No assurance of nationwide mobile internet or traffic capacity.

Full offline detailed coverage would require a separately sourced/converted ODbL vector dataset, exact redistribution/attribution/share-alike review and APK size/device performance acceptance. Do not fetch public raster tiles to make offline archives.

## Hunting-ground data

Federal 209-FZ, art. 39, regional schemes approved at subject level must supply maps with their boundaries. Official public copy (edition 29.12.2025, saved 13.08.2026) https://rpn.gov.ru/upload/iblock/117/7r9c39wozp205d8n0klxuplx7woklib1/FZ_209.pdf#page=51. This establishes regional source structure, not a permission claim or full current registry.

Found official metadata/directories (search indexed, content files not validated/redistribution not yet authorized):
- Volgograd: https://data.gov.ru/datasets/5733976d-9c29-4fc9-a277-8af38458ea9c — documented types, location, boundaries, tenure/status. The actual file and geometry were not retrieved (portal page not readable via search).
- Kirov: https://data.gov.ru/datasets/61fcdc51-179f-4ee0-8433-0bc02e0d696f — hunting registry, dataset date 28.07.2025. Actual file not retrieved.
- Tomsk: https://dpo.tomsk.gov.ru/opendata/7017069388-Ohotugodya — hunting territories registry, version CSV 2023-03-30. Search indexed exact URL https://dpo.tomsk.gov.ru/opendata/7017069388-Ohotugodya/data-20230330-structure-20230330.csv; actual file not retrieved. Registry age must be explicit, not current legal proof.
- Federal GIS project: https://ai.mnr.gov.ru/projects/245/ — project description, not verified public national geodata API/licence.

Official warnings about imperfect coverage:
- Perm prosecution report 01.12.2026: https://epp.genproc.gov.ru/ru/proc_59/mass-media/news/regional/e8744917/ — protected territory previously included in hunting scheme, corrected after review.
- Saratov report 06.10.2026: https://epp.genproc.gov.ru/ru/vmtp/mass-media/news/regional/e8669869/ — one district's hunting boundaries and EGRN registration missing.
- Federal standardized public-data conditions: https://data.gov.ru/information-usage (portal returned no readable content); example official text https://mon.tatarstan.ru/tipovie_yslovia.htm. Each dataset's exact publication terms, source date, third-party rights, and legal/cadastral correspondence need separate confirmation before embedding.

No nationwide boundary dataset obtained. No polygon fabricated or imported. Directory lane can provide verified business/contact points with explicit kind (office, entrance, approximate_center); a point must never substitute for boundary. Keep a separate optional boundarySourceUrl and current effective-date/source/CRS for future geometry. For each boundary, validate source identifier, coordinate reference, axis order, geometry validity, antimeridian and changes, legal scheme plus protected-area restrictions before display. Missing geometry is unknown, not available or prohibited by default. No prices or contacts invented here.

New map UI candidate: `app/src/main/java/ru/dikora/app/ui/map/V1FieldMapScreen.kt`, test `app/src/test/java/ru/dikora/app/ui/V1FieldMapScreenTest.kt` (three test methods, synthetic provider only). Android CI not executed by this child; no physical phone or production readiness claim.
