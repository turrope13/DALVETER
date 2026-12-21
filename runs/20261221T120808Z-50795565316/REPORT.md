# Android Ultra Lab CI report

- run: 50795565316 / attempt 1
- ref: refs/heads/arena/3ea62175-dalveter
- commit: 413e9f30afd64c5c42b7028b83167e205efbc65c
- native AI: true
- date (UTC): 2026-12-21T12:08:03.316515
- gradle step exit: 0

## Unit tests
```json
{
  "tests": 1204,
  "passed": 1203,
  "failures": 0,
  "errors": 0,
  "skipped": 1,
  "files": 180
}
```

### Failed tests (0)
```
```

## Lint
```json
{
  "available": true,
  "total": 164,
  "by_severity": {
    "Warning": 134,
    "Information": 30
  },
  "fatal": []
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
