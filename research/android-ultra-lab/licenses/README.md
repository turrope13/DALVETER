# Реестр лицензий компонентов лаборатории (цикл 2026-12-21)

| Компонент | Лицензия | Источник |
|-----------|----------|----------|
| Temurin JDK 17 (в составе jdk4py) | GPL-2.0 WITH Classpath-exception-2.0 | PyPI jdk4py==17.0.9.2 |
| Kotlin compiler 2.0.21 | Apache-2.0 | npm kotlin-compiler@2.0.21 (JetBrains) |
| ripgrep | MIT | npm ripgrep@0.3.1 (WASM) |
| Pillow | MIT-CMU | PyPI |
| NumPy | BSD-3-Clause | PyPI |
| geographiclib | MIT | PyPI |
| PyYAML | MIT | PyPI |
| androguard | Apache-2.0 | PyPI |
| Semgrep engine | LGPL-2.1 (правила — свои лицензии registry) | PyPI |
| gitleaks | MIT | GitHub Releases (в CI) |
| Gradle 8.9 | Apache-2.0 | services.gradle.org (в CI) |
| Android SDK/NDK/CMake | Android Software Development Kit License | dl.google.com (в CI) |
| llama.cpp @ c07d437b (b4445) | MIT | github.com/ggml-org/llama.cpp (в CI, не коммитится) |
| Robolectric 4.14.1, JUnit 4.13.2, androidx.* | Apache-2.0 | Maven (в CI) |
| Скрипты лаборатории | как у проекта (LICENSE отсутствует в репо — см. LICENSES_REPORT.md) | research/android-ultra-lab/ |

Правила:
- Секреты/ключи в реестр не включаются.
- Зависимости приложения — в `LICENSES_REPORT.md` проекта и SBOM (CycloneDX)
  в CI-отчётах; отдельная сертификация лицензий — задача владельца
  (MAP_DATA_LICENSING и пр. — см. LICENSES_REPORT.md).
- Защищённые материалы не копировались.
