# DALVETER — P0 COMPLETE RECOVERY REPORT

Started 2026-12-20 12:41:57 UTC / 15:41:57 MSK. **Work in progress; not a new Android baseline.**

## Protection and baseline
- Exact historical full application: `a28df30e785680366023fd6aee92583c6b74b0ef`, 1801 PASS / 1 FAIL / 1 SKIP, Lint 0 errors / 116 warnings / 30 informational. Do not mix with this cycle. See [previous recovery](2026-12-20_PETRO_ENV_RECOVERY.md).
- Exact first candidate: `d955c7f34f3ab13eed70a466cac9f8dd064603ad`, verified tree `3d172ef49f6916f478317987987176a4996eac6e`. No existing Actions run at this source SHA. GitHub public branch inventory verified before work:

| Branch | Start SHA |
|---|---|
| `petro/integration-20261220` | `d32a67b1e487d233e4a07464ee99d8df2c5b7d45` |
| `petro/design-ultra-lab-20261220` | `b33aad092264b42d0a31ceb941d778ed75defe38` |
| `petro/map-diagnostic-20261220` | `d955c7f34f3ab13eed70a466cac9f8dd064603ad` |
| `petro/gps-unverified-20261220` | `0ad14745bc864fd362a56998489911519e3b67ff` |
| `petro/knowledge-unverified-20261220` | `0c5b55e14d1f8791dd5573125c745f23705661c9` |
| `petro/nav-caption-unverified-20261220` | `4ac10202b31505d0ea0acadd5fcdd9dc8ffbdfe1` |
| `petro/qwen-receipt-unverified-20261220` | `6dbceb278fe80a566175f3d499a14a89a3e22a8b` |
| `petro/recovery-unverified-20261220` | `4155513acdaa4d61b4da85c7dfb6f07811c6f482` |
| `petro/weather-unverified-20261220` | `872431fdee311675e054e989f8a9f8602a7c9fef` |

## New runtime evidence (d955)
- New Dot Cloud: Debian 13.7; 20 GiB workspace, initially about 40 KiB used; about 9.2 GiB available RAM, no swap. Old toolchains and caches not in the usual locations. The fresh VM exposed no `oom_kill` evidence; historic OOM/root cause is unknown. Historical Kotlin stop was a missing generated `R.jar`, not a proven AGP/RAM issue.
- Official Google AGP marker and sample Maven Central POM returned HTTP/2 200 via managed network without redirects; certificate verification left on. This tests access, not AGP configuration/compilation.
- Four independent host commands executed with exit 0: SQLite journal Python tests **12/12**, QA Python tests **309/309**, starter basemap **7/7** geometry samples, Pacific map wrapping **1/1** source check. Static QA transcript SHA-256 `bca20ec369afa1f0295bb0ff053718e851e76bfca506de6466584473fbe185e7`, wrap transcript SHA-256 `c6fa4cda29e5606ad117f07f0578ca00da078fcd359cfe8b285003e6221fe6fa`. These are **not** tests launched by Android/JVM or Robolectric.
- Independent read-only corroboration: 36/36 upstream reference file blobs and license evidence checked; 134 registry records (19 pinned with evidence, 114 not verified, one with unconfirmed license). This is a source inventory, not legal clearance or a command-run result.

## Staging
One cloud builder owns all heavyweight local tasks. Runtime order: fresh dependency warming with TLS on → verified SDK JARs and clean exact worktree → two map methods + fresh JUnit → candidate-by-candidate → full JVM and Lint → native/device and test APK if gates pass. No APK, no test result claimed for unresolved stages. Standard hosted public GitHub Actions fallback only after review of exact workflow, actionlint, and source/tree gate. Historical CI [50462183788](https://github.com/turrope13/DALVETER/actions/runs/50462183788) is a different SHA, and its Actions cache is not downloaded as a local build artifact. Codespaces paused until a verified free quota.
