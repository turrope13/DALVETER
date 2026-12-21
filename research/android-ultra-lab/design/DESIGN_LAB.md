# UI/UX Design Lab без Figma (цикл 2026-12-21)

Figma запрещена условием задачи → весь дизайн-контур строится на
Jetpack Compose + Material Design 3 + автоматических проверках.

## Доступно уже сейчас (наработки проекта, используются)

- Compose BOM 2024.12.01, Material 3, тема проекта
  (`ui/theme/DikoraLayoutPolicy`, `DikoraContainerPolicy`, `DikoraGridPolicy`).
- Design-токены: `integration/design_tokens.json`.
- Compose Preview + ui-tooling в зависимостях; Compose UI-тесты
  (`ui-test-junit4`, `ui-test-manifest`) в testImplementation — выполняются
  в CI как часть unit-тестов.

## План лаборатории (следующие циклы)

| Компонент | Инструмент | Статус |
|-----------|-----------|--------|
| Screenshot-тесты | Paparazzi (JVM, без устройства) или Roborazzi | 📋 Maven-зависимости → ставить в CI |
| Visual regression | сравнение PNG с допуском (пиксель/SSIM) в CI | 📋 |
| Генерация превью экранов | Compose Preview → screenshot задача | 📋 |
| Контрастность | WCAG-проверка токенов (скрипт по hex-палитре) | 📋 быстрый Python-скрипт в design/ |
| Шрифт до 200% | `fontScale=2.0` на эмуляторе CI | 📋 включить в emulator-джоб |
| Светлая/тёмная тема | параметры темы в Compose-тестах | 📋 |
| Сенсорные цели ≥48dp | линт+ютесты | 📋 |
| Доступность (contentDescription, TalkBack) | существующий цикл 079 проекта | ✅ есть checks |
| Библиотека компонентов | design/ в этом каталоге | 📋 после первого screenshot-теста |

## Правила

- Не копировать защищённые материалы; лицензии — в `licenses/`.
- Основа — официальные Material 3 рекомендации Google (открытые).
- Любое утверждение «интерфейс проверен» требует либо теста, либо
  запуска на эмуляторе/устройстве (правило проекта: UI-проверки на
  устройстве обязательны до READY_FOR_FINAL_APK).
