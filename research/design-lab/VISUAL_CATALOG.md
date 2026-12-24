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
| `9b3b72e9b4f5a3051cf6531c4e23d71f38ac6945` | 2026-12-23 | **dv-swipe-commit** (Places), Journal state views |
| `c4d4211ebd5270ade0ae8ba6e0f1faeeb469cf42` | 2026-12-24 | ЭТАП017/018: measure-линейка, закрытый контур (площадь/периметр), TemperatureChart, WindIndicator (12 PNG) |
| `828a52a9d2c91fc3529048cf944d672306451ea6` | 2026-12-24 | ЭТАП018: import-прогресс каталога карт + **measure-состояния, hourly-chart, places-night** — **текущий** (15 PNG) |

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
`https://raw.githubusercontent.com/turrope13/DALVETER/arena/ui-screenshots/runs/c4d4211ebd5270ade0ae8ba6e0f1faeeb469cf42/home.png`

### Measure-снимки (ЭТАП018 §26) — статус

| Кадр | Файл (runs/828a52a9d…) | Статус |
|---|---|---|
| Карта до | `places.png` | ✓ опубликован |
| Fallback (starter overview) | `places-measure-unavailable.png` | ✓ опубликован — **честное состояние**: в JVM/Robolectric bundled-бейзмап недоступен (`MapBasemapAvailability.Available` = false → панель измерения не показывается) |
| Режим измерения | `places-measure-mode.png` | ⛔ требует среду с Available-картой (физическое устройство/emulator; Robolectric ≠ устройство, §26; новые APK без разрешения §42 — BLOCKED) |
| Несколько точек | `places-measure-points.png` | ⛔ то же |
| Weather hourly (chart+wind) | `weather-hourly.png` | ✓ опубликован |
| Places ночь | `places-night.png` | ✓ опубликован |

> Robolectric/JVM-рендер ≠ физическое устройство (§26). Измерительные кадры фиксируют честное состояние:
> если bundled-карта в тестовой среде недоступна — публикуется `places-measure-unavailable`, а не имитация.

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

---

## UPDATE (ЭТАП009 §13, 2026-12-23 ~20:10Z) — Visual Quality Engine V3

### Capture set expanded: 6 → 12 suites
New suites in `DalveterLaunchTest`: `places`, `journal`, `weather`, `gear`, `encyclopedia`, `settings` (besides welcome/home/home-night/profile/profile-night/planner-compact).

### Published runs (branch `arena/ui-screenshots`, permanent links)
| Run SHA | PNG | Notes |
|---|---|---|
| `668aa7c306bd8f26ffa3be05306d7b62999c7402` | **12** | **current baseline (K2 2188/0, lint 0/33)** |
| `ec5c57b50f916d09badf3f3e06b5c1833bb2af16` | 12 | first full-set publish |
| `917b6cee8ad5f1db03ba32e5af689ee6e2c1d83b` | 6 | pre-expansion |
| `9b3b72e9b4f5a3051cf6531c4e23d71f38ac6945` | 6 | ЭТАП008 baseline |
| `eb7422d9bbec505a4f135e3c57a87d37a0f565f1` | 6 | |
| `01e67604fd9576c405224d537a87f22d27c31e72` | 6 | |
| `353432c940502f03d4a4b6b6eb12a4742565c6b5` | 6 | |
| `fd13af2ec613e3291b331add35824f01e6e69729` | 6 | |

Raw pattern: `https://github.com/turrope13/DALVETER/raw/arena/ui-screenshots/runs/<full-sha>/<suite>.png`

### HTML gallery
`research/design-lab/GALLERY.html` — all runs × suites, lazy-loaded images, permanent raw links. Owner approval for GitHub Pages granted (2026-12-23); enabling requires owner's account (no API token in sandbox) — see §24 report.

### Layout matrix hardening (§4 font scales)
`DalveterLayoutMatrixTest` (320dp × 100/150/200%) drove §5 status-chip texts to fit: «Нет GPS-доступа» / «GPS готов» / «GPS выключен» / «Данные: ок» / «Замечаний: N». All scales green in `668aa7c30`.
