# GPS v3 — UNVERIFIED / DO NOT INTEGRATE

Durable recovery copy of a blocked candidate. Stored as inert diffs, outside Android source sets. Base: `a28df30e785680366023fd6aee92583c6b74b0ef`, tree `d5932021c4fed65af283c73105e7093ac9f06fdc`. Existing reviewed application files are unchanged on this branch.

| File | SHA-256 |
|---|---|
| 01-tests.diff | `8c44252084ab1b48cc136b368c0ace886e15a1d7b86791f1dde0b46d809a42f0` |
| 02-product.diff | `232193c78257c8878b2c20bbab7323de577571943f8520fc2346f545a66b94ff` |

Both diffs were checked against the exact base with a non-writing Git applicability check. Twelve test scenarios are defined, not run. The independent audit did not accept v3: provenance of delayed selection after permission-state change must remain attached to the original event. Do not apply to a product branch, show as fixed, or ship. Correct the blocked case in a new revision, independently review exact bytes and run regression tests first.
