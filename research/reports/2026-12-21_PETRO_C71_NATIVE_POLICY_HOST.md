# ТЗ‑25 — exact c71 host C++ inference policy

c71a3b3de99e96f2ec9c251ac5a991e7ac23b606, tree 7967917ebdbdbd4e990e1729a296f6c952ddaed4, clean tracked worktree before/after. Both checked-in targets compiled and executed sequentially with g++ (Debian 14.2.0-19), C++17, `-O1 -UNDEBUG -Wall -Wextra -Werror -fsanitize=undefined -fno-sanitize-recover=all`, exact same production inference-policy header. Compiler and executables exited 0, no reported UBSan faults.

```text
19 native policy assertions passed
10000 deterministic randomized cases and 7 boundary assertions passed
```

First target `app/src/test/cpp/inference_policy_test.cpp`; second target `research/tests/native_policy_probe.cpp`. Counts are program receipts and not JUnit cases. Smoke policy inputs only: no JNI, Android real GGUF, packaged ARM64 ABI or APK acceptance. Executables stayed local.
