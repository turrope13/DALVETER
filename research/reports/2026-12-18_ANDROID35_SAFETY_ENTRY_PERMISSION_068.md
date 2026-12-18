# DALVETER №068: Safety entry and Android notification permission

[Run 50243455494](https://github.com/turrope13/DALVETER/actions/runs/50243455494) / [job 154961307136](https://github.com/turrope13/DALVETER/actions/runs/50243455494/job/154961307136): **PASS**. Exact unchanged product source `5ff1e934996712b07248fb018af50e535a16e968`; exact workflow head `fd33407c2389a35b7a4890e935fe38697c7aa85e`. Review-only evidence; public disposable Android 35 emulator.

- **18/18 host tests:** 13 UI geometry and five focus/target tests before Android setup.
- **9/9 runtime phases:** offline prefix; guest; Home; Profile; Control Center; My Data; exact SAFETY card with guarded own-window bounds and focus; empty Safety screen (“Безопасность” and “Планов пока нет”); read-only permission query; offline suffix.
- **Measured permission:** one package-specific `POST_NOTIFICATIONS` record returned `granted=false`. Report `post_notifications_granted=false`, `permission_prompt_requested=false`. The app did not request the permission in this check. This does not show a user denial, test the Android prompt, or establish delivery behavior.
- **Effective offline, prefix and suffix:** two consecutive observations each with airplane mode 1, Wi-Fi 0, and no active default network. Raw `mobile_data=1` matched on both; this preference alone is not a connection.
- **Cleanup PASS:** package install succeeded; no APK/AAB remained in checkout; emulator stop and independent AVD absence verified. No package or screenshot in the artifact.

[Artifact 17203072058](https://github.com/turrope13/DALVETER/actions/runs/50243455494/artifacts/17203072058), 2246 bytes. Independently verified SHA-256 `fb734b273734c1d94e189d3ac3ebe2971684426e9fa01fbd104d170d4743ed29` and 11 allowlisted text/JSON entries before reading runtime receipts.

**NOT_RUN:** a permission prompt/accept/deny, plan creation, future WARNING, DUE, cancellation, physical/OEM/locked-device behavior, reboot, signed upgrade, RuStore release. No repeat was run.
