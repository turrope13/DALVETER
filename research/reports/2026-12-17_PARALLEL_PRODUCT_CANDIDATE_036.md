# DALVETER №036 — четвёртая параллельная интеграция

17.12.2026. Изолированная ветка `validation/parallel-product-candidate-036-20261217` на основе точного исходника №035 `683687530ecbd528da03660c3af4f3fbed4417e5` [#267](https://github.com/turrope13/DALVETER/pull/267). [Исходниковый CI базы 50096325279](https://github.com/turrope13/DALVETER/actions/runs/50096325279): 1500 PASS / 1 SKIP / 0 FAIL, Lint 0 ошибок/fatal; прежнее доказательство не переносится автоматически на новую интеграцию.

| Донор | Изменение | Точное узкое доказательство |
|---|---|---|
| [#266](https://github.com/turrope13/DALVETER/pull/266) | Раньше панель запрашивала GPS для трека, который не может продолжаться после сброса счётчика; экспорт и новый трек остаются. | `eb041ae9c14da152bd400508396bdda22a35af02` [50097403092](https://github.com/turrope13/DALVETER/actions/runs/50097403092), 2/2 JVM UI |
| [#263](https://github.com/turrope13/DALVETER/pull/263) | Числа черновика ресурсов восстанавливаются только для того же плана и неизменённого сохранённого профиля; автозаписи нет. | `d8f815aa3ec8233436009d9f55192d053f309f7a` [50095542408](https://github.com/turrope13/DALVETER/actions/runs/50095542408), 14/14 JVM |
| [#268](https://github.com/turrope13/DALVETER/pull/268) | Одна доступная цель Checkbox на строку предмета комплекта; тап по названию меняет требуемый ID. | `258053b757b8cd41feb6a332d66ce59ff9812543` [50101078592](https://github.com/turrope13/DALVETER/actions/runs/50101078592), 21/21 JVM, физический TalkBack NOT_RUN |
| Локальный ИИ | Статус выбранной модели объясняет реальное ограничение ОЗУ; режимы, разрешения и сетевые вызовы не изменены. | `5b6630addee74bebf5a11908b1b17e0c1594c3ae` [50094764598](https://github.com/turrope13/DALVETER/actions/runs/50094764598), 3 целевые регрессии PASS на ветке донора |
| [#270](https://github.com/turrope13/DALVETER/pull/270) | В полевых запасах некорректная вставка не превращается в допустимое количество; пустое значение отличается от нуля. | `18884daaf1523f3836d1e5d81dbcf0d6c5066cc5` [50101078883](https://github.com/turrope13/DALVETER/actions/runs/50101078883), 4/4 JVM UI |

### Provenance and scope

Five nonoverlapping donor pairs (five Kotlin app files and five Kotlin tests). Before taking each exact donor Git blob, compared the seven modified path preimages with its merge base and verified three new tests absent (404 on both references). All matched; there is no hand merge or adaptation. For AI only the diagnostics source and regression file were taken from its verified #033-based donor, not other changes from that branch. None of the five donor workflows is carried. No new dependencies, upstream material, licenses or fees.

- #266 `app/src/main/java/ru/dikora/app/ui/screens/TrackRecordingPanel.kt`: `899bf45d1304b7c4bf5b3436382ba86acfaa9ca3` → `c44df8f4dcc9ff5b932f4548ed40f91613426046`
- #266 `app/src/test/java/ru/dikora/app/ui/screens/TrackContinuationClockUiTest.kt`: absent → `2b37e704fb7a3de8c8293cecbe28647d3b736387`
- #263 `app/src/main/java/ru/dikora/app/ui/screens/PlannerResourcePanel.kt`: `38faf3bf6b80ace71345fb48773d9c25b7ede29a` → `55d338fb67ed2cc05733b66209f2cd65181306a6`
- #263 `app/src/test/java/ru/dikora/app/ui/PlannerResourceInputUiTest.kt`: `62946323761b34a34fe4a812098d7c18468c1d6b` → `1f04e2f07c0ff4aee2f774aa7976a652dde4fec4`
- #268 `app/src/main/java/ru/dikora/app/ui/screens/GearKitInventoryCandidateRow.kt`: `97eb224e04e8d1b4d47400002fe9cece4e62f416` → `ed41cdfe96eee40e71df57737deb37fb189db93a`
- #268 `app/src/test/java/ru/dikora/app/ui/GearKitInventoryCandidateUiTest.kt`: `25a3e700debf7b62cb28b8381de86439cc571b9b` → `80d847b1be5a43c7584a2ff0b2d528fbca9074d7`
- AI memory `app/src/main/java/ru/dikora/app/data/ai/AiProviderArchitecture.kt`: `d1fd51cb71dfc336a35aaddeec79682ddbc41305` → `7f7dad18490c8420192a2d3c67caf9b7626e41ad`
- AI memory `app/src/test/java/ru/dikora/app/data/ai/LocalAiMemoryDiagnosticsTest.kt`: absent → `f50a999551ad94957454818fc4bcd9a0b3e166f4`
- #270 `app/src/main/java/ru/dikora/app/ui/screens/FieldCalculatorsPanel.kt`: `56f12ffce5c90d30cb93555585431b70edccacfc` → `50fc42924e8c036f6fd8ff159df96fb4e6f811c4`
- #270 `app/src/test/java/ru/dikora/app/ui/screens/FieldSuppliesStockInputUiTest.kt`: absent → `92367c22389d846a980dbba3bd62928d878c25ba`

### Verification and rollback

Точный исходник `126622c14b85c8c3a4b187641e5a8cfd27f134d5` — [общий CI 50102616973](https://github.com/turrope13/DALVETER/actions/runs/50102616973): Android JVM 1513 PASS / 1 SKIP / 0 FAIL; Lint 0 ошибок/fatal, 134 warnings и 31 info; host/provenance PASS; граф без упаковки, APK/AAB в выводах нет. Устройство, новый APK/AAB и RuStore NOT_RUN. Existing field reliability workflow configuration changed by one allowlist entry only. The expected exact-head package-free workflow runs full Android JVM/Robolectric, Lint, host, provenance and no-package task/output guards. Device, actual GPS/TalkBack/inference, new APK/AAB, release signing, publication, data upgrade and RuStore all NOT_RUN; APK №032 unchanged. Main untouched. To roll back, revert the atomic integration on this draft or restore the exact prior product tree; no byte-format changes, migrations or destructive storage operations.
