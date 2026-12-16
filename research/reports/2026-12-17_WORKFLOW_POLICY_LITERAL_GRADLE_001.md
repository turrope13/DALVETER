# DALVETER — точная политика Gradle в лабораторной приёмке

Изолированная инфраструктурная правка над проверяемым draft #78 (`30f6f475c48a231bc41d593a11d253b5ceb44361`); проверки главной ветки, аккаунт, исходники приложения и публикация не меняются.

## RED

[CI 49919992604](https://github.com/turrope13/DALVETER/actions/runs/49919992604), commit `2eb17b00561828b4fc046ba0bec493c051c3d1cb`: на фактическом `research/workflow_policy.py` 33 YAML (включая один временный test workflow), пять ожидаемых findings: native parity, backup-document, candidate-manifest, candidate-quality и field-reliability-validation. У fixtures 18 тестов, 15 ожидаемых failing subtests, без ошибок выполнения. Это существующий сбой будущего package-free lab-preflight, а не доказательство сбоя самого приложения.

## Правка

- Четыре package-free workflow вызывают не переменный массив, а прежние команды как литералы. Сохраняют порядок параметров, dry-run, проверку графа и выходов, test selectors и paths. Разрешение привязано к точной паре workflow/job и двум точным строкам.
- Единственное новое разрешение на `:app:assembleDebug` относится к **прежнему** одноразовому ARM64 native parity job. Его YAML не меняется; только push в три известных validation-ветки, no APK upload. Policy теперь дополнительно запретит этому workflow любой иной тип события, ref, tag, upload и сторонние Actions кроме закреплённого checkout. Обычный PR→main остаётся package-free.
- Новые тесты проверяют реальные YAML и отрицательные случаи: незакреплённые массивы, bundle/assemble в source-only, иной job, x86/release для native, main/tag/PR/dispatch, upload-artifact. Ни один тест не вызывает Gradle из этих негативных fixtures.
- GREEN: PENDING. Проверяем фактический repo-wide policy, unit tests и actionlint, не подменяем ими полный Android/устройство/релиз. Не сливать автоматически.
