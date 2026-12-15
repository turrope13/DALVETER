# DALVETER · 016

В scripts/diagnostic/tools.json перечислены 17 файлов инструментов с адресами и SHA-256. Архив исходников не содержит их двоичных копий. Список инструментов не заменяет проверку лицензий всех транзитивных зависимостей APK. Права на графику, карты и иллюстрации требуют отдельной проверки. MET остаётся выключенным.

---

# DALVETER · 014

Условия MET Norway проверены 12.12.2026 по https://api.met.no/doc/TermsOfService и https://api.met.no/weatherapi/locationforecast/2.0/documentation . Нужны принятие человеком с полномочиями, идентификация и контакт, атрибуция CC BY 4.0, ограничение трафика ниже 20 запросов/с на все установки, работа только при использовании приложения, кэширование и соблюдение Expires. Для России выбран интервал не менее 3 часов. Прямые обращения раскрывают IP и координаты. Поставщик рекомендует прокси. Запросы прогноза не отправлялись. Права на карты и фото проверяются отдельно.

---

## История до 014

# DALVETER — licensing inventory (009, incomplete)

No paid API, paid image, subscription or external hosting added. The new selection vector comes from existing DALVETER_ASSETS_FINAL library; actual provenance/ownership of the entire library needs owner review. Existing photos and credits are unchanged; local catalog structural license/hash checks passed, not independent review of every photo. MET terms reviewed at https://docs.api.met.no/doc/TermsOfService; open data require CC BY 4.0 attribution, license link and indication of modifications; provider not activated. No user coordinates sent. Mapsforge remains in version catalog; external map data license/attribution, offline distribution rights and each dependency/license version must be confirmed before release; see `docs/DIKORA_MAP_DATA_LICENSING.md` and `app/src/main/assets/licenses`. Native llama.cpp source/license not present locally, release remains blocked. No assertion that full license compliance is established.

## UNIFIED 010 — 2026-12-12
Two new vectors copied byte-identically from existing upstream ASSETS FINAL; no third-party graphics downloaded. MCHS cold-water source used for scoped paraphrase with title/URL/date in catalog, official page declares CC BY 4.0. MET terms revision 2026-11-05 reviewed; acceptance remains owner responsibility; no API use. Full native and release licensing audit still pending.


## UNIFIED 011 — 2026-12-12
No new dependencies, models, API activation, images or licenses introduced. MET usage remains disabled pending owner agreement/contact, provider-wide architecture and review.


## UNIFIED 012 — 2026-12-12
No new dependencies, assets, external services or licensing changes. MET owner terms and aggregate traffic compliance remain unresolved; no live use.


## UNIFIED 013 — 2026-12-12
Новых внешних зависимостей, моделей и графики не добавлено; лицензии не менялись. Полная актуальная проверка RuStore и лицензий перед выпуском остаётся.
