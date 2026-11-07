# Доработка визуала «СЕЙЧАС» и анимации погоды (device: POCO X6 Pro, HyperOS 3.0.9.0 / Android 16)

Дата: 2026-11-07. APK debug установлен (`:app:assembleDebug`). Код не коммитился, RC tag не создавался. `adb shell svc power stayon false` после теста (`stay_on_while_plugged_in=0`), font scale возвращён `1.0`.

## Артефакты
- `docs/review/design_system/hourly/hourly_now_large_review.png` — сегодня, крупная строка `СЕЙЧАС` (15:37 устройства, `1 / 11`, 14 выше текущего).
- `docs/review/design_system/hourly/hero_weather_animation_review.png` — главный hero-блок текущей погоды (сегодня).
- Локально `/tmp/hourly_now_font13.png`, `/tmp/hero_platinum.png`, `/tmp/hero_carbon.png` (font 1.3 / темы hero).
- `docs/review/design_system/hourly/hourly_weather_animation.mp4` — короткая запись экрана ~9 с (hero на экране погоды, затем открытие hourly с `СЕЙЧАС`; подтверждает движение hero/hourly icon; текст/карточка не двигаются, layout стабилен).

## Что увеличено (только `isNow == true`, hourly)
- Карточка выше: вертикальный padding `8→12 dp`, внешний `2→4 dp`, скругление `12→14 dp`, тень `6→8 dp` (ощущение строки ~+20% против обычной `vertical 10dp`).
- Иконка: `30 → 38 dp`.
- Время: `Ds.value` → `19.sp`, bold.
- Температура: `Ds.value` → `20.sp`, bold.
- `СЕЙЧАС / NOW`: `10.sp`, `SemiBold`, `letterSpacing 1.sp` (читаемая метка).
- Больше внутренних отступов: `horizontal 10→12 dp`; spacer `12→14 dp`; колонка времени `54→64 dp`.
- Остальные часы без изменений размеров.

## Автопрокрутка (LazyListState, без pixel-hack)
- `LaunchedEffect(isCurrentPage, isToday)` сохранён — автоскролл только при открытии/возврате на сегодня, **не** при смене часа и **не** после ручного scroll.
- Индекс скорректирован с учётом большей высоты NOW: `animateScrollToItem((nowIndex - 1).coerceAtLeast(0))`. На устройстве (15:37, `СЕЙЧАС`=15) виден контекст: `14` выше `15/СЕЙЧАС`, далее `16,17...` — текущая строка в удобной видимой области, не вплотную к верху.
- Ручная прокрутка: после свайпа вниз `СЕЙЧАС/15` ушёл из видимой области (dump показал `18+`), возврата не было (эффект не зависит от времени/`nowIndex`).

## Анимация (Compose, локально, без timer/GIF/video/layout)
Только `graphicsLayer` (scale/translation/alpha); текст не движется, размеры layout не меняются во время анимации.

**Hourly icon, только `isNow`:** заметнее и плавнее (`hourlyWeatherMotion`):
- clear 0/1: `period 4600ms, scaleAmp 0.040 (≈0.96↔1.04), alpha 0.95±0.05`.
- part cloud 2/3: `5400ms, dx 2.8dp, scale 0.022, alpha 0.96±0.04`.
- overcast/fog 45/48: `6800ms, dx 3.2dp, scale 0.016, alpha 0.94±0.06`.
- дождь/морось/ливни 51–67,80–82: `2200ms, dy 2.8dp (freq 1.7), scale 0.018, alpha 0.96±0.04`.
- снег 71–77,85–86: `4000ms, dy 2.4dp, dx 1.4dp (freq 0.9), scale 0.018`.
- гроза 95–99: `7600ms, scale 0.024, alpha 0.88±0.12 (редкий мягкий flash, shift 1.2)`, без строба.
- fallback: `5000ms, scale 0.028, dx 2.0dp`.

**Hero icon (`heroWeatherMotion`), только сегодня (экран текущей погоды):**
- clear: `5200ms, scale 0.030, alpha 0.95±0.05` (дыхание/glow).
- part cloud: `6200ms, dx 3.2dp, scale 0.016, alpha 0.96±0.04`.
- overcast/fog: `7600ms, dx 3.6dp, scale 0.012, alpha 0.94±0.06`.
- дождь: `3000ms, dy 2.6dp, dx 0.8dp, scale 0.014`.
- снег: `4800ms, dy 2.2dp, dx 1.6dp, scale 0.014`.
- гроза: `8400ms, scale 0.018, alpha 0.90±0.10 (редкий мягкий flash)`.
- fallback: `5600ms, scale 0.022, dx 2.2dp`.
Плоские hero WebP без слоёв — безопасный вариант scale/translation/glow-alpha (набор `weather_hero_*` не менялся).

## Когда анимация работает
- Hero: всегда на экране текущей погоды (сегодняшние данные hero) — анимируется.
- Hourly `СЕЙЧАС`: только `isNow` (совпадение date+hour, та же зона/логика). Другой день (`2/11`) — `СЕЙЧАС` отсутствует, hourly-анимации нет (по коду/UI dump).

## Проверка на устройстве (результат)
| # | Проверка | Результат |
|---|---|---|
| 1–4 | Сегодня, крупнее `СЕЙЧАС`, читаемость, увеличены время/темп/иконка | **PASS** (UI dump + `hourly_now_large_review.png`; 15:37 → `15`+`СЕЙЧАС` bounds крупнее обычных строк, один элемент). |
| 5 | Autoscroll не сломан | **PASS** (видим `14` как контекст, `15/СЕЙЧАС` в видимой области). |
| 6 | Ручной scroll не перетягивается | **PASS** (после свайпа `СЕЙЧАС` вне видимой области). |
| 7 | Hourly icon `СЕЙЧАС` заметно/плавно анимируется | **PASS (визуально/код)**; текущий тип — облачно/пасмурно. Статический скриншот движение не фиксирует. |
| 8 | Главный hero icon анимируется | **PASS (визуально/код)** на экране сегодня. Статический скриншот движение не фиксирует. |
| 9 | Другой день — анимации/`СЕЙЧАС` отсутствуют | **PASS** (`2/11`, dump без `СЕЙЧАС/NOW`). |
| 10–12 | Luxury/Platinum/Carbon (Day/Night-геометрия не менялась) | **PASS (визуально hero+тема)**; glow смягчён, Carbon не яркий (`spec.glow` ослаблен). |
| 13 | RU | **PASS** (`СЕЙЧАС` из `values-ru/strings.xml`). |
| 14 | EN | **PASS по коду/ресурсам** (`NOW`, `detail_hourly_now`); locale на устройстве не переключался. |
| 15 | Font scale 1.3 | **PASS (визуально)**; после теста возвращён `1.0`. |

## Реально проверено на устройстве / только по коду
- **На устройстве:** облачно/пасмурно (текущие данные), RU, font 1.3, темы Gold/Platinum/Carbon (визуально), сегодня/другой день, scroll.
- **Только по коду:** clear/partly cloudy/fog/rain/snow/thunder/fallback для hourly+hero, EN locale переключением.

## Производительность / jank
- Заметного jank при скролле не наблюдалось. Анимация локальная: `rememberInfiniteTransition` внутри `AnimatedWeatherArt` (hero) и только в строке `isNow`; весь `LazyColumn`/экран намеренно не анимируется целиком.
