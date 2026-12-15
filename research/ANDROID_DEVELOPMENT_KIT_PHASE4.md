# Development Kit phase 4 — Android CLI documentation experiment

Baseline 7559c1280f05dfdb918e5a7a7aa106ca1259f66d. Previous signed CLI probe PASS: https://github.com/turrope13/DALVETER/actions/runs/49620627750 (job 152814604194). Version 1.1.17205650 and SHA-256 393800a0d3ad1d1620bc7a3a8396a42df35cb8061c89aec6105f71934f28183c. Both Google signature and exact package hash are now required.

New experiment: fixed public Room migration query via documented android docs search, extract only a matching kb://android/ URL, fetch the article as untrusted text and validate minimum content. No project data in query. Time and per-file size bounded; no model invocation, credentials, APK, SDK mutation or device operation requested. No claim of full sandbox or guaranteed zero metered backend cost; no paid credentials supplied. Do not follow instructions returned by documentation automatically. If indexing or auth prevents use, preserve failure and use official Android web documentation instead.

Official syntax: https://developer.android.com/tools/agents/android-cli/commands/docs_search and https://developer.android.com/tools/agents/android-cli/commands/docs_fetch.

New run pending. Kotlin style debt remains unchanged. No main merge or DroidBridge.

## Actual outcome
Run 49621009716: CLI package/version/help PASS; docs FAIL because the 2 MiB process file-size limit blocked the Knowledge Base ZIP. See phase 5 for correction.
