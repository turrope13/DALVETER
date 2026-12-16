# DALVETER — точная политика Gradle в лабораторной приёмке

Изолированная инфраструктурная правка над проверяемым draft #78 (`30f6f475c48a231bc41d593a11d253b5ceb44361`); проверки главной ветки, аккаунт, исходники приложения и публикация не меняются.

## RED

[CI 49919992604](https://github.com/turrope13/DALVETER/actions/runs/49919992604), commit `2eb17b00561828b4fc046ba0bec493c051c3d1cb`: на фактическом `research/workflow_policy.py` 33 YAML (включая один временный test workflow), пять ожидаемых findings: native parity, backup-document, candidate-manifest, candidate-quality и field-reliability-validation. У fixtures 18 тестов, 15 ожидаемых failing subtests, без ошибок выполнения. Это существующий сбой будущего package-free lab-preflight, а не доказательство сбоя самого приложения.

## Правка

- Четыре package-free workflow вызывают не переменный массив, а прежние команды как литералы. Сохраняют порядок параметров, dry-run, проверку графа и выходов, test selectors и paths. Разрешение привязано к точной паре workflow/job и двум точным строкам.
- Единственное новое разрешение на `:app:assembleDebug` относится к **прежнему** одноразовому ARM64 native parity job. Его YAML не меняется; только push в три известных validation-ветки, no APK upload. Policy теперь дополнительно запретит этому workflow любой иной тип события, ref, tag, upload и сторонние Actions кроме закреплённого checkout. Обычный PR→main остаётся package-free.
- Новые тесты проверяют реальные YAML и отрицательные случаи: незакреплённые массивы, bundle/assemble в source-only, иной job, x86/release для native, main/tag/PR/dispatch, upload-artifact. Ни один тест не вызывает Gradle из этих негативных fixtures.
- GREEN: [49920185384, job 153856404652](https://github.com/turrope13/DALVETER/actions/runs/49920185384/job/153856404652) на `b663061d89fe7b76edd459641ebd7dd5132f64f5`: 18/18 тестов PASS; фактический repo-wide policy — 33 YAML, 0 findings; actionlint PASS. В заключительном docs/cleanup коммите удалён только временный тестовый YAML; исходники policy и четыре YAML с командами совпадают с проверенным SHA. Постоянных workflow 32. Gradle, APK/AAB, эмулятор, подпись, публикация и полный lab-preflight (другие jobs/Zizmor) не выполнялись в этом тестовом запуске. Настройки main не менялись; не сливать автоматически.
