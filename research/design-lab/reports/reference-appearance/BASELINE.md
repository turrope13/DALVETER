# Reference and appearance baseline

Commit 3e323f83569e18f668f9c72a3d86981629e66815. Six method names come from AI_TEST_COMPARISON.tsv at e8068fe. No source or test edits in either baseline run. SDK 34 Robolectric native graphics, one class per JVM, one Gradle worker, native AI disabled.

| Methods | V1 + NEXT | Full shell |
|---|---|---|
| SwissAppearanceGridStabilityRootUiTest, 390 and 320 | Missing full Swiss dock at line 193 | Actual existing thumbnail |
| SwissR59KnowledgeDomainFilterSwissRootUiTest | Missing full Swiss dock at line 220 | Expected revision 59, got 61 |
| SwissR59KnowledgePluralRootUiTest | Missing full Swiss dock at line 210 | Expected revision 59, got 61 |
| KnowledgeDomainFilterTextInkUiTest, Swiss and legacy | Expected revision 59, got 61 | Expected revision 59, got 61 |

NEXT dispatched to ReleaseV102App before initializing the full shell. Its tab bar opens the catalogue through Reference and the theme editor through Settings. The full Swiss tests require the legacy journal witness, full dock, More and Profile. They must keep all of those checks. Test the actual NEXT routes separately.

NEXT failed 6/6 in 438.844 s (24,221 log bytes). Full failed 6/6 in 196.506 s (26,348 bytes). Both exited 1. To reproduce at the baseline, copy scripts/quality from this branch and run PROFILE=next and PROFILE=full with bash scripts/quality/reference-check.sh six.

## Data

The shipped catalog-v1.json SHA256 is 2beb5692055a993d5444de725109c02f7a00e54b507e74888d9085dc58f27b19. Revision 61 is required by reviewedNatureEntries. There are 1,000 distinct IDs, 999 active offline entries, 71 fish, 27 predator matches and one Rutilus rutilus. Keep the Russian grammar and filter counts. The reviewed nature subset has six plants, six fungi and thirteen seasonal entries.

photo-credits.json SHA256 is ee87b31805157febba9a8bcca30cd8c2064162bba06a14ab9ed391871ba1a248. All 633 asset checksums match. There are 570 covers without extra gallery images and 21 sets of three. No additional cross-species associations.

## Native pixel checks

All eight theme assets exist. The production image uses a 4 dp inset, 64 dp height, then a 4 dp gap. The marker starts at y=72 dp. The historical control used full width from y=0 and sampled y=67..69. The light inactive marker uses the card contour, mixing hairline with 10% ink. Keep native comparisons of 36 positions, at least 29 matches and 12 distinct colors, and nine marker samples.
