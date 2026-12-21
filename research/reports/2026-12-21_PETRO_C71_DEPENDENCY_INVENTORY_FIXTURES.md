# ТЗ‑25 — exact c71 host dependency inventory fixtures

Exact c71a3b3de99e96f2ec9c251ac5a991e7ac23b606, tree 7967917ebdbdbd4e990e1729a296f6c952ddaed4, clean tracked trees before and after.

`timeout 30s python3 -E -s -B scripts/local/test_dependency_inventory.py`: 11 PASS, 0 FAIL or SKIP, command exit 0, unittest time 0.012s. Synthetic temporary isolated manifests/cache. Tests verify direct-dependency inventory helper and input handling. Not inspection of every resolved artifact, vulnerability/advisory or third-party license clearance, or part of 1,836 JVM cases.
