# DALVETER · VISUAL CATALOG — единый визуальный индекс (ЭТАП008 §6)

Источник: ветка **`arena/ui-screenshots`** (постоянные ссылки raw.githubusercontent).
Каждый коммит CI-прогона публикует набор в `runs/<sha>/`. Синтетические данные, без PII/реальных координат.

Базовый URL: `https://raw.githubusercontent.com/turrope13/DALVETER/arena/ui-screenshots/runs/<SHA>/<файл>`

## 1. Опубликованные прогоны

| SHA | Дата (UTC) | Изменения, попавшие в кадр |
|---|---|---|
| `353432c940502f03d4a4b6b6eb12a4742565c6b5` | 2026-12-23 | Эталон ЭТАП007: dv-motion entrance в Home hero |
| `fd13af2ec613e3291b331add35824f01e6e69729` | 2026-12-23 | security-workflow (внешний вид без изменений) |
| `01e67604fd9576c405224d537a87f22d27c31e72` | 2026-12-23 | **dv-bottom-sheet** (Places), **dv-quick-actions** (Home, «Все инструменты») |
| `9b3b72e9b4f5a3051cf6531c4e23d71f38ac6945` | 2026-12-23 | **dv-swipe-commit** (Places), Journal state views — **текущий** |

## 2. Экраны (файлы в каждом runs/)

| Экран | Файл | Конфигурация |
|---|---|---|
| Welcome | `welcome.png` | light, 100% шрифт, стандартный экран |
| Home | `home.png` | light, свёрнутый каталог инструментов |
| Home (ночь) | `home-night.png` | dark |
| Profile | `profile.png` | light |
| Profile (ночь) | `profile-night.png` | dark |
| Planner (compact) | `planner-compact.png` | light, компактный layout |

Пример ссылки (текущий прогон):
`https://raw.githubusercontent.com/turrope13/DALVETER/arena/ui-screenshots/runs/9b3b72e9b4f5a3051cf6531c4e23d71f38ac6945/home.png`

## 3. Сравнения BEFORE / CURRENT (по прогонам)

| Элемент | BEFORE | CURRENT | Что изменилось |
|---|---|---|---|
| Home hero | `runs/353432c94…/home.png` | `runs/9b3b72e9b…/home.png` | staggered entrance (dv-motion), quick-actions grid → DikoraQuickActionsRow (под «Все инструменты») |
| Places — детали места | AlertDialog (скриншота нет — экран не в capture-наборе) | sheet (скриншота нет) | **требуется расширение capture-набора**: PlacesScreen до/после |

> Ограничение: текущий capture-набор (DalveterLaunchTest + JournalVisualMatrixTest) покрывает 6 конфигураций.
> Модернизации Places/Journal видны в коде и тестах, но требуют добавления кадров в capture (следующий шаг §6).

## 4. Целевая матрица (§6) — план расширения

На каждый существенный экран: light/dark × шрифт 100/150/200% × мал./сред./больш. экран × состояния (пусто/загрузка/ошибка/офлайн/reduced-motion).

Статус по экранам:

| Экран | light/dark | Шрифты | Состояния | Скриншоты |
|---|---|---|---|---|
| Home | ✓/✓ | 100% | — | ✓ (capture) |
| Welcome | ✓ | 100% | — | ✓ |
| Profile | ✓/✓ | 100% | — | ✓ |
| Planner compact | ✓ | 100% | — | ✓ |
| Places (детали) | ✗ | ✗ | ✗ | ✗ (нужен capture) |
| Journal (аналитика) | ✗ | ✗ | loading/error есть в коде | ✗ |

## 5. HTML-галерея

Статическая галерея `research/design-lab/galerie.html` (группировка по модулям/SHA/состояниям) — генерируется из этого каталога; публикация GitHub Pages — при необходимости и наличии бесплатного тарифа (не активировалась, чтобы не менять настройки репозитория без разрешения).
