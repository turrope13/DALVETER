# Knowledge photo identity audit (revision 52)

Candidate base: `1a5e6e590c0288605229fdd6fd7c7fb64002d62d`. Six bindings were quarantined, not their articles or text. The original, unchanged files remain recoverable in the base commit and source backup. All remaining image hashes and attribution links pass the offline structural audit. This is not a comprehensive taxonomic or food-safety review.

| Article | Wikimedia source | Reason |
|---|---|---|
| `fungi-inkcap` | [41318173](https://commons.wikimedia.org/?curid=41318173) | Coprinellus micaceus, not Coprinus comatus |
| `fungi-false-morel` | [83905661](https://commons.wikimedia.org/?curid=83905661) | Prepared dish, not the organism in its natural setting |
| `plants-willow` | [151003464](https://commons.wikimedia.org/?curid=151003464) | Person, not a plant |
| `plants-reed` | [158297285](https://commons.wikimedia.org/?curid=158297285) | Bird, not a reed |
| `plants-yellow-water-lily` | [76102430](https://commons.wikimedia.org/?curid=76102430) | Nymphaea hybrid, not Nuphar lutea |
| `plants-bilberry` | [64447704](https://commons.wikimedia.org/?curid=64447704) | Berries served in a dish; species not verified |

Metadata corrections: [31095831](https://commons.wikimedia.org/?curid=31095831) is a scientific illustration by Marc Serra, not a photograph; [22209](https://commons.wikimedia.org/?curid=22209) credits Marek_bydg. No image bytes changed for these two records.

Verification: 720 articles (719 active), 577 credited covers, 576 unique photo files, zero integrity errors. The knowledge Python suite passed 50/50, preceded by intentionally failing regression checks. Android/Kotlin tests and build are not accepted yet. A backup duplicate-key regression and gallery timeout diagnostics are test-only; the previous gallery failure remains unresolved pending runtime evidence. No map, navigation, data storage implementation or packaging changes.
