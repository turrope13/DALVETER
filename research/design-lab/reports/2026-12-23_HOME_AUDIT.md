# Визуальный аудит HOME (ЭТАП006 §4, блок 1)

Дата: 2026-12-23. Метод: чтение Compose-кода (программный аудит; скриншоты до/после —
Visual Quality Engine, §5, PLANNED до ввода Paparazzi/Roborazzi-пайплайна).
Экран: `HomeScreen` = `app/src/main/java/ru/dikora/app/ui/screens/Screens.kt:196`
(оболочка `DikoraApp.kt:1701`, нижняя навигация `DikoraDesignSystem.kt:1242`).

## Найдено

### 1. Drawer-меню: плоский список без иерархии (ИСПРАВЛЕНО, блок 1)
- 11 пунктов вперемешку: инструменты, системные и навигация смешаны; «Настройки»
  оказывались между «Уведомлениями» и «Главная»; дублирование пунктов нижней навигации
  без визуального отделения.
- Решение: группировка «Навигация» / «Инструменты» / «Системное» с labelMedium-заголовками
  (Screens.kt, `drawDrawerGroup`). Все пункты сохранены — функциональность не удалена.
- Тест: `DalveterLaunchTest#homeMenuShowsGroupedNavigationToolsAndSystemSections`
  (порядок групп + закрытие меню + возврат таба).

### 2. Hero-карточка «Ближайшие поездки»: хардкод-градиент (ОТКРЫТО)
- `Screens.kt` (overview): `Brush.verticalGradient(listOf(Color(0xB3102119), Color(0xEE102119)))`
  — литералы поверх картинки вне палитры/токенов (см. DARK контраст на тёмной теме).
- Следующий блок: вынести в `DikoraTokens`/`DikoraPalette` (семантика `scrimOnImage`).

### 3. Непоследовательные отступы (ОТКРЫТО, низкий приоритет)
- contentPadding 10.dp (основной список) vs 12.dp (overview); spacedBy 4/6/8/10;
  padding карточек 16/18/12. Частично оправдано иерархией, но матрицу отступов
  зафиксировать в design-lab (§3: токены/контейнеры).

### 4. Позитив (без изменений)
- `HomeShortcut`/`HomeQuickTile`: DikoraTokens.controlRadius, BorderStroke outlineVariant,
  min-height 48dp — соответствует дизайн-системе.
- Пустые состояния: текстовые заглушки («Нет сохранённых мест») — кандидат на
  `dv-state-views` из COMPONENT_CATALOG (единый empty/error/loading).
- Нижняя навигация: pill-выделение primaryContainer, 40x28, role=Tab — ОК.

## Проверка
- CI: блок запушен после рана-3; ожидаем 2160+1 тест / lint 0/33.
- Скриншоты до/после: НЕ ВЫДАВАТЬ за реальные Android-скриншоты (§5) — Robolectric capture
  помечается «JVM rendering only» (шапка DalveterLaunchTest).
