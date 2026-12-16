# DALVETER: облачный Android toolchain для Linux x86_64

Репозиторий хранит только скрипты, версии и контрольные суммы. Дистрибутивы SDK, JDK, Gradle и Android Emulator в Git не попадают. Не нужны root, платные вычисления, Android Studio, Work или Codex.

1. Скопировать скрипты этого каталога в отдельный записываемый каталог **вне Git-репозитория**, чтобы не добавить в коммит крупные дистрибутивы и кэш.
2. `bash install.sh`: JDK 17, Gradle 8.9, Android Platform 35, Build Tools 35.0.0, Platform Tools, Command-line Tools 19.0, NDK r26d, CMake 3.22.1 с Ninja.
3. `bash install-extra.sh`: Build Tools 34.0.0 и бинарник эмулятора. Установка эмулятора не включает системный образ; сначала проверьте ускорение командой `emulator -accel-check`.
4. `source env.sh`, затем `bash compile-no-package.sh /path/to/checkout`. Скрипт сначала проверяет список Gradle-задач и отказывается выполнять сборку пакета, подпись и установку. Для локальной реализации Gradle получает прокси JVM из стандартной переменной среды, если конфигурация не содержит имя пользователя или пароль.
5. Запись результатов и исходников остаётся в GitHub. При изменении версии сверять её с Gradle wrapper и Android конфигурацией приложения. Не публиковать APK и не добавлять ключи в рабочее дерево.

В этой среде бинарник эмулятора работает, но KVM отсутствует. Для финального Android-тестирования нужен поддерживаемый раннер с ускорением или устройство. [Документация KVM](https://developer.android.com/studio/run/emulator-acceleration) · [реализация Android Emulator Runner](https://github.com/ReactiveCircus/android-emulator-runner). Проект уже содержит отдельный эмуляторный workflow; до разрешения упаковки он не запускался для этого этапа.
