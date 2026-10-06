# Point 4 — flip-card digits: analysis and proposal (2026-10-06)

Analysis only. **No product file was touched**; the proposed digits live in
`/tmp/dig_prop` and are rendered into
`docs/review/luxury/point4_digit_compare.png` for visual approval before any APK
is built.

## Where the digit size actually comes from

Measured from the live widget, not from the XML guesswork. `uiautomator dump`
reports `digit_h_tens` at `[122,195][349,641]`, i.e. a **227 x 446 px** slot
(104 dp wide). The asset is a **196 x 284** canvas drawn with `scaleType="fitCenter"`.

```
scale = min(227/196, 446/284) = min(1.158, 1.570) = 1.158   <- WIDTH binds
rendered image 227 x 329 inside a 446 px card -> 59 px of letterbox above and below
```

The width binds, so the **canvas width alone** sets the rendered size. The
canvas height, and therefore all the empty space above and below the digit, is
invisible to `fitCenter`.

Per digit (glyph bbox inside the canvas, and the height that actually lands on
the card):

| digit | glyph w x h | ink % of canvas | rendered h | % of card |
|---|---|---|---|---|
| 0 | 159 x 222 | 48.2 | 257 px | 57.6 % |
| 1 | 155 x 218 | 37.8 | 252 px | 56.6 % |
| 2 | 160 x 220 | 46.2 | 255 px | 57.1 % |
| 3 | 162 x 224 | 47.3 | 259 px | 58.2 % |
| 4 | 175 x 218 | 43.3 | 252 px | 56.6 % |
| 8 | 163 x 223 | 52.5 | 258 px | 57.9 % |

## The ceiling, and why the audit's 76 % is not a target

A uniform scale-up inside the canvas is capped by the **widest** glyph, digit 4
at 175 px, which must still fit the 196 px canvas with a small margin. Sweeping
the canvas width and the resulting gap between the two digits of a card:

| canvas W | uniform s | new scale | digit 3 h | % of card | gain | gap |
|---|---|---|---|---|---|---|
| 196 (now) | — | 1.158 | 259 px | 58.2 % | — | 24 px |
| 196 | 1.086 | 1.158 | 282 px | 63.2 % | +8.6 % | 7 px |
| 190 | 1.051 | 1.195 | 281 px | 63.1 % | +8.5 % | 7 px |
| 175 | 0.966 | 1.297 | 281 px | 62.9 % | +8.2 % | 8 px |

The gain saturates at about **+9 %** no matter how far the canvas is cropped,
because a narrower canvas raises the scale by exactly what the smaller uniform
factor gives back. Pushing past 63 % forces the two digits to within 7 px of each
other, which would read as a different clock. So with card size and layout
frozen, roughly **63 % is the hard ceiling**, and 60 % is a sane stop.

The audit recorded "glyph fills 51 % of the card on the device vs 76 % in the
mockup". The device half of that figure is superseded by the table above
(56.6–58.2 %, measured from live view bounds). The mockup half is **not
reproducible**: the mockup is a painted perspective phone render whose cards are
not measurable rectangles, so it is kept only as a visual reference here, and no
numeric target is taken from it.

## The proposal

Two levers, both inside the existing 196 x 284 canvas, so `fitCenter` geometry,
card size, seam position and layout are all untouched:

1. **Magnify the glyph by 1.05** about the canvas centre, so the glyph centre
   does not move and the seam still crosses the same place.
2. **Fatten the stroke by 2 px**: the solid core (`alpha >= 0.985`) is grown by a
   2 px distance-transform dilation with a 1 px ramp, and the new ring takes the
   colour of the nearest original ink pixel, so the metallic gradient continues
   instead of restarting. RGB of the original ink is not recomputed.

Sampling is done in premultiplied alpha and resampled bicubically, then the mask
gets a 1 px closing so a bicubic pinch cannot nick a counter.

### Measured result

| digit | ink on the card | height on the card | centre drift | counters |
|---|---|---|---|---|
| 1 | 28 241 -> 30 888 px^2 (+9.4 %) | 252 -> 264 px (56.6 -> 59.2 %) | 0.0 px | none -> none |
| 2 | 34 472 -> 37 827 px^2 (+9.7 %) | 255 -> 269 px (57.1 -> 60.2 %) | 0.0 px | none -> none |
| 4 | 32 302 -> 35 375 px^2 (+9.5 %) | 252 -> 264 px (56.6 -> 59.2 %) | 0.0 px | 1 -> 1 (451 -> 513 px^2) |
| 8 | 39 221 -> 42 999 px^2 (+9.6 %) | 258 -> 271 px (57.9 -> 60.8 %) | +0.5 px | 2 -> 2 |
| 0 | 35 959 -> 39 324 px^2 (+9.4 %) | 257 -> 271 px (57.6 -> 60.8 %) | 0.0 px | 1 -> 1 |

Across all ten digits every counter survives and each one **grew** slightly
(0: 3431 -> 3780, 4: 451 -> 513, 6: 1243 -> 1387, 8: 703/1230 -> 788/1366,
9: 498/1265 -> 551/1412 px^2) — the 1.05 magnification adds more than the 2 px
dilation removes. Centre drift is at most 0.5 px, so seam alignment is preserved.

Ink is reported **rendered at a constant scale** (`(227/196)^2`). Note the two
ink figures in this file use **different alpha thresholds**: the `ink % of
canvas` column in the first table counts `alpha > 8`, the `ink on the card`
column counts `alpha > 20` so the faint antialiased halo is excluded. The
gap is 4.2-5.2 percentage points per digit; the percentages are not
interchangeable, but each table is internally consistent because both its
columns use the same threshold.

Ink divided by
the glyph's own bounding box would be the wrong metric: a uniform dilation grows
the ink and the box by the same factor, so that ratio barely moves and hides the
change.

### Rollback

Nothing to roll back yet — the product tree is clean for this point. If the
proposal is applied and then reverted:

```bash
git checkout 835b2a5 -- app/src/main/res/drawable-nodpi/digit_*_luxury.webp
```

## The mockup digits

The mockup shows **12:00**. Its digit row sits at `y = 232..353`, with four
glyph cells at `x = [153,231)`, `[270,402)`, `[525,656)`, `[676,806)`. The
second copy of the same row is at `y = 356..477` and reads identically.

Identified by shape, not by guesswork — each cell was rendered as an ASCII mask
and read directly:

| cell | size | reading | evidence |
|---|---|---|---|
| `x=[153,231)` | 78 x 117 | **1** | diagonal flag at the top left, plain vertical stem, nothing on the right |
| `x=[270,402)` | 132 x 121 | **2** | closed top arc, diagonal falling to the left, solid bottom bar |
| `x=[525,656)` | 131 x 121 | **0** | closed oval, hollow for the full height, hollow bottom arc |
| `x=[676,806)` | 130 x 121 | **0** | same |

The mockup contains no 4 and no 8. Nothing synthetic is substituted for them.

## Iteration 2 — PROPOSED V2

Direction confirmed, effect insufficient: V1 only moved the glyph from 56.6-58.2 %
to 59.2-60.8 % of the 446 px slot, still far from the mockup. V2 was built to
target roughly 65-68 %.

**The ceiling is real, and it is set by the canvas, not by taste.** The digit
slot is 227 px wide and the canvas is 196 px, so `fitCenter` scales by
`min(227/196, 446/284) = 1.158` — width binds, not height. The widest glyph in
the set is **4** at 175 px, which still leaves only 21 px of horizontal margin.
A full sweep over `S` (uniform scale, 1.00-1.14 in 0.01 steps) x `DX` (0-4) x
`DY` (0-12) — **975 configurations** — found **50** that reach 65-68 % with
every counter still at 70 % or more. **None** keeps both the current inter-digit gap
and the current aspect ratio. Every one of them pays in one of two ways:

| what is given up | consequence |
|---|---|
| the gap between two adjacent digits | falls from **16.2 dp** to 0.0-5.4 dp |
| the glyph aspect | drifts **+2.8 % to +7.6 %** (the glyph gets taller-looking) |

V2 = `glyph x1.08 + counter-guarded growth (DX 2 px, DY 9 px)`. It lands at
**65.4-67.0 %**, aspect drift +4.2…+5.2 %, and the gap falls to 2.3 dp. This is
the honest price of the target, not a free win.

Across those 50, against their medians:

| axis | range across the 50 | median | V2 |
|---|---|---|---|
| gap | 0.0-5.4 dp | 0.0 dp | **2.3 dp** |
| tightest counter kept | 70.1-90.7 % | 74.3 % | **77.9 %** |
| aspect drift | 2.8-7.6 % | 3.7 % | **5.2 %** |

V2 is not a corner solution: it beats the median on gap and on counter survival,
and pays slightly above median on aspect drift. The single cheapest gap in the
band is 5.4 dp (`S=1.08, DX=0, DY=9`) and it buys that by taking the **worst**
drift in the whole band, 7.6 % — it moves the cost to the other axis rather than
removing it.

The gap matters because the two digits sit in adjacent `flip_card` backgrounds:
at 2.3 dp their glyph edges nearly touch and the card seam stops reading as a
separate card.

### How the counters are protected

Enclosed counters (`0`, `4`, `6`, `8`, `9`) must not close up. V1 dilated a
binary core and re-eroded it, which also threw away the soft metallic falloff.
V2 instead grows the **soft alpha field** with a grey dilation, so the gradient
survives, and only then re-opens the counters.

The guard is solved **against the same alpha>127 threshold the audit reports**,
and iterated until the measured result actually satisfies it — guard and audit
can no longer disagree. An earlier draft solved the erosion on the alpha>=0.5
mask while measuring on alpha>127, which reported 70 % while actually keeping
57.8-61.6 % on `4`.

Measured hole area, alpha>127:

| digit | CURRENT (w x h = area) | PROPOSED V2 (w x h = area) | kept |
|---|---|---|---|
| `0` | 55x142 = 6773 | 51x124 = 5275 | 78 % |
| `4` | 48x71 = 2050 | 43x64 = 1600 | 78 % |
| `6` | 55x67 = 3010 | 51x63 = 2540 | 84 % |
| `8` | 58x62 = 2998 | 54x58 = 2541 | 85 % |
| `8` | 48x53 = 2081 | 44x48 = 1697 | 82 % |
| `9` | 55x69 = 3058 | 51x65 = 2585 | 85 % |

No counter collapsed and none split in two. New ring pixels take the colour of
the nearest original ink pixel, so the metallic gradient continues instead of
restarting at the edge. Seam alignment is unchanged: the glyph centre moves at most
`dy = 0.5 px` and `dx = 5 px` (on `1`, whose flag is off-centre in the canvas).

### Rejected because they destroy a specific digit

- `DY` above ~11 pushes `0` into a thick ring and collapses the triangle of `4`.
- Large `DX` closes the two halves of `8` near the seam.
- Growth beyond ~67 % requires the gap under 1 dp; the digits touch.

## Decision — the compromise, not V2

V2's 2.3 dp gap is too aggressive for a real two-digit render: on pairs like
`00`, `88`, `44` the glyphs can read as stuck together. The compromise:

- glyph height on the slot: **63-65 %** (not the maximal 65-67 %);
- inter-digit gap: **>= 5 dp** for every pair a real clock can show
  (hours 00-23, minutes 00-59) plus the review-only pair `88`;
- counters stay at the safe level demonstrated by V2 (>= 75 %);
- seam, cards, layout and the metallic palette untouched.

The reproducible sweep lives in `tools/digit_sweep.py` (review tooling, not in
the runtime APK). Under these constraints **6 of 975 configurations** are
feasible. Chosen: **V3 = glyph x1.06 + growth DX 2 px, DY 7 px**.

| | V2 | **V3** |
|---|---|---|
| height | 65.4-67.0 % | **63.4-64.9 %** |
| worst real pair | 2.3 dp | **5.4 dp** (`44`) |
| `00` / `88` gap | 15.5 / 12.4 dp | **18.5 / 15.5 dp** |
| tightest counter kept | 77.9 % | **78.5 %** |
| aspect drift | +4.2…+5.2 % | **+2.7…+4.3 %** |

The tightest real pair is **`44`** (two widest glyphs adjacent), not `00`.
Measured pair gaps after V3: `00` 18.5, `11` 21.6, `36` 16.2, `44` 5.4,
`88` 15.4 dp. Seam alignment: the glyph centre moves at most 0.5 px on either axis.

Applied to the 10 production digits, built with `clean assembleDebug`
(BUILD SUCCESSFUL), digits in the APK verified byte-identical to the V3 files
(sha256), installed (`Success`).

Live captures of the real widget confirm the geometry (no taps involved, only
WAKEUP + screencap, taken when the clock reached each pair):

| pair | captured | visible gap, live | model (assets, incl. glyph offsets) |
|---|---|---|---|
| `00` | 12:00 | 17.7 dp | 18.5 dp |
| `12` (hours) | 12:00 | 17.0 dp | 17.6 dp |
| `13` (hours) | 13:43 | 12.3 dp | 12.8 dp |
| `43` | 13:43 | 9.7 dp | 10.4 dp |

The model needs one correction the naive calculation missed: glyphs are not
perfectly centred in the 196 px canvas (`1` sits +5.8 px right, `3` -1.2 px,
`4` +1.7 px, `5` +2.3 px on screen), and every live gap above matches the
offset-corrected prediction within 0.5-0.9 dp (residual is antialiasing and
the bright-pixel mask vs the alpha>8 mask).

`point4_v3_pair_compare.png` — the side-by-side: mockup | live home screen,
then `00 11 36 43 44 88` as BEFORE (HEAD assets) | AFTER (V3) | live capture
where available. `88` and `44` stay **review-only** by decision: the live `43`
case is already the tightest real two-digit render and reads clearly separated,
so waiting for more live pairs does not improve the decision.

Not committed yet: awaiting the visual verdict on the real-device render.

### Still undecided

V3 is applied to the working tree but **not committed**: the instruction is to
wait for the visual verdict on the real-device render. Points 2+3 stay as they
were; layout / seam / card geometry untouched.

## Artifacts

- `point4_digit_compare.png` — four columns per row: **MOCKUP / CURRENT /
  PROPOSED V1 / PROPOSED V2** for `1`, `2`, `0`; for `4` and `8` the MOCKUP
  column is an explicit *no direct mockup glyph available* placeholder with
  nothing synthetic in it. Every panel is the real 227 x 446 slot with card
  face, seam and hinge barrels. The mockup glyph is scaled to the **CURRENT**
  rendered height so the columns are directly comparable; V1 and V2 are shown at
  their own heights. The counter audit is printed as its own block at the foot
  of the sheet.

  An earlier version of this sheet was defective and has been replaced: the
  MOCKUP column pasted the whole mockup strip resized into the glyph box, so it
  showed the aurora and weather illustration rather than digits. The current
  sheet extracts each glyph's own pixels with a mask-derived alpha.

- `point4_digit_baseline.md` — this file.

## Not done

No build, no install, no device screenshot: the instruction was to show the
comparison first and only build after visual approval. That still holds for V2.

The panels are a software render of the same assets in the real slot geometry,
not a device capture.

The 76 % figure from the original audit is not reproduced and is not used as a
target: the mockup is a drawn perspective render of a phone, so its cards are
not measurable rectangles. The 65-68 % target used here is a visual goal set for
this iteration, not a value derived from the mockup.
