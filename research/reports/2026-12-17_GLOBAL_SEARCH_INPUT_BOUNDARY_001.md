# DALVETER — глобальный локальный поиск не использует обрезанный запрос

17.12.2026, 21:11 МСК. Изолированная ветка `validation/dot-global-search-input-boundary-20261217`, база №040 `74a21cd2f9b69116037624ca40bd641025a281d0`.

Ранее оба пути ввода глобального запроса молча сохраняли первые 256 кодовых единиц UTF-16. Вставка более длинного текста могла дать совпадения для другого запроса. Сохраняем ограниченный максимум 257, чтобы распознать превышение. Экран до подготовки запроса явно показывает «Запрос слишком длинный» с лимитом, отмечает поле и не вызывает поиск и повтор. Пробельный префикс не скрывает факт превышения. Обычные запросы и ровно 256 кодовых единиц принимаются как раньше. Сеть, индекс, ранжирование, данные, контент, SDK и зависимости не менялись.

- Продукт: `app/src/main/java/ru/dikora/app/data/search/GlobalSearchRanking.kt`, `app/src/main/java/ru/dikora/app/DikoraApp.kt` (два присваивания и import), `app/src/main/java/ru/dikora/app/ui/screens/GlobalSearchScreen.kt`. Регрессия: `app/src/test/java/ru/dikora/app/data/search/GlobalSearchInputBoundaryTest.kt`.
- RED `0f6e3d46f4d30fbb4f5fd5de963c7d88e40d8884` [50120664614](https://github.com/turrope13/DALVETER/actions/runs/50120664614): 1 PASS, 2 ожидаемых FAIL на потерянном состоянии превышения при длинной вставке и большом пробельном префиксе.
- GREEN `eac09d2f97f8be2e17db329cca02b4990ac2bcad` [50121989658](https://github.com/turrope13/DALVETER/actions/runs/50121989658): 3/3 JVM PASS, 0 FAIL/SKIP, Kotlin/Compose compile, граф/вывод без APK/AAB PASS. Текст, фокус, действия на физическом Android/TalkBack и общий CI нового кандидата NOT_RUN.
- Откат: revert точечных продуктовых коммитов, миграции нет. Для интеграции переносить перечисленный код и тест, без веточного CI, и прогнать точный результирующий SHA.
