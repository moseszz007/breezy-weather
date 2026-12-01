# Breathe Weather widget

Виджет в эстетике Apple Weather / iOS 18 для форка Breathe Weather: погода + качество
воздуха (Breathe / AQI), влажность и «ощущение свежести».

## Файлы

| Файл | Назначение |
|------|------------|
| `app/src/main/kotlin/org/breezyweather/background/receiver/widget/WidgetBreatheProvider.kt` | `AppWidgetProvider` + Hilt. Читает кэш из БД и перерисовывает виджет. |
| `app/src/main/kotlin/org/breezyweather/remoteviews/presenters/BreatheWidgetIMP.kt` | Вся вёрстка RemoteViews, выбор размера, градиента, AQI, почасового и дневного рядов. |
| `app/src/main/kotlin/org/breezyweather/remoteviews/config/BreatheWidgetSettings.kt` | Хранилище настроек виджета (размер шрифта, жирность, стекло). |
| `app/src/main/kotlin/org/breezyweather/remoteviews/config/BreatheWidgetConfigActivity.kt` | Экран настройки (Compose) при добавлении виджета и по долгому нажатию → «Изменить». |
| `app/src/main/res/layout/widget_breathe_small.xml` | 2×2 |
| `app/src/main/res/layout/widget_breathe_medium.xml` | 4×2 |
| `app/src/main/res/layout/widget_breathe_large.xml` | 4×4 |
| `app/src/main/res/layout/widget_breathe_empty.xml` | Заглушка «добавьте город» (initialLayout) |
| `app/src/main/res/layout/widget_breathe_preview.xml` | Превью в пикере виджетов |
| `app/src/main/res/xml/widget_breathe.xml` | `appwidget-provider`: размеры, `updatePeriodMillis=30 мин`, preview |
| `app/src/main/res/drawable/widget_breathe_bg_*.xml` | 4 атмосферных градиента |
| `app/src/main/res/drawable/widget_breathe_panel.xml`, `widget_breathe_pill.xml`, `widget_breathe_dot.xml` | «Стеклянные» плашки, пилюля AQI, точка уровня воздуха |

Регистрация — `AndroidManifest.xml` (`WidgetBreatheProvider`), обновление после каждого
обновления погоды — `RefreshHelper.updateWidgetIfNecessary`.

## Дизайн-токены

- **Радиусы:** карточка 24dp, стеклянные панели 18dp, пилюля AQI 100dp (pill).
- **Отступы:** 14dp по краям (12dp по вертикали у 4×2), 8dp между блоками.
- **Плашки:** `#29FFFFFF` (16 % белого) + обводка `#1FFFFFFF`.
- **Типографика:** Roboto `sans-serif-thin` для температуры (46sp в 2×2, 30sp в 4×2,
  46sp в 4×4), `sans-serif-medium` для города/значений, `sans-serif` для подписей;
  `fontFeatureSettings="tnum"` у всех чисел; мягкая тень `#33000000` (radius 8) у крупных цифр.
- **Текст:** белый `#FFFFFF`, вторичный `#D9FFFFFF` (85 %), третичный `#B3FFFFFF` (70 %).

## Градиенты (выбираются автоматически)

| Условие | Градиент |
|---------|----------|
| Ясно днём | `#2B7DE9 → #63B3ED` |
| Ясно ночью | `#0F172A → #1E293B` |
| Облачно / дождь / снег / туман | `#334155 → #64748B` |
| Закат (за 90 мин до заката, если небо ясное) | `#1E3A8A → #D97706` |

Логика: `BreatheWidgetIMP.resolveBackground`.

## Размеры

Размер определяется по фактическим dp (`WidgetSizeUtils`, Android 12+ поддерживает
несколько RemoteViews на один виджет):

| Размер | Условие (dp) | Что видно |
|--------|--------------|-----------|
| Small | ширина < 220 | город + метка геолокации, температура, иконка, состояние, `H/L`, AQI-пилюля |
| Medium | ширина ≥ 220 | то же + почасовой ряд на 4 часа (скрывается при высоте < 146dp) |
| Large | ширина ≥ 340 и высота ≥ 220 | заголовок, 3 стеклянные карточки (Breathe / влажность / ощущается), почасовой ряд на 5 часов, 3 дня (при высоте ≥ 290dp) |

Пороги — константы в начале `BreatheWidgetIMP`.

## Поток данных

```
лаунчер / updatePeriodMillis (30 мин)
        ↓
WidgetBreatheProvider.onUpdate (Hilt, IO-корреляция)
        ↓ LocationRepository.getFirstLocation + WeatherRepository.getWeatherByLocationId
кэш в локальной БД (Room/SQLDelight)  ← сюда пишет обычный RefreshService/WorkManager
        ↓
BreatheWidgetIMP.getRemoteViews → RemoteViews по размеру
```

Сеть виджет не трогает: он только рендерит кэш. Свежесть данных обеспечивает штатный
`WeatherUpdateJob`, который после обновления вызывает `RefreshHelper`, а тот —
`BreatheWidgetIMP.updateWidgetView`. Поэтому отдельный `WorkManager`-воркер не нужен
(меньше будильников и расхода батареи).

## Настройки виджета

Экран настройки открывается при добавлении виджета и повторно — долгое нажатие на
виджет → «Изменить» (`BreatheWidgetConfigActivity`, `widgetFeatures=reconfigurable`):

- **Размер текста** — 80–140 % (крупная цифра, город, состояние, бейдж AQI).
- **Жирный шрифт** — более плотный шрифт вместо тонкого.
- **Матовое стекло** — вместо небесного градиента фоном становится **размытые обои**
  (реальный blur, как в iOS): `WallpaperGlass` снимает обои, уменьшает, размывает
  box-blur’ом, скругляет углы под размер тайла и тонирует.
- **Сила размытия** — 0–100 %, и **Плотность стекла** — 20–100 % (прозрачность слоя).

Настройки общие для всех экземпляров виджета и хранятся в SharedPreferences
(`breathe_widget_settings`).

Ограничение системы: AppWidget не может размыть то, что под ним, поэтому мы размываем
снимок обоев. На части прошивок Android 13+ чтение обоев запрещено — тогда виджет
автоматически откатывается на полупрозрачную матовую плёнку (градиент + блик + обводка).

## Матовое стекло в стандартных виджетах

Для классических виджетов (День, Неделя, День+Неделя, Часы+День, Тренды, Несколько
городов) добавлен вариант **«Матовое стекло»** в настройке «Цвет фона»: используется
тот же размытый снимок обоев (`applyCardBackground`), прозрачность регулируется
ползунком «Непрозрачность». В настройках каждого такого виджета появился ползунок
**«Сила размытия»** (0–100 %, общий для всех виджетов — меняется из любого экрана
настроек, превью обновляется сразу). С откатом на drawable `widget_card_glass`, если
обои недоступны.

Виджеты **Material You – Current/Forecast** и **Текст** собственного экрана настроек
не имеют (так устроено в приложении), поэтому стекло для них не включается.

## Как менять

- Палитра/градиенты — `res/drawable/widget_breathe_bg_*.xml`.
- Пороги размеров, количество часов/дней — константы в `BreatheWidgetIMP`.
- Тексты — `values/strings.xml` (`widget_breathe*`), переводы — `values-ru/strings.xml`.
- Название приложения форка — `app/src/res_fork/values/strings.xml` (`brand_name`).

## Сборка и релизы

Нужен Android SDK 37 и JDK 17+ (проект: `minSdk 24`, `compileSdk 37`).

Локально (debug, без подписи релизным ключом):

```powershell
.\gradlew.bat :app:assembleBasicDebug
```

Релизы собирает GitHub Actions (`.github/workflows/breathe-apk.yml`) на push в `main`:
`assembleBasicRelease` (R8 + shrinkResources) → подпись `apksigner` → публикация
`BreatheWeather-release.apk` в rolling-release `apk-latest`.

- Страница релиза: https://github.com/moseszz007/breezy-weather/releases/tag/apk-latest
- applicationId форка: `com.breatheweather` (без слова «breezy»), иначе приложение
  считает себя неофициальной сборкой Breezy Weather и показывает блокирующий диалог
  о лицензии (`BreezyWeather.isImpersonatingBreezyWeather`).
- Ключ подписи хранится в secrets репозитория: `BREATHE_KEYSTORE_BASE64`,
  `BREATHE_KEYSTORE_PASSWORD`, `BREATHE_KEY_ALIAS`, `BREATHE_KEY_PASSWORD`.
- Локальная копия ключа: `breathe-release.keystore` (вне репозитория), alias `breathe`.
  Без него нельзя выпустить обновление, которое установится поверх.
- Иконка: `app/src/res_fork` (adaptive + monochrome + PNG для API 24–25),
  пересоздать: `powershell -ExecutionPolicy Bypass -File tools\generate-breathe-icons.ps1`.

После установки: долгое нажатие на рабочем столе → Виджеты → **Breathe Weather**.
Перед добавлением виджета откройте приложение хотя бы раз, чтобы в кэше появилась погода.
