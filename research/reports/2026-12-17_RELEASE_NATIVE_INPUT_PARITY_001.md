# DALVETER — паритет нативных исходников кандидата #234

Новая проверка **только чтение и сравнение Git-объектов**. Сравнивались исходники #234 `7ae682455374eea96d821dfdee1c0e069393ba19`, #200 `c19d4c42a5fdfb05d25bcdb9bf0a9c492c21782c` и отдельно проверенный ARM64 harness `24595921f9bf5c0ac3d32fb5341bf6e8917088e7`. Ни один новый нативный компилятор, APK/AAB, тест устройства, ключ, модель или сетевой запуск приложения не использовался.

| Совпадающий исходный вход | Git blob SHA во всех трёх деревьях |
|---|---|
| `app/src/main/cpp/llama_jni.cpp` | `4f2be1f511bbfe79678b6f51e3f3535c37db5fa4` |
| `app/src/main/cpp/CMakeLists.txt` | `c6fdee087a6128e090fcd2b240c6197a18644e88` |
| `app/src/main/cpp/inference_policy.h` | `86468a52c569b14d6c73046ca15cca7da39a4f3c` |
| `app/src/test/cpp/inference_policy_test.cpp` | `de176cc5d7eac0ab18adc6a2899f22ed06d67d93` |
| `app/build.gradle.kts` | `611af40f5e58ee1e1797a373ea60d32b94916917` |
| `build.gradle.kts` | `0ae4042672f91731280c23922f15ad2094af48d0` |
| `settings.gradle.kts` | `dd3942a77b1eb66b533f36727e8afeb1c79777b5` |
| `gradle.properties` | `f90a875143575e30a940d87fcbf986b9c56c7026` |
| `gradle/libs.versions.toml` | `033a323343f3b7e6b56c0b1fe7e60fc7e5dabd07` |
| `gradle/wrapper/gradle-wrapper.jar` | `2c3521197d7c4586c843d1d3e9090525f1898cde` |
| `gradle/wrapper/gradle-wrapper.properties` | `7179de4de65b7e498ed8a437905bccaa69c99d35` |
| `gradlew` | `d95bf6131dc41079a1665889f84d4cfec92a2bc1` |
| `scripts/ci/provision-llama-source.sh` | `7710900afb02d797dda27000707fb7c597cf509a` |
| `scripts/ci/test-native-verification.sh` | `dbabcc002352a21d70a35fd5f584d9d36d4aa4c2` |
| `scripts/check-native-jni.sh` | `e46f45870494c2f48fa441430b8869e78182f7fd` |
| `scripts/check-native-16k.sh` | `82b5e1baf733a7168e24b49ddd458d3f1e2d45e5` |
| `app/src/main/assets/licenses/llama-cpp-b4445-mit.txt` | `acb96ce78e0486e9dc7602cdcdd2f491c34f335a` |

ARM64 по умолчанию, x86_64 только по явному параметру, NDK 26.3.11579264, CMake 3.22.1, C++17, статические рантаймы, максимальный размер страницы 16384 в linker flags. Код CMake не скачивает модели, исходник llama.cpp закреплён на b4445 `c07d437bbd417f42b122e767ad42b3298767dca0`, upstream tree `7c5456dd885cd2a53d71400869c9c0de6423d24a`. YAML отдельного harness различается допуском ветки; побайтовое совпадение относится к перечисленным входам, а не всему дереву/приложению.

## Какими данными подкреплён вывод

- [#200 detached native verification 49978572304/job154053881758](https://github.com/turrope13/DALVETER/actions/runs/49978572304/job/154053881758): ранее действительно выполнены ARM64 debug assembly, извлечение и проверка одного реального ARM64 JNI ELF и проверки 16 КиБ, плюс host policy regressions. Сверены точный harness SHA, pinned upstream и итог успешных шагов. Артефактов 0. Тот старый временный debug-прогон не повторяли и APK не получали.
- [#180 detached ARM64 49960427205](https://github.com/turrope13/DALVETER/actions/runs/49960427205) — более раннее подтверждение отдельного дерева; [#171 syntax 49955134894](https://github.com/turrope13/DALVETER/actions/runs/49955134894) — host C++17 syntax, а не запуск JNI/модели. Новейшая точная привязка для этой проверки — #200.
- [#215 Mapsforge SAF 49989594095](https://github.com/turrope13/DALVETER/actions/runs/49989594095) запускался с `dalveterNativeAi=false`. Успешный офлайн-перезапуск карты не доказывает ABI/JNI или inference.
- Единственный bridge-adjacent производственный diff #200→#234 в `AiProviderArchitecture.kt`: три строки #204 после token callback проверяют отмену; `external`-декларации и JNI signatures не менялись. [Отдельная JVM-проверка #204](https://github.com/turrope13/DALVETER/actions/runs/49978859415/job/154054821818) подтверждает отмену на синтетике, не реальную модель.

**Итог:** отдельный повтор компиляции на этих неизменных native-входах не дал бы новой доказательной базы. Нативное связывание точного итогового #234 APK/AAB, проверка установленного подписанного выпуска, выполнение inference и 16 КБ на физическом ARM64 — **NOT_RUN**. Нельзя переносить debug-результат на подписанный выпуск, общую сборку или устройство без отдельной разрешённой проверки. Только документация, без изменения приложения, workflow, #234 или main.
