# Point 1 — card face (analysis + preview only)

Status: **preview only**. No product change, no build, no install. The sheet is
`point1_face_compare.png`; the parametric renderer is `tools/face_variants.py`.
The accepted C-final seam is present, identical, in every panel.

## What the mockup face actually is (measured, ink excluded)

Face brightness field, medians over a 6x8 grid of the hour card:

```
MOCKUP:   49 45 48 40 44 47 43 38     OURS:   28 28 28 28 28 28 28 28
          26 23 19 27 34 20 21 22             26 24 24 26 26 24 24 26
          20 17 17 17 17 15 13 14             15 14 19 14 14 18 20 15
          19 16 16 17 16 15 14 15             14 14 16 14 12 15 18 14
          27 34 29 24 23 32 31 22             19 18 18 19 19 18 18 19
          12 13 16 .. 25 14 12 12             17 17 17 17 17 17 17 17
```

1. **Top light, not vignette.** The mockup card is lit from above: the top row
   sits at ~45 while our spec top is 28. Brightness then falls toward the
   middle, exactly where our C-final valley already lives. There is no radial
   corner darkening (the corner ring reads ~25, not darker than mid-field).
2. **Below-seam recovery.** Mockup row 4 is ~22..34 — the face *brightens
   again* under the seam. Ours stays 18..19.
3. **Mottle.** Within one mockup row the face varies 19..34 (±15 % around its
   mean); ours is flat to the pixel.
4. **Soft grain.** High-pass std of face-only patches: mockup 9..22
   (autocorrelation 0.44 — soft blobs a few px wide), ours 4..13 and largely
   an artifact of screenshot dithering, not texture.

## The variants

- **CURRENT** — accepted state (points 2-5), the reference.
- **L1 LIGHT** — top light only: the upper ~30 % brightens 28 → ~43 with a
  cosine falloff, matching the mockup top row.
- **L2 MOTTLE** — L1 + below-seam recovery (×1.22 around 62 % height) + a few
  large soft blobs (±5 %), matching field rows 0 and 4.
- **L3 GRAIN** — L2 + soft structured speckle (hf std ~6, mirror-tiled so no
  seams), matching the mockup grain character at roughly half its amplitude.

## Digit legibility (computed, not eyeballed)

Glyph peak over local face, minutes-slot crop:

| variant | face (top) | glyph peak | contrast |
|---|---|---|---|
| CURRENT | 28 | 255 | 9.1x |
| L1 LIGHT | 41 | 255 | 6.2x |
| L2 MOTTLE | 41 | 255 | 6.2x |
| L3 GRAIN | 41 | 255 | 6.2x |
| MOCKUP ref | 45 | ~250 | 5.6x |

Even L3 keeps 6.2x — above the mockup's own 5.6x. The seam is unaffected by
construction: valley/shadows/band/joint are applied after the face field in
every variant, so valley minimum (13) and joint peak (196) are identical.

## Not done

No product change, no build, no install. Awaiting the visual verdict; the
renderer is parametric, so any mix (e.g. L2 with weaker mottle) is one flag.


## L2.5 — chosen mix, applied, on the device (awaiting the visual verdict)

The user picked **L2 as the base** with very weak grain (20-30 % of L3): L1 is
too clean/plastic, L3's texture competes with the digits.

`L2.5` (in `tools/face_variants.py`): top light + below-seam recovery + mottle
exactly as L2, grain at **0.25x** of L3 (hf std 1.16 vs L3's 4.49; mean
brightness +0.075 vs L2 — unchanged for practical purposes). The gold joint
rows (223/224) are bit-identical to L2's.

**Implementation** — static bitmap layer, the predictable path for RemoteViews:

- `tools/face_variants.py` renders `card_face_texture.png` (456x894, 2x the
  live card px): the face field WITH top light / recovery / mottle / grain,
  WITHOUT the seam — the seam stays vector (flip_card.xml layers), so the
  accepted Point 5 geometry is untouched;
- `flip_card.xml` layer 0 became a nested layer-list: spec gradient (kept as
  the graceful-degradation base) + `<bitmap android:gravity="fill">` with the
  texture + the gold edge stroke; the seam layers sit above and dim the
  texture through the valley exactly as before;
- no new view classes, no bare <View>, nothing RemoteViews cannot inflate.

Verified on the device (16:33 capture, install Success):

| reading | L2.5 live | BEFORE (C-final) | mockup ref |
|---|---|---|---|
| top face | **36-41** | 28 | ~45 |
| valley minimum | 15 | 13 | 13 |
| gold line | 196 + 112 | 196 + 112 | ~234 |
| recovery below | 21 | 22 | ~22 |
| grain hf std | ~13 (incl. dither) | ~9-13 | 9-22 |

The valley minimum reads 15 vs the flat-face 13 because the texture is
slightly brighter at that height; within the accepted seam's tolerance and the
joint/centre are bit-identical (196/112 at y 416/417, centre shift 1.5 px as
before). Digit contrast 6.2x, above the mockup's own 5.6x.

`point1_l25_device_compare.png` — MOCKUP / BEFORE / L2.5 REAL full screens,
then a x3 card strip without digits (BEFORE | L2.5) showing top light,
recovery and the seam cutting through.

**Not committed** — awaiting the visual verdict on the real render.

## Verdict (2026-10-06)

Accepted on the device. Committed as `486d9e2`, rolled into the stable tag
`luxury-visual-pass-stable`; final sheet `final_luxury_pass_audit.png`.
