toolchain=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
export JAVA_HOME="$toolchain/jdk-17"
export ANDROID_HOME="$toolchain/sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export ANDROID_USER_HOME="$toolchain/android-user"
export GRADLE_USER_HOME="$toolchain/gradle-home"
export PATH="$JAVA_HOME/bin:$toolchain/gradle-8.9/bin:$ANDROID_HOME/cmdline-tools/19.0/bin:$ANDROID_HOME/build-tools/35.0.0:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmake/3.22.1/bin:$ANDROID_HOME/emulator:$toolchain/kotlinc/bin:$PATH"
