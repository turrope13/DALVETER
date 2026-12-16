# DALVETER — локальные уведомления для Mapsforge и AndroidSVG

Точная основа #85: `43537e829218d8add219c378d0c9d979bb6b9558`. Не менялись зависимости, исходные компоненты, карты, фотоданные, `main`, #85 или настройки. В source set добавлены тексты и новые entries локального диалога; прежние 11 файлов лицензий сохранены.

## Доказательство участия зависимостей

[Исходный CI 49922508451](https://github.com/turrope13/DALVETER/actions/runs/49922508451/job/153864581837) явно checkout-ит этот SHA и разрешает **только** `debugRuntimeClasspath`. Dry-run показывает один диагностический task. Выбраны 103 внешних компонента всего; ниже все 6 затронутых непосредственных runtime модулей (AndroidSVG также зависимость mapsforge-map-android). Никаких APK/AAB, устройства или release graph. Для 6 JAR нет именных LICENSE/NOTICE/COPYING/COPYRIGHT/AL2.0/LGPL2.1 записей в проверенных архивах. Это не вывод о всем APK и не юридическое заключение.

| runtime координата | байты | SHA-256 JAR | классы/ресурс |
|---|---:|---|---|
| `com.caverock:androidsvg:1.4` | 218582 | `729c67ef475f19f112d01e4fc8e55b1f23841912f8e5090db27992801a04f79d` | 134; SVG.class |
| `org.mapsforge:mapsforge-core:0.25.0` | 76046 | `72d7782b1d1ccb534060c8be3aee03c2c192f85f78c68e143c056e2b4cb7e383` | 56 |
| `org.mapsforge:mapsforge-map-android:0.25.0` | 95141 | `d929fcae12aa8400de6cb72b9cc960d513e38a8a4d6cd643ea8b5c53bb777802` | 50 |
| `org.mapsforge:mapsforge-map-reader:0.25.0` | 33960 | `f821f519f07e0dcbe46fec01ca4d54ea20749b0b1fd0d806084f3ee017543dd9` | 16 |
| `org.mapsforge:mapsforge-map:0.25.0` | 387360 | `a070a7beaa5e1b32424f4adc1604e74b7aa7949794cd22e6b8cf2bbc13180714` | 235 |
| `org.mapsforge:mapsforge-themes:0.25.0` | 220052 | `7385993826463765ec4bd35d00f41a8e55587f1424582dec60be72a8c84dcbba` | 1; DEFAULT XML |

## Что публикуется в локальном интерфейсе приложения

- Mapsforge 0.25.0 release [4f81014…](https://github.com/mapsforge/mapsforge/tree/4f81014aa238797c5c0999234da1b462bcf75b7c): точные COPYING и COPYING.LESSER (Git blobs `94a9ed024d3859793618152ea559a168bbcbb5e2`, `65c5ca88a67c30becee01c5a8816d964b03862f9`). Версионное пояснение ссылается на [upstream оговорку LGPL §4(d/e)](https://github.com/mapsforge/mapsforge/blob/4f81014aa238797c5c0999234da1b462bcf75b7c/README.md#license) и на исходники theme; права на геоданные и отдельные тематические ресурсы не объявляются проверенными.
- AndroidSVG 1.4 release [9490d751…](https://github.com/BigBadaboom/androidsvg/tree/9490d751d91033051efc6a4a9835ceff6082e9ff): точный Apache LICENSE (Git blob `2f6599bc6145a483121ce9d8f27731785dbd1ddd`). Авторская строка Paul LeBeau, Cave Rock Software Ltd. взята из [того же исходного релиза](https://github.com/BigBadaboom/androidsvg/blob/9490d751d91033051efc6a4a9835ceff6082e9ff/androidsvg/src/main/java/com/caverock/androidsvg/SVG.java#L1-L14). Название локального индекса не является утверждением, что upstream поставлял NOTICE.
- В «Профиль → Лицензии и авторство» существующий allowlist получает четыре записи, не затрагивая первоначальные строки, разбор диалога, хэш фотографий или формат данных. Историю и связь с общим инвентарём см. также в [docs draft #87](https://github.com/turrope13/DALVETER/pull/87).

## Проверка

- [RED](https://github.com/turrope13/DALVETER/actions/runs/49922967442/job/153866225428) точный `523f89f5f85229c50cadfbe4589939a17f482428`: Android/source и unit Kotlin скомпилировались, граф и отсутствие APK/AAB проверены. Два теста упали ожидаемо: отсутствуют Mapsforge GPL asset и общий map notice index.
- [GREEN](https://github.com/turrope13/DALVETER/actions/runs/49923864152/job/153869379356) точный `86034d146192f90787850093219b24679538e336`: 2/2 PASS, 0 FAIL/ERROR/SKIP; `:app:compileDebugKotlin` и unit test Kotlin compiled; dry-run/no-APK checks PASS. У трёх официальных лицензий ожидаемые байты, все 11 прежних notices доступны, идентичности обоих релизов отделены. Отдельная Git-проверка списка диалога: 15 ключей соответствуют 15 assets, первые 11 старых ключей в том же порядке. В финальном commit удалены только два временных workflow и записано это доказательство; app/test blobs совпадают.
- Реально установленный APK, UI-прогон на устройстве, release classpath, весь dependency/notice граф и RuStore не проверялись.
