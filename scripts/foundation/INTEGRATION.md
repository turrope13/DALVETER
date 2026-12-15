# DALVETER Foundation tooling
This additive package contains offline development utilities only. No production Android code or runtime dependency changes. Use sh explicitly on Android shared storage.
Trusted baseline: CANDIDATE 029, SHA-256 940818a3157bdd5f110f994917ca0620b75557dc338b830121ce5845f0ae74fe.
For multi-branch planning, use complete trusted manifests from the same baseline: sh multi_branch_plan.sh base.sha256 branch1.sha256 branch2.sha256 [branch3.sha256 ...]
Exit 0: no detected file/path conflict. Exit 2: invalid input. Exit 3: conflict. Output changed_branches indexes start at 1 and follow argument order. A dash in proposed means absent/deleted; question mark means conflict. No automatic application, deletion, rename detection, content merge or semantic compatibility check. Review all proposed changes.
For whole-tree integrity: sh verify_complete_tree.sh trusted_root full_manifest.sha256. For baseline regression: sh regression_baseline.sh trusted_root full_manifest.sha256 gradle-8.9-bin.zip integrated.tsv.
All manifests must be independently generated, complete, immutable and trusted; no simultaneous changes to trees. Do not run on hostile archives or treat SHA-256 as a signature.
Release still requires full Android compilation, instrumentation/device tests, actual dependency resolution, vulnerabilities and license review, and publication acceptance.
