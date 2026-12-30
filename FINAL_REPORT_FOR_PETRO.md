# DALVETER • Качество справочника и оформления

База V129 R2 — 3e323f83569e18f668f9c72a3d86981629e66815. [Ветка](https://github.com/turrope13/DALVETER/tree/codex/reference-appearance-quality) и [черновик PR #445](https://github.com/turrope13/DALVETER/pull/445) изолированы от main и PR #442. Слияние не выполнялось.

## Причины и контроль

[Исходные прогоны](research/design-lab/reports/reference-appearance/BASELINE.md) на неизменённом коде провалили 6/6 и в NEXT, и в полной оболочке. Причины выявлялись последовательно.

- Оба SwissAppearanceGridStabilityRootUiTest и оба SwissR59Knowledge*RootUiTest ожидали панель полной оболочки, но диспетчер NEXT сразу открывает ReleaseV102App. В DikoraApp.kt выделена реальная функция DikoraFullApp. Четыре теста используют её со всеми проверками журнала, разрешений, переходов и возврата. Это проверки полной оболочки внутри варианта V1+NEXT. Реальные маршруты NEXT проверяются отдельно.
- Оформление 390 dp и 320 dp. У карточки отступ 4 dp, фото высотой 64 dp, зазор 4 dp и полоса от y=72. Прежняя проверка брала всю ширину от y=0 и y=67–69, цвет hairline вместо cardContour. После исправления координат первый прогон нового дизайна дал 0/36 для «Тайги» при 390 dp. Кэш уже содержал bitmap, а панель была пустой. Теперь тест ждёт отрисовки, затем независимо сверяет цвета. В обоих размерах все 16 миниатюр дали по 36/36 совпадений, сдвиг подписей и высоты 0 dp при допуске 1 dp.
- Фильтры и склонение. Обе проверки ожидали ревизию 59 вместо 61. Контроль без нового дизайна после коррекции ревизии и геометрии дал 4/6 за 156,946 с. У плотвы уже три фото, single() падал. Теперь проверяются три разных пути, исходный SHA обложки, лицензия и автор. Сохранены проверки 71, 27 и 1 результата и цветов выбранного фильтра.
- Обе проверки KnowledgeDomainFilterTextInkUiTest (Swiss и legacy) останавливались до проверки контраста на точном ожидании ревизии 59. Обновлено до 61, сравнение цветов сохранено.

## Изменения

ReleaseV104Visuals.kt, ReleaseV109NatureLibrary.kt и ReleaseV1Shell.kt используют общую строку ReferenceSpeciesRow с фото 80×60 dp и переносом названия. KnowledgeCollectionsAndReader.kt сохраняет формат 4:3, показывает полное фото в режиме Fit, поддерживает свайп, масштабирование, сброс, кнопки переходов и атрибуцию выбранного изображения. AppearanceScreen.kt выравнивает высоту карточек в ряду, сохраняет толщину шрифта при выборе. При 320 dp и 200% помещаются две колонки вместо одной. Изображения и сведения каталога не изменялись. Проверено 633 контрольных суммы, 21 набор по три и 570 одиночных фото. Дополнительные кадры не подбирались автоматически.

Context Mode 2.2.25, локальный MCP. ctx_index обработал 87 785 байт AppearanceScreen.kt и 56 фрагментов, ответ ctx_search занял 1 561 байт, замер 195 мс, сетевых вызовов 0. Это объём данных, не оценка токенов.

## Воспроизведение

JDK 21, Android SDK 35, Gradle 8.9, Robolectric SDK 34, native graphics, один процесс тестового класса за раз. Из корня репозитория выполнялись эквивалентные команды с GRADLE_BIN для установленного Gradle и REFERENCE_CAPTURES для PNG. Профиль next включает V1 и NEXT, отключает native AI и использует gradle/verify-no-packaging.init.gradle.

```bash
export PROFILE=next REFERENCE_CAPTURES="$PWD/app/build/reference-captures"
for check in six visual related lint; do
  flock /tmp/dalveter-heavy.lock bash scripts/quality/reference-check.sh "$check"
done
```

## Итоги

- PASS six 6/6 за 325,166 с, лог 38 150 байт, без пропусков. Первая попытка 5/6 описана выше.
- PASS visual 5/5 за 30,885 с, лог 2 991 байт. Первый прогон 1/5 выявил два совпадения «Тайга» и переполнение при округлении ширины текста. Проверка теперь привязана к родительской карточке, название и категория занимают ширину колонки. Сохранена проверка hasVisualOverflow.
- PASS related 57/57 за 98,030 с, лог 5595 байт. Первый прогон до последней правки ширины дал 56/57, ReleaseV102SpeciesPhotoUiTest сообщил performMeasureAndLayout called during measure layout. При повторе не воспроизвелось, причина не доказана.
- PASS lintDebug за 459,254 с, 0 ошибок, 56 предупреждений, лог 1 841 байт. В AppearanceScreen.kt:209 остаётся предупреждение о порядке параметров. Настройки Lint не изменялись.
- NOT RUN физическое устройство, TalkBack с озвучиванием, ручное мультитач-тестирование, полный набор всех модулей, выпуск APK/AAB. Проверены семантика Compose, кнопки зума и сброса, свайп в панели и в диалоге, сохранение третьей фотографии и открытых сведений после перехода в альбомную ориентацию 844×320 и пересоздания Activity. Для темы проверено чтение подтверждённой «Тайги» из хранилища, перезапуск процесса не моделировался.

## Изображения

Снимки сделаны через декор окна и Canvas в Robolectric с нативной графикой Android 34, mdpi. Настройка 200% установлена в системной конфигурации Robolectric через @Config, проверены Configuration и результат разметки текста. Данные гостя синтетические. На светлом снимке NEXT 320 некоторые значки нижней навигации ещё не отрисованы. Снимки фиксируют состояние прокрутки, полный экран не склеивался.

| Экран | 320 dp | 390 dp |
|---|---|---|
| Полная оболочка до изменений, 200% / 100% | [до](research/design-lab/reports/reference-appearance/before/grid-large.png) | [до](research/design-lab/reports/reference-appearance/before/grid-normal.png) |
| Полная оболочка после, 200% / 100% | [после](research/design-lab/reports/reference-appearance/after/grid-large.png) | [после](research/design-lab/reports/reference-appearance/after/grid-normal.png) |
| NEXT, 200% | [светлая](research/design-lab/reports/reference-appearance/after/themes-320.png) | [тёмная](research/design-lab/reports/reference-appearance/after/themes-390.png) |
| Отдельные строки Compose, 200% | [светлая](research/design-lab/reports/reference-appearance/after/species-320.png) | [тёмная](research/design-lab/reports/reference-appearance/after/species-390.png) |
| Галерея Compose, 200% | [окунь, фото 2](research/design-lab/reports/reference-appearance/after/perch-320.png) | нет |

Фото на снимках отображены в масштабе интерфейса, превью кадрированы. Авторство и лицензии исходных файлов приведены ниже.

- [ChvFaberCastell](https://commons.wikimedia.org/?curid=50923089) · [CC-BY-SA-4.0](https://creativecommons.org/licenses/by-sa/4.0)

- [Bouke ten Cate](https://commons.wikimedia.org/?curid=167488484) · [CC-BY-4.0](https://creativecommons.org/licenses/by/4.0)

- [Mickaël Delcey (Silverkey)](https://commons.wikimedia.org/wiki/File:Skuleskogen_pine.jpg) · [CC-BY-SA-3.0](https://creativecommons.org/licenses/by-sa/3.0)

- [Holger Krisp](https://commons.wikimedia.org/?curid=75251851) · [CC-BY-3.0](https://creativecommons.org/licenses/by/3.0)

- [Esquilo](https://commons.wikimedia.org/?curid=22545335) · [CC-BY-SA-3.0](https://creativecommons.org/licenses/by-sa/3.0)

## Выборочная интеграция

Проверенный SHA кода и тестов — 107e4d9a591205c950fc9ac9f5b667e491b34805. Следующий коммит добавляет только отчёт, [результаты по методам](research/design-lab/reports/reference-appearance/results.tsv) и снимки. Актуальный SHA документации указан в PR.

На отдельной ветке от указанной базы перенесите 00c161e (скрипты), 6a32110 (контракты полной оболочки и каталога), f4f9182 (интерфейс), 0aa76ef (новые проверки), 107e4d9 (финальные исправления) в таком порядке. При переносе только дизайна возьмите f4f9182 и изменение ReleaseV104Visuals.kt из 107e4d9 вместе. Перед интеграцией на другой базе проверьте актуальную ревизию, состав галереи и маршрутизацию, повторите четыре команды. Приоритеты — воспроизведение нестабильного измерения Compose, проверка TalkBack и масштабирования двумя пальцами на устройстве, дополнительное восстановление выбора темы после завершения процесса.
