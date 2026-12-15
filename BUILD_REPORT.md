# DALVETER · 016

Скрипты scripts/diagnostic/build.sh и test.sh проверены отдельно от стандартного конвейера Android. Доставляемый файл DALVETER_DEBUG.apk имеет SHA-256 f1ab34e094e86b26e4ae7e7f6f2a3af549b122b1fe7dd69869df02fd38e9749f. Аудит подтвердил v2/v3 и 32 253 уникальных класса DEX. Точные журналы и ограничения приведены в integration/verification/016 и TEST_REPORT.json.

---

# DALVETER · 015

Собран отдельный диагностический APK без JNI, SHA-256 75728689bfcfc2c0d8e70c8522183b58d171ad92bfbcdc8ca56f8a52a143873b. Размер 24277739 байт. Подпись debug v2/v3 проверена apksig. См. BUILD_INSTRUCTIONS.md и integration/verification/015. D8 отбросил некорректные отладочные сведения о локальных переменных двух методов kotlinx-coroutines 1.7.3. Сборка через assembleDebug всё ещё заблокирована.

# DALVETER · 014

JDK Corretto 17.0.21, Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21. Граф зависимостей разрешён. Сборка assembleDebug остановилась на лицензии Build Tools 34.0.0. Отдельно AAPT2 8.7.3-12006047 с ресурсами android-all 15 связал ресурсы. Компилятор Kotlin с плагином Compose обработал все 257 основных файлов. Для JVM использованы BuildConfig от AGP, сгенерированный R, реальный код Room KSP и ресурсы AAR. Это не сборка APK. См. BUILD_INSTRUCTIONS.md.

---

## История до 014

# DALVETER — Android build evidence (UNIFIED 009)

**BLOCKED**. JDK 21 and host Kotlin 1.9.0 verified; Gradle wrapper JAR + pinned distribution checksum present; no installed Gradle, SDK platform 35, NDK 26.3.11579264, SDK CMake 3.22.1, emulator, adb or complete dependency cache. AGP 8.7.3, Kotlin 2.0.21, KSP 2.0.21-1.0.28, Compose BOM 2024.12.01, Room 2.6.1, Mapsforge 0.25.0. Local llama.cpp source tree absent; full native build must not fetch from GitHub. Host CMake/Ninja do not supply Android toolchain. Official endpoint DNS failed; see verification/009/environment.log. No Android build was run. Existing no-native property disables release variant.

## Reproducible local Linux procedure
1. On a network-enabled free local host, install JDK 17 (recommended) from trusted vendor, official Android command-line tools from https://developer.android.com/studio#command-tools and set ANDROID_HOME/JAVA_HOME. Install Android SDK Platform 35, Build Tools 34.0.0 and platform-tools using official `sdkmanager`; owner reviews and accepts SDK licenses. For native mode additionally install NDK 26.3.11579264 and SDK CMake 3.22.1 and provision reviewed, licensed pinned llama.cpp sources locally. No GitHub access or automatic native download.
2. Run `python3 scripts/local/android-preflight.py --mode debug` (Python 3.11+). Exit 2 means prerequisites not met; 0 means only ready to attempt, not compiled. Native mode: `--mode native`.
3. Run `bash scripts/local/build-android.sh debug` (no native AI, debug only) or `bash scripts/local/build-android.sh native` (debug with native AI). Optional `--offline` is appropriate only with all dependencies pre-cached; Gradle wrapper still needs its own distribution. This executes assembleDebug, testDebugUnitTest, lintDebug; inspect exit and output. No signing or publication performed.
4. Install the actual debug APK with adb on a compatible device, check launch, permissions, offline and module flows. Native 16KB/JNI and release signing checks remain separate. Use existing `scripts/check-native-16k.sh`, `scripts/check-native-jni.sh` with real binaries and their documented usage.

Current environment checks: `integration/verification/009/android-debug-preflight.json`, `android-native-preflight.json`. Official compatibility: https://developer.android.com/build/releases/agp-8-7-0-release-notes. Android Studio/SDK are free local tools, but external infrastructure and availability not guaranteed. No unverified SDK or paid cloud selected.

## UNIFIED 010 — 2026-12-12
Repeat preflight: integration/verification/010/preflight-debug.json and preflight-native.json both report false; host JDK 21 and wrapper intact. No SDK/Gradle/NDK or native source provisioning, no APK. No Android compiler claims. Official installation procedure above remains applicable; no paid or GitHub source used.


## UNIFIED 011 — 2026-12-12
Repeat preflight debug/native exit 2; official endpoint DNS unavailable in environment.log. Host Java 21 / Kotlin 1.9 available; SDK 35, Gradle distribution/cache, NDK, emulator, pinned llama.cpp remain absent. No Android build, Lint or APK. Prior reproducible local procedure unchanged.


## UNIFIED 012 — 2026-12-12
Repeated read-only Android preflight: debug and native both exit 2; JDK 21 and Gradle wrapper present, Android SDK/NDK/Gradle distribution and local llama.cpp absent. No Gradle task or APK executed. Kotlin/JVM host checks only.


## UNIFIED 013 — 2026-12-12
Повторный preflight debug/native завершился кодом 2: SDK, Gradle distribution/cache, NDK и локальный llama.cpp отсутствуют. Логи preflight в integration/verification/013. Сборка APK не выполнялась.
