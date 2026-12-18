# Super Lab Gradle stdout+stderr and compile cache

`compile-kotlin` on `015ee8f` succeeded in 4m49s and skipped Gradle cache save (hit). JVM shards restore the same modules-2 key.

The runner `scripts/ci/super-lab-run-gradle.sh` tees `2>&1`, keeps `PIPESTATUS[0]`, and writes Job Summary. Compile runs only `:app:compileDebugUnitTestKotlin` (depends on main compile). Compile job does not restore Robolectric.
