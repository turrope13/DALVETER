# Проверенные версии
JDK 17.0.21.1, Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21, KSP 2.0.21-1.0.28, Compose BOM 2024.12.01, Room 2.6.1, Robolectric 4.14.1. Полный каталог в APPLICATION/gradle/libs.versions.toml. SDK и кеши за пределами исходников.

TOOLCHAIN/track-jvm.sh использует компилятор Kotlin, поставляемый с Gradle 8.9, и Java 17. Для проверки кадров нужны Python 3.11+ и Pillow. Для переносимого индекса требуется SQLite с FTS5. Закрытые данные и секреты не требуются для проверки архива.
