#!/usr/bin/env python3
"""Point 5 preview renderer: three seam variants on one card geometry.

Renders the flip-card face (196x284-canvas equivalent is NOT used here; the
card is rendered in the live slot geometry 227x446 px @3x, i.e. ~75.7x148.7 dp)
with the seam built exactly the way flip_card.xml builds it, plus variants:
  A  band 4.2 dp + brighter 2 px gold line, no shading
  B  current band, plus a broad face valley (+-28 dp) and 1..2 px soft shadow
  C  valley + shadows from B, band 4.2 dp, brighter gold line

Everything is parametric in px @3x; the vertical seam centre never moves
(50% of the card height), card geometry, digits and barrels are unchanged.
"""
import numpy as np
from PIL import Image

# ---- live geometry, px @3x ----
SLOT_W, SLOT_H = 227, 446
PXDP = 3.0
MID = SLOT_H // 2                     # seam centre: must never move

# current spec colours
FACE_TOP, FACE_MID, FACE_BOT = (29,27,22), (23,22,17), (16,15,13)   # 1D1B16, 171611, 100F0D
SEAM_DARK = (6,5,4)                    # 060504
SEAM_GOLD = (138,106,52)               # 8A6A34
SEAM_GOLD_BRIGHT = (222,178,96)        # brighter line candidate (~peak 234 scaled to warm gold)
SEAM_GOLD_FINAL = (196,158,84)         # C-final: softened peak (user cap 185..200)

def face_column(h=SLOT_H):
    """The spec vertical gradient of the card face, one column."""
    col = np.zeros((h, 3), float)
    for y in range(h):
        t = y / (h - 1)
        if t < 0.5:
            a, b, u = FACE_TOP, FACE_MID, t / 0.5
        else:
            a, b, u = FACE_MID, FACE_BOT, (t - 0.5) / 0.5
        col[y] = [a[i] + (b[i] - a[i]) * u for i in range(3)]
    return col

def band_px(band_dp):
    """Odd band thickness in px, centred on MID."""
    n = int(round(band_dp * PXDP))
    if n % 2 == 0:
        n += 1
    return n

def gold_rows(band, gold_px):
    """Rows of the gold line inside the band: centred, at the upper half of the
    band for the current spec (the XML paints the boundary row below the 2dp gap),
    centred for the brighter candidate."""
    half = band // 2
    if gold_px == 1:
        return [MID + 1]                       # current live position (y=419 with MID=418)
    if gold_px == 2:
        return [MID, MID + 1]
    return list(range(MID - gold_px // 2, MID + gold_px // 2 + 1))

def render(band_dp=3.0, gold_px=1, gold_color=SEAM_GOLD, second_row_alpha=None,
           valley=None, shadow=None, w=SLOT_W, h=SLOT_H):
    """Render one card. valley: (half_width_px, depth01). shadow: (rows01..)"""
    img = np.zeros((h, w, 3), float)
    col = face_column(h)
    img[:, :] = col[:, None, :]
    if valley:
        half_w, depth = valley
        for y in range(h):
            dist = abs(y - MID)
            if dist < half_w:
                # smooth falloff: cosine over the valley width
                t = 0.5 * (1 + np.cos(np.pi * dist / half_w))
                img[y, :, :] *= (1.0 - depth * t)
    band = band_px(band_dp)
    half = band // 2
    if shadow:
        up, dn, depth = shadow
        for dy, d in ((-1, up), (1, dn)):
            for k in range(1, d + 1):
                a = depth * (1.0 - (k - 0.5) / d)
                y = MID + dy * (half + k)
                if 0 <= y < h:
                    img[y, :, :] *= (1.0 - a)
    for y in range(MID - half, MID + half + 1):
        if 0 <= y < h:
            img[y, :, :] = SEAM_DARK
    rows = gold_rows(band, gold_px)
    for i, y in enumerate(rows):
        if 0 <= y < h:
            img[y, :, :] = gold_color
            if second_row_alpha is not None and i == 0 and len(rows) == 2:
                pass                                  # primary row keeps full colour
    # soften: blend the second row toward the band colour so the line reads ~1.5 px
    if second_row_alpha is not None and len(rows) == 2:
        y2 = rows[1]
        if 0 <= y2 < h:
            img[y2, :, :] = [g * second_row_alpha + s * (1 - second_row_alpha)
                             for g, s in zip(gold_color, SEAM_DARK)]
    return img.clip(0, 255).astype(np.uint8)

VARIANTS = {
    "CURRENT": dict(band_dp=3.0, gold_px=1, gold_color=SEAM_GOLD),
    "A": dict(band_dp=4.2, gold_px=2, gold_color=SEAM_GOLD_BRIGHT),
    "B": dict(band_dp=3.0, gold_px=1, gold_color=SEAM_GOLD,
              valley=(int(28 * PXDP), 0.45), shadow=(2, 2, 0.35)),
    "C": dict(band_dp=4.2, gold_px=2, gold_color=SEAM_GOLD_BRIGHT,
              valley=(int(28 * PXDP), 0.45), shadow=(2, 2, 0.35)),
    "C_FINAL": dict(band_dp=4.2, gold_px=2, gold_color=SEAM_GOLD_FINAL, second_row_alpha=0.55,
              valley=(int(28 * PXDP), 0.45), shadow=(2, 2, 0.35)),
}

if __name__ == "__main__":
    from pathlib import Path
    from tempfile import mkdtemp

    out_dir = Path(mkdtemp(prefix="htc-clock-seams-"))
    for name, kw in VARIANTS.items():
        output = out_dir / f"card_{name}.png"
        Image.fromarray(render(**kw)).save(output)
        print(output)
