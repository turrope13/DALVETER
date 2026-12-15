# DALVETER — Hunting field tool research, 2026-12-14

Scope: Russia, zero additional budget, offline first, original implementation.
Do not treat a checklist, map or astronomy result as permission to hunt.
No proprietary source code, assets or datasets imported; no paid services.

## Reviewed public documentation
- onX Hunt https://www.onxmaps.com/hunt/app/features — map layers, offline maps, marks, distance and area, tracks.
- HuntStand https://www.huntstand.com/huntstand-app/ — weather, astronomical data, area organization.
- Trail Sense https://kylecorry.com/Trail-Sense/ — MIT-licensed offline utility project; sensor availability, packing, battery, weather. Ideas only.
- OsmAnd https://www.osmand.net/docs/user/plugins/trip-recording/ — track management, recording configuration, markers.
- Organic Maps https://f-droid.org/packages/app.organicmaps/ — offline search, maps and interchange.
- CoMaps https://f-droid.org/packages/app.comaps.fdroid/ — outdoor layers and offline navigation.
- MBCompass https://f-droid.org/en/packages/com.mubarak.mbcompass/ — compass and Mapsforge maps.
- Offline GPX https://fdroid.gitlab.io/jekyll-fdroid/en/packages/dev.samuelq.gpx/ — local tracks.
- Locus Map https://docs.locusmap.app/doku.php/manual%3Abasics%3Awhatslocusmap — map/track organization.
- Garmin Explore https://www8.garmin.com/manuals/webhelp/GUID-A315BE5B-E191-4238-9712-D9C368997ADB/EN-US/GUID-870D246F-E11E-4E62-A970-62EB9147A1DD.html — collections and offline tracks, no claim of device compatibility.
- Avenza https://support.avenzamaps.com/hc/en-us/articles/360035193192-How-can-I-load-maps-with-no-internet-connection — georeferenced map import.
- Карты охотника https://www.mapsofhunter.com/ — regional layers, GPS.
- Huntmap https://huntmap.ru/o-proekte — region maps, restricted zones. Commercial data not copied.
- ГИС Охота https://rfi.mnr.gov.ru/projects/245/ and https://ohota.mnr.gov.ru/ — official source, no public API access assumed.
- Правила охоты https://www.consultant.ru/document/cons_doc_LAW_361066/78a0a2aeb15bf4f1d73e3bce18cef0c2cc1671d3/ — federal rules plus regional restrictions; revision 02.11.2026 reported by source, not a hardcoded rules engine.
- Official sources https://pravo.gov.ru/ https://www.mnr.gov.ru/ https://www.gosuslugi.ru/ https://mchs.gov.ru/
- МЧС Карелия https://10.mchs.gov.ru/deyatelnost/press-centr/novosti/5805786 — communicate itinerary, return time, emergency 112 and location.
- NWS https://www.weather.gov/safety/cold-faqs and https://www.weather.gov/arx/wintersafety — wind chill formula and domain; reference example 0 F, 15 mph -> -19 F.
- OpenStreetMap https://www.openstreetmap.org/copyright — ODbL attribution and database obligations.
- Geofabrik https://download.geofabrik.de/russia/ — regional OSM extracts; conversion to target format required.
- OpenAndroMaps https://www.openandromaps.org/en/downloads/russia and https://www.openandromaps.org/en/new-licensing-model-for-openandromaps — provider says CC BY-NC-ND 4.0 with conditions for commercial apps. Do not bundle until terms reviewed.
- iNaturalist https://help.inaturalist.org/en/support/solutions/articles/151000175695 — per-asset licensing, default noncommercial; no bulk reuse.
- Topografix https://www.topografix.com/GPX/1/1/ — schema already downloaded in previous research; no new GPX claim.

## Capability inventory / integration priorities
| Tool | State |
|---|---|
| Hunting-specific checklist and separate legal/safety counts | added, host tests |
| Official source directory | added UI; Android verification pending |
| Wind chill | added, host tests |
| Pressure observation delta and rate | added, host tests |
| Rescue coordinate brief, age and manual copy | added, host tests |
| Solar day and civil twilight with explicit regional date/UTC offset | existing astronomy reused in new UI; UI verification pending |
| Coordinates, formats, bearing, scale, fuel, supplies, energy and trip budget | existing source components |
| Sunrise, sunset and moon phase | existing source components |
| Personal track recording, GPX, checkpoint and lifecycle | existing core from 018-019, Android integration pending |
| Offline map coverage diagnostics | existing source component, further testing |
| Emergency plan / trusted contacts / return deadline | existing source components |
| Gear and checklist | existing source components |
| Hunting journal and photos | existing journal; dedicated safe conservation observations pending |
| Official regional restrictions metadata, date checked and expiry | priority; no unverified calendar or permission result |
| Offline regional map catalog, checksums and source timestamps | priority |
| Protected-area boundaries with official provenance | priority; no legal inference from OSM |
| Return point and parking/camp collection | priority |
| Route collections and GPX interoperability | priority |
| Personal track map overlay and service | priority |
| Compass sensor calibration diagnostics | priority |
| Battery estimate with actual samples and uncertainty | priority |
| Pressure sensor capability and sampling | priority |
| Weather alerts and cached observations | improve existing weather module |
| Offline elevation and terrain profile | research, verify datasets and licensing |
| Map import with georeferencing | research, verify supported formats |
| Wildlife identification educational materials and protected species | research; licensed media only, no live target prediction |
| Offline observation log and privacy | priority |
| Group check-in and explicit share | priority; no hidden tracking or claim of off-grid communication |
| Emergency source/offline safety reference | improve existing safety module |

## Current work
Candidate 020. New core uses only Kotlin/JVM. New Compose panel linked to FieldModeScreen.
No app build, no Android execution. Four pure calculation/review tools tested via 11 host scenarios;
daylight and source directory are UI integrations only. No new third-party dependencies.
Source inventory is not an exhaustive audit of the Internet. Live legal data, map licenses, and external API permissions require verification before integration.
