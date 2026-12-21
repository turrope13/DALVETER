# DALVETER · Сборка ARM64 JNI на a83f1c7

21 декабря 2026, около 14:54 МСК. Облачный Linux x86_64, изолированный чистый рабочий каталог, одна тяжёлая Gradle-задача.

- Приложение: `a83f1c7d453669c8daa84d73c934d10acbaf39b3`, дерево `cb17692e932af307e00287298502c154c1475572`.
- llama.cpp: `c07d437bbd417f42b122e767ad42b3298767dca0` (b4445), дерево `7c5456dd885cd2a53d71400869c9c0de6423d24a`.
- JDK 17, Gradle 8.9, AGP 8.7.3, SDK 35, NDK 26.3.11579264, CMake 3.22.1, Ninja 1.10.2. Происхождение и хеши входов: [отчёт инструментария](2026-12-21_PETRO_NATIVE_TOOLCHAIN.md).
- Сначала граф с `--dry-run`: только ARM64, нет пакетирования. Затем фактический `:app:externalNativeBuildDebug` с `--offline --no-daemon --no-build-cache --no-configuration-cache --no-parallel --max-workers=1 -Pandroid.builder.sdkDownload=false -PdalveterNativeAi=true -PdalveterNativeAbi=arm64-v8a -I gradle/verify-no-packaging.init.gradle`. Код Gradle 0, 38 секунд. Выполнены `:app:configureCMakeDebug[arm64-v8a]`, `:app:buildCMakeDebug[arm64-v8a]` и агрегирующая задача.
- Fresh `libdikora_llama_jni.so`: 1 ELF ARM64, SHA-256 `8fa45d6763c14b9c8ee6c83edfd3ba8bda3fb88349db1fba2cbe7e377351fbe3`. Проверка проекта (`scripts/check-native-jni.sh`): 1 библиотека принята, `RELRO_PASS=1`, `RELRO_ABSENT=0`; это проверка ELF, не ядра Android 16 KiB.
- Независимая сверка всех app intermediates: две копии одного ELF (CMake и CXX), по 24 000 608 байт, обе побайтно совпали с хешем выше, ELF64 AArch64 ET_DYN, 11/11 требуемых определённых JNI-символов, RELRO PASS в каждой. Сам помощник проверял только CXX; это не подтверждает хеш будущей библиотеки в APK после strip.
- SHA-256 приватных журналов: граф `271ee700f750c39b5b2723160c6fb14fd647cbac7792db968d40338041d56cdf`, компиляция `c4acdbe10b9e1df2a189b7e8553669b509bf6ff8631986c55c505f96b2082d5f`, проверка ELF `c70658df9af146296789bc548a4023d8003decff4575b00a43b9d86d8ffe7758`. Сырые журналы и бинарники не публиковались.
- **PASS: компиляция ARM64 JNI и статический ELF-контроль. NOT RUN:** упаковка нативного APK, запуск на Android, загрузка весов и качество/скорость Qwen. Режим Gradle offline не является независимым свидетельством изоляции сети ОС. Результат не относится к ранее собранному отдельному тестовому APK без нативного ИИ.

Дальше: безопасный чистый Android-гость, отдельная подтверждённая упаковка/установка нативной версии и проверка целостности весов, первого токена и русского ответа без интернета. Пункты ТЗ этим результатом целиком не закрыты.
