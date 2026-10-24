# Luxury Visual Pass — точки 2 и 3: базовые значения до правки

Точка отката: коммит `ff08360` (audit-only). Откат одной командой:

```bash
git checkout ff08360 -- app/src/main/res/drawable/widget_bg_p0.xml \
  app/src/main/res/drawable/widget_bg_p25.xml \
  app/src/main/res/drawable/widget_bg_p50.xml \
  app/src/main/res/drawable/widget_bg_p75.xml \
  app/src/main/res/drawable/widget_bg_p100.xml \
  app/src/main/res/drawable-nodpi/ic_clear.webp \
  app/src/main/res/drawable-nodpi/ic_clear_night.webp \
  app/src/main/res/drawable-nodpi/ic_fog.webp \
  app/src/main/res/drawable-nodpi/ic_heavyrain.webp \
  app/src/main/res/drawable-nodpi/ic_overcast.webp \
  app/src/main/res/drawable-nodpi/ic_partly.webp \
  app/src/main/res/drawable-nodpi/ic_partly_night.webp \
  app/src/main/res/drawable-nodpi/ic_rain.webp \
  app/src/main/res/drawable-nodpi/ic_snow.webp \
  app/src/main/res/drawable-nodpi/ic_thunder.webp
```

## Точка 2 — внешний золотой контур

Фон выбирается настройкой пользователя (`Settings.backgroundVariant`, `WidgetRenderer`
строки 57–64), **не** вариантом компоновки: Compact и Luxury используют один и тот же
`widget_bg`. Значит правка рамки по определению видна в обоих — логика выбора
(`ModeResolver.isLuxury`) не затрагивается.

| Файл | solid | stroke | Радиус |
|---|---|---|---|
| `widget_bg_p0.xml` | `#00000000` | нет | нет |
| `widget_bg_p25.xml` | `#40000000` | 1 dp `#36A87838` | 20 dp |
| `widget_bg_p50.xml` | `#80000000` | 1 dp `#6DA87838` | 20 dp |
| `widget_bg_p75.xml` | `#BF000000` | 1 dp `#A2A87838` | 20 dp |
| `widget_bg_p100.xml` | `#FF000000` | 1 dp `#D9A87838` | 20 dp |

Замер «до» (снимок 2026-10-05 20:21, корпус Luxury 1042×817):

- толщина рамки 3 px = 0.29 % ширины (1 dp × 3.0 px/dp);
- цвет одинаков по всем четырём сторонам: верх (144,103,48), низ (146,103,47),
  лево (143,102,48), право (145,104,49);
- золото в площади корпуса 14.03 %;
- целевой ориентир мокапа: 4–5 px (0.57 %), верх (222,198,139) при боках
  (127,92,46)/(120,82,39).

## Точка 3 — золотая иллюстрация погоды

Актив на экране при weather code 3 — `ic_overcast`. Средние цвета по непрозрачным
пикселям (все 256×256, силуэт = альфа-канал):

| Файл | Байт | sha256[:16] | Покрытие | Средний RGB |
|---|---|---|---|---|
| `ic_clear.webp` | 46008 | 621e59d407649d7e | 19.5 % | (218,181,105) |
| `ic_clear_night.webp` | 21210 | 6aaebdb48ebd337d | 3.3 % | (201,175,118) |
| `ic_fog.webp` | 15832 | 2183cb276ba7c4c7 | 38.1 % | (174,162,143) |
| `ic_heavyrain.webp` | 21608 | 11009ab5ac0f51f9 | 42.6 % | (187,174,153) |
| `ic_overcast.webp` | 19406 | 86c084c5c2e3f93b | 60.0 % | (200,189,170) |
| `ic_partly.webp` | 46346 | f1390a34e4e6c2d1 | 40.8 % | (204,181,137) |
| `ic_partly_night.webp` | 27682 | 1a8068fba1a3b679 | 41.3 % | (189,177,158) |
| `ic_rain.webp` | 17718 | 0390bab7a7e0e7d1 | 44.5 % | (196,184,166) |
| `ic_snow.webp` | 17146 | d033acf8ff64444a | 44.8 % | (209,200,186) |
| `ic_thunder.webp` | 20072 | f1dbe6d21c40524a | 41.4 % | (185,173,154) |

Замер «до» на устройстве (блоб иконки 300×240, cx 52 %): золота 40 %, средний цвет
(199,188,170) — то есть практически нейтральный, вне палитры Black & Gold.

> Ориентир «золота 92 %, средний (196,158,100)», записанный здесь ранее как
> «целевой ориентир мокапа», **недействителен**: он снят с золотой аврора-ленты,
> пересекающей карточку, а не с иконки. Отдельной weather icon в мокапе нет.
> См. «Mockup note» ниже.

> **Последнее предложение этого blockquote неверно** (проверено 2026-10-24).
> Weather icon в мокапе есть: бокс `(320,532,560,672)` — это солнце за
> пушистым облаком в погодной полосе между «TUE, 16 APR / SINGAPORE» и «24° /
> PARTLY CLOUDY», с `H:` / `L:` справа. Доказательство не на глаз: крой
> `docs/review/icons/reference_mockup_icon.png`, уменьшенный до размера бокса,
> совпадает с этой областью мокапа со средней разницей **0.19** на канал, а при
> сдвиге окна на 20 px в любую сторону разница прыгает до 34–50. То есть бокс
> действительно снят с иконки, а не с аврора-ленты.
>
> Из этого следует, что ориентир `49.8 %` золота и `R-B 92.9` у иконки
> (`docs/review/icons/warm_palette.md`) — валидная цель, и сравнение с ним
> имеет смысл. Неверной оказалась не цель, а способ измерять свою сторону
> (raw RGB вместо композита), и это разобрано там же, §1b. Про 92 % про
> аврора-ленту по-прежнему верно: лента видна в этом же крое ниже карточки.

---

# Результат на устройстве (2026-10-06), попытка 1

> **Раздел частично опровергнут.** Рамка (точка 2) принята и остаётся в силе.
> Иконка (точка 3) в варианте «100 % золота» **отклонена** — облако потеряло
> объём. Действующее состояние иконки описано в «Point 3 rework» ниже; строки
> про «Иконка погоды» в таблице ниже — историческая запись первой попытки.

Установлена новая сборка: `adb install -r` → Success, `lastUpdateTime` 01:35:58.
Снимок «до» сделан на старой сборке (`lastUpdateTime` 2026-10-05 20:11:38) на том же
экране, без единого касания — только `screencap`. Корпус Luxury на обоих снимках:
x=89..1130, y=165..979/980 (1042×815 и 1042×814) — высота контейнера не изменилась,
то есть responsive-логика Compact/Luxury не затронута.

## Замеры по тем же метрикам, что обосновывали пункты 2 и 3

| Метрика | Мокап | ДО | ПОСЛЕ | Итог |
|---|---|---|---|---|
| Толщина рамки | 4–5 px (0.57 %) | 3 px (0.29 %) | **4 px (0.38 %)** | ближе, ещё чуть тоньше мокапа |
| Рамка сверху | (222,198,139) | (143,102,48) | **(221,191,138)** | совпало |
| Рамка сбоку | (127,92,46) | (143,102,49) | **(162,127,75)** | светлее мокапа: замер берёт среднее по всей высоте бока, куда попадают и яркие кромки |
| Рамка снизу | (191,158,93) | (143,102,48) | **(191,157,93)** | совпало |
| Перепад верх/низ | ×1.8 | ×1.00 (ровно) | ×1.16 | ровная обводка стала освещённой сверху |
| Золото в рамке | — | 14.7 % | **19.6 %** | +33 % |
| Золото в корпусе | 25.9 % | 12.52 % | **16.10 %** | +29 % |
| Иконка погоды: золота | — | 43 % | **100 %** | ⚠ отклонено, потерян объём |
| Иконка: средний цвет | — | (193,181,164) | **(212,176,89)** | ⚠ отклонено |
| Размер иконки | — | 278×210 | 282×210 | без изменений |

Читаемость не пострадала: цифры, дата, город, температура и high/low не тронуты —
менялись только рамка и иконка.

## Артефакты

- `point2-3_before_luxury.png` — корпус до, реальный снимок;
- `point2-3_after_luxury.png` — корпус после, реальный снимок;
- `point2-3_side_by_side.png` — мокап / до / после рядом;
- `point2-3_baseline.md` — этот файл.

Приложение открылось без падений (logcat без FATAL), Compact-разметка не менялась:
`widget_clock.xml` не тронут, общий с виджетом только `widget_bg`, у которого
изменилась толщина и градиент.

**Код не закоммичен** — 14 файлов в `app/` ждут визуального решения.

---

## Point 3 rework (2026-10-06) — weather icon, multi-material

Verdict on the first attempt: the frame was accepted, the flat 100 % gold icon was
rejected (the cloud lost its volume). The icon was rebuilt as a multi-material
object. The frame drawables are **not** part of this rework and stay as accepted.

### Rollback

```bash
git checkout ff08360 -- app/src/main/res/drawable-nodpi/ic_*.webp     # pre-point-3 neutral icons
git checkout 8a01daf -- app/src/main/res/drawable/widget_bg_p*.xml     # pre-point-2 flat frame
git checkout ff08360 -- app/src/main/res/drawable/widget_bg_p*.xml     # original, pre-iteration
```

### What changed in the icons

Silhouette untouched: the alpha channel of all 10 files is **bit-for-bit equal**
to the originals at `ff08360`. Only RGB was recomputed.

Per pixel, from the glyph's own geometry (no hand-drawn masks):

| layer | rule |
|---|---|
| body material | vertical ramp `#F2ECDE` -> `#CDC7BC` -> `#8A6134` over the body's own height, multiplied by the original per-pixel luminance normalised to its own 5..95 percentile, so the drawn modelling survives |
| rim light | `#FFE7B0`, 3 px from the silhouette's top boundary per column, weight falls off as `(1-d/3)^1.4 * 0.88` |
| soft shadow | `#2E2113`, 4 px up from the bottom boundary, `(1-d/4)^1.6 * 0.60`, plus a 10 % falloff over the body's last 18 % |
| precipitation marks | gold ramp `#F3D492` -> `#BE8C34` with their own rim `#FFEFC6` and shadow `#3A2A15` |

Mark region is derived, not hard-coded per file: the neck is the first row after
which row density stays below 70 % of the glyph's maximum for 8 rows; below that
neck, horizontal runs narrower than 40 % of the widest run are marks. Measured
necks: `ic_rain` 170, `ic_snow` 170, `ic_thunder` 157, `ic_heavyrain` 159.
`ic_fog`'s bands are wide fog lines, `ic_partly`'s lower band is a solid second
lobe, so neither is treated as marks.

### Measured result

| icon | alpha | top 20 % | middle | bottom 20 % | gold share | rim px |
|---|---|---|---|---|---|---|
| ic_overcast | bit-eq | (244,240,225) | (219,207,189) | (128,100,69) | 27.0 % | 13 687 |
| ic_rain | bit-eq | (244,240,227) | (213,195,171) | (152,119,69) | 37.7 % | 8 283 |
| ic_snow | bit-eq | (243,239,225) | (211,191,166) | (191,156,92) | 39.1 % | 8 231 |
| ic_thunder | bit-eq | (245,241,226) | (191,168,141) | (190,150,76) | 40.1 % | 8 228 |
| ic_heavyrain | bit-eq | (245,241,227) | (172,147,117) | (190,144,64) | 40.9 % | 8 032 |

Gold precipitation strokes, measured inside the mark region only:

| icon | mark px | gold share | mark mean | body mean |
|---|---|---|---|---|
| ic_rain | 2 090 | 100.0 % | (194,158,91) | (198,181,158) |
| ic_snow | 2 272 | 100.0 % | (210,174,104) | (203,184,160) |
| ic_thunder | 3 013 | 100.0 % | (198,162,92) | (199,182,158) |
| ic_heavyrain | 3 501 | 100.0 % | (208,172,102) | (199,181,158) |

### Mockup note

The mockup has **no separate weather icon** in its strip. The gold object at the
icon's position is the aurora ribbon that crosses the whole card, and the 92 %
gold figure recorded in the audit belongs to that ribbon, not to an icon. The
mockup panel in `point3_icon_compare.png` therefore shows that region of the
mockup, labelled as such.

### Artifacts

- `point3_icon_compare.png` — MOCKUP / BEFORE / NEW at 1.6x, all three cut from the
  real device render (BEFORE is the `point2-3_before_luxury.png` shot, NEW is
  `point3_after_luxury.png`);
- `point3_after_luxury.png` — Luxury body after the icon rework, real screen shot,
  1042x817, taken after `adb install -r` returned Success (`lastUpdateTime`
  2026-10-06 09:34:13).

Icon box used for every measurement comes from the live view bounds reported by
`uiautomator dump`: `weather_icon` at `[442,641][754,915]` inside the widget at
`[89,165][1131,982]`, i.e. exactly 312x312 px = 104 dp at 3.0 px/dp. The same dump
identified the rendered asset: description "Пасмурно" -> weather code 3 ->
`ic_overcast`.

### Still uncommitted

14 files under `app/`: 4 `widget_bg_p*.xml` (accepted frame, point 2) and 10
`ic_*.webp` (multi-material icon, point 3). Awaiting visual approval.
