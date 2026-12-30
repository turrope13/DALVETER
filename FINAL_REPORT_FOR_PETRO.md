# DALVETER · G005 · отчёт для Петро

База: `16d544cf9a345f54fbbcd2005b29aa06e7949f7b` (`codex/data-hub-base-16d544c`, V130).
Ветка: `grok/map-quality-g005`. main, PR 443 и PR 444 не изменялись. APK/AAB не собирался. Слияния нет.

## Что изменено в этом цикле
Вкладка «Карта» релизного контура `DALVETER_RELEASE_NEXT` открывает `V1FieldMapScreen`. Встроенный обзор Natural Earth был статичной картинкой: не было масштаба, сдвига, возврата кадра и честного сообщения, если точка вне кадра.

Добавлена локальная камера обзора, не географический зум и не навигация:
- масштаб 1…4, жест и кнопки «Крупнее» / «Мельче»;
- сдвиг жестом и кнопками «Запад» / «Восток»;
- «Весь обзор» возвращает кадр;
- край картинки не уходит в пустое поле;
- точка хозяйства проецируется в кадр, а не рисуется по сырой доле при увеличении;
- вне обзора Северной Евразии точка не рисуется и есть текст;
- если точка есть на обзоре, но ушла из кадра, это сказано отдельно;
- подпись «Офлайн-обзор · Natural Earth · не для навигации» сохранена;
- онлайн-слой по-прежнему только после «Подробная карта по интернету»;
- кадр хранится в `rememberSaveable`. Пересоздание Activity этим правилом Compose не проверено: `recreate()` роняет `setContent` теста. Это NOT RUN, не подтверждение восстановления после смерти процесса.

## Файлы
- `app/src/main/java/ru/dikora/app/ui/map/OverviewCamera.kt`
- `app/src/main/java/ru/dikora/app/ui/map/V1FieldMapScreen.kt`
- `app/src/test/java/ru/dikora/app/ui/map/OverviewCameraTest.kt`
- `app/src/test/java/ru/dikora/app/ui/V1FieldMapOverviewLayoutTest.kt`
- `app/src/test/java/ru/dikora/app/ui/V1FieldMapScreenTest.kt` — к старым кликам добавлен `performScrollTo`, проверки текста и сети не сняты
- `FINAL_REPORT_FOR_PETRO.md`, `TEST_RESULTS.json`, `SHA256SUMS`

## Источники и лицензии
- Natural Earth, общественное достояние, уже вшитый `dv_starter_basemap`. Новый файл карты не добавлялся.
- Mapsforge уже есть в проекте для импортированных карт. Эта правка его не вызывает и зависимость не меняет.
- MapLibre не добавлялся.
- Подробный слой остаётся явным OSM-запросом с прежней атрибуцией. Скрытой геолокации нет.

## Проверки
Команда, одна JVM, без упаковки APK:

```text
ANDROID_HOME=/opt/android-sdk ./gradlew --no-daemon --no-parallel --max-workers=1 \
  -Dorg.gradle.jvmargs="-Xmx1600m -XX:MaxMetaspaceSize=320m -XX:+UseG1GC -Dfile.encoding=UTF-8" \
  -Pkotlin.compiler.execution.strategy=in-process \
  -PdalveterNativeAi=false -PdalveterReleaseV1=true -PdalveterReleaseNext=true \
  -I gradle/verify-no-packaging.init.gradle -I gradle/arena-tests.init.gradle \
  :app:testDebugUnitTest \
  --tests ru.dikora.app.ui.map.OverviewCameraTest \
  --tests ru.dikora.app.ui.V1FieldMapOverviewLayoutTest \
  --tests ru.dikora.app.ui.V1FieldMapScreenTest
```

`BUILD SUCCESSFUL in 24s`. Сумма трёх XML: tests=12 failures=0 errors=0. Метки времени 2026-12-30T14:04:53 … 14:05:00.

- OverviewCameraTest 5/5, 0.007s
- V1FieldMapOverviewLayoutTest 4/4, 6.230s: день 600 dp, ночь 600 dp, 320 dp и `resources.configuration.fontScale=2`, точка вне обзора
- V1FieldMapScreenTest 3/3, 0.660s

`:app:lintDebug` отдельно, без arena-tests: `BUILD SUCCESSFUL in 11m 50s`, exit 0. `lint-results-debug.xml`: errors 0, warnings 56, information 32. Новых замечаний в файлах обзора нет.

## Аудит пути «Карта»
| Участок | Статус |
| --- | --- |
| Нижняя вкладка «Карта» → `V1FieldMapScreen` при `DALVETER_RELEASE_NEXT` | IMPLEMENTED, открытие обзора VERIFIED тестом |
| Масштаб, сдвиг, возврат кадра, без сети | VERIFIED, 12 тестов |
| Тёмная тема и 320 dp / 200% с `resources.configuration` | VERIFIED для кнопок обзора, высота ≥ 48 dp, без взаимного наложения |
| Восстановление кадра после смерти процесса | NOT RUN. Код `rememberSaveable` есть, прогон `recreate()` в этом правиле недействителен |
| Онлайн-тайлы только по явной кнопке | VERIFIED старым тестом, сеть не вызывается до клика |
| «Обзор мира» Natural Earth 1:110 млн | IMPLEMENTED, свёрнут до кнопки, этим циклом не менялся, отдельный прогон NOT RUN |
| Маршруты, GPX, точки, компас, барометр | IMPLEMENTED в существующих экранах, этим циклом NOT RUN |
| Каталог угодий: офис не равен границе | IMPLEMENTED, старый тест офиса VERIFIED, каталог не менялся |
| Legacy `StarterBasemapOverview` / `PlacesScreen` | IMPLEMENTED в старом контуре, не релизный путь при `RELEASE_NEXT`, NOT RUN |
| Скриншоты эмулятора, TalkBack, физический телефон, время открытия и память | NOT RUN |
| G005-03 маршруты и GPX, G005-04 каталог, G005-05 скорость | NOT STARTED |

## Интеграция
Черновик PR в `codex/data-hub-base-16d544c`, не в main. Брать только этот коммит. Не переносить PR 443/444. Не считать 12 тестов полным релизным прогоном.

## Блокеры
- Смерть процесса для кадра не подтверждена этим harness.
- Полевые маршруты и каталог угодий не проходили отдельный цикл: менять их вслепую на этой базе нельзя.
- Google Drive: папка `GROK-MAP-G005` создаётся копией отчёта, если выгрузка прошла; иначе источник — этот файл в ветке.
