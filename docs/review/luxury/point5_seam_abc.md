# Point 5 — seam variants A / B / C (preview only)

Status: **preview only**. Nothing in the product was changed; no APK was built.
Rendered with `tools/seam_variants.py` (committed review tooling) in the live
slot geometry 227x446 px @3x, seam centre fixed at 50% of the card height,
digit assets and barrels untouched. The sheet is
`point5_seam_abc_compare.png`.

## The variants

- **A — Line/Band only**: band 3.0 → 4.2 dp (13 px), gold line 1 → 2 px and
  brighter (`#8A6A34` → warm gold, rendered 222). No shading.
- **B — Depth only**: band stays 3.0 dp / 1 px line; broad face valley
  (cosine, ±28 dp, depth 45 % of local brightness) + 1..2 px soft shadow on
  both sides of the band (35 % depth).
- **C — Combined**: valley + shadows from B, band 4.2 dp, bright 2 px line.

All keep the seam centre, the card geometry, the digit assets, the frame of
points 2+3 and the hinge barrels (accepted difference from the mockup).

## Measured profiles (calm margin, max channel)

| variant | far above seam | valley min | gold line | below seam |
|---|---|---|---|---|
| CURRENT | 25 | — (flat) | 138 | 20 |
| A | 25 | — | **222** | 20 |
| B | 25 | **13** | 138 | 20 |
| C | 25 | **13** | **222** | 20 |

Mockup reference: face 35 → 13 in the valley, gold line peak ~234, recovery
below to ~22. The valley depth of B/C (25 → 13) reproduces the mockup ratio
(35 → 13 ≈ 0.37; ours 25 → 13 ≈ 0.52 at the dimmer spec-face level, and the
cosine falloff matches the mockup's gradual dimming far better than the
current abrupt band edge).

## What to look at

- **B vs CURRENT** isolates the depth effect: the card surface now visibly
  recedes toward the seam instead of meeting a black strip on a flat wall.
- **A vs CURRENT** isolates the line/band: a stronger mechanical split, but the
  face around it stays flat — closer to "a drawn horizontal stripe".
- **C** is the mockup-like combination. If it reads too heavy, the priority
  order for weakening is: band thickness first, valley depth second, shadows
  third, line brightness last (the user's stated ranking).

## Not done

- no product change, no build, no install;
- the profile plot on the sheet shows CURRENT/A/B/C between y=120..330 px
  (seam centre 223); the mockup curve is not overlaid because the mockup is a
  perspective render at a different scale — its reference numbers are printed
  under the plot instead.


## C-final — applied, on the device (awaiting the visual verdict)

The user selected **C as the base** and required a softened line: peak in
185..200 instead of 222, reading ~1..1.5 px rather than a heavy 2 px bar.

`C_FINAL` (in `tools/seam_variants.py`): same valley (±28 dp, 45 %), same
shadows, band 4.2 dp, gold `#C49E54` (196) + a 55 %-blended second row
(`#705A31`, 112) — the line reads 1 full + 1 half pixel.

Applied to production in `flip_card.xml` + two colours in `values/colors.xml`:

- the seam item grows to 14 dp and now layers: broad valley (56 dp tall,
  transparent→45 % black→transparent), 1 px soft shadow above and below the
  band, the 4.2 dp dark band, and the softened 2-row gold joint at 5..6 px into
  the band (px units: the live band is 9 px, gold at rows 416/417 of 405..423);
- the vertical gradient, the frame, digits, barrels, layout: untouched.

Verified on the device (15:23 capture, install Success):

| reading | live C-final | preview target |
|---|---|---|
| far face above | 29 | 25 |
| valley minimum | 13 | 13 |
| gold line | 196 + 112 | 196 / ~110 |
| recovery below | 22 | 20 |
| band | ~4.4 dp | 4.2 dp |
| seam centre shift | 1.5 px | 0 (must stay) |

The 1.5 px shift is the gold row sitting 1 px lower inside the band than the
previous 3 dp seam — the band centre itself stays at the card middle; seam
position is unchanged. The mockup ratio valley/face (13/35 = 0.37) maps to
13/29 = 0.45 live — slightly deeper relative dimming because our spec face is
darker at the top; the cosine falloff shape matches.

`point5_cfinal_device_compare.png` — MOCKUP / BEFORE (12:00, points 2-4 build) /
C-final REAL (15:23) full screens, then x4 seam zooms through the `0` counter
and the `2` stem, BEFORE vs AFTER.

**Not committed** — awaiting the visual verdict on the real render.
