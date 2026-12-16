# NATIVE-ANDROID-VALIDATION-002

Run 49725978265 on d625e5cf42476e3b549f5955e283eeb53cdf4fbd: BLOCKED at sdkmanager command not found (exit 127). Source provisioning, host policy, C++ compile, APK and device tests NOT_RUN. New workflow checks existing exact SDK components first, locates sdkmanager under ANDROID_HOME command-line tools if necessary, installs missing components only, verifies NDK revision and CMake path. No version changes. New run pending; if SDK tools are absent, reports missing packages explicitly. Parallel UI run 49725692625 not modified. No paid resources or merge.
