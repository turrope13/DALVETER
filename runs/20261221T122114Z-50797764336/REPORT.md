# Android Ultra Lab CI report

- run: 50797764336 / attempt 1
- ref: refs/heads/arena/3ea62175-dalveter
- commit: d20f869070d67b6e9feb88e21c3f262e1a0b1592
- native AI: true
- date (UTC): 2026-12-21T12:21:05.687376
- gradle step exit: 

## Unit tests
```json
{
  "tests": 1204,
  "passed": 1202,
  "failures": 1,
  "errors": 0,
  "skipped": 1,
  "files": 180
}
```

### Failed tests (1)
```
ru.dikora.app.ui.screens.TrackRecordingPanelTest#refreshKeepsSelectedIdentityAndDeleteRequiresConfirmation: androidx.compose.ui.test.ComposeTimeoutException: Condition still not satisfied after 15000 ms
```

## Lint
```json
{
  "available": false
}
```

## APK audit
```json
{
  "available": false,
  "file": "app/build/outputs/apk/debug/app-debug.apk",
  "error": "AttributeError(\"'APK' object has no attribute 'validate_certificates'\")"
}
```

## Secret scan (gitleaks)
findings: 3

## Semgrep
findings: 0

## Artifacts
```
reports/apk-audit.err
reports/apk-audit.json
reports/apk.sha256
reports/gitleaks.json
reports/gradle-build.log
reports/gradle-dependencies.err
reports/gradle-dependencies.txt
reports/lint.json
reports/sbom.cdx.json
reports/semgrep.json
reports/unit-tests.json
```
