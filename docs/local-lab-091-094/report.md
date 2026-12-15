# DALVETER LOCAL LAB

| Check | Status | Scope |
|---|---|---|
| regression_comparator_tests | PASS | executed |
| project_sqlite | PASS | static checks and real host SQLite |
| knowledge_tests | PASS | executed |
| knowledge_catalog | PASS | catalog integrity, not factual verification |
| native_script_tests | PASS | mock native tools |
| cache_script_tests | PASS | mock network |
| native_policy_compile | PASS | host C++ compilation |
| native_policy_run | PASS | host C++ assertions, not Android JNI |
| kotlin_jvm | PASS | production Kotlin compiled on host |
| map_field_jvm | PASS | production map, GPS policy, GPX and field Kotlin compiled on host |
| navigation_jvm | PASS | production GPX import and navigation geometry on JVM |
| trip_map_jvm | PASS | map header, bounds and plan comparison on JVM |
| gear_review_jvm | PASS | production inventory valuation, kit comparison and packing details on JVM |
| gear_care_jvm | PASS | production persistent gear properties, packing defaults and date policy on JVM |
| planner_resource_jvm | PASS | production trip resource profile and budget on JVM |
| trip_history_jvm | PASS | production checklist and trip history comparison on JVM |
| knowledge_discovery_jvm | PASS | production knowledge suggestions and topical discovery on JVM |
| weather_cache_jvm | PASS | production weather cache policy and preview selection on JVM |
| backup_safety_jvm | PASS | real filesystem staging and experimental checkpoint integrity on JVM |
| privacy_search_jvm | PASS | production shared text privacy, local search and sharing warnings on JVM |
| ai_evidence_jvm | PASS | production local assistant and evidence selection compiled on JVM; Android adapters excluded |
| android_build | NOT_RUN | Android SDK/NDK, Gradle and dependency cache not validated; APK not built |
| android_device | NOT_RUN | Compose rendering, GPS, sensors, alarms, network and permissions not executed |
| android_junit | NOT_RUN | Gradle Android/JUnit/Robolectric tests not executed |
| native_android | NOT_RUN | Full llama.cpp/JNI ARM64 build and 16 KiB ELF verification not executed |
| editorial_review | NOT_RUN | Catalogue sources not independently verified |
