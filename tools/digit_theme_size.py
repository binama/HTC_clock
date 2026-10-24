#!/usr/bin/env python3
"""Do the three themes draw the same-sized digit?

The check behind docs/review/digits/theme_size_gap.md. All six sets are rendered
into the same 196x284 canvas and shown by the same fitCenter ImageView, so the
share of canvas the ink occupies *is* the share of screen - a theme that fills
less draws a smaller clock, which is not an axis clock.md offers.

Two thresholds, because they answer different questions:
  alpha>200  the solid glyph body. Must match across themes.
  alpha>8    body plus glow. Allowed to differ - glow_k is a theme axis - and
             this is also the bound the inter-digit gap is measured on, because
             a halo that touches its neighbour is what looks like a collision.

Reports the same three numbers tools/digit_sweep.py accepts a growth on: glyph
height as a share of the live 446 px slot, the worst gap over every pair a real
clock can show plus 88, and a disk-opening roughness that catches the
rectangular-SE comb the post-warp growth leaves behind.
"""
import os
import sys

import numpy as np
from PIL import Image
from scipy import ndimage

SRC = "app/src/main/res/drawable-nodpi"
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import digit_sweep as S

DIGITS = "0123456789"
THEMES = ["classic", "classic_bright", "luxury", "luxury_bright", "amoled", "amoled_bright"]


def alpha(name):
    return np.asarray(Image.open(os.path.join(SRC, name)).convert("RGBA"),
                      dtype=np.float64)[:, :, 3] / 255.0


def box(a, thr):
    m = a * 255 > thr
    ys, xs = np.where(m)
    return int(xs.max() + 1 - xs.min()), int(ys.max() + 1 - ys.min())


def disk(r):
    y, x = np.ogrid[-r:r + 1, -r:r + 1]
    return x * x + y * y <= r * r


def roughness(m, r=3):
    """Share of the silhouette a disk-opening throws away: comb teeth go, the
    body stays."""
    return (m.sum() - ndimage.binary_opening(m, structure=disk(r)).sum()) / m.sum() * 100


def main():
    print(f"{'theme':<16}{'body h':>8}{'h % of slot':>13}{'worst gap dp':>14}"
          f"{'roughness %':>13}")
    for theme in THEMES:
        widths, heights, rough = {}, {}, []
        body = []
        for d in DIGITS:
            a = alpha(f"digit_{d}_{theme}.webp")
            widths[d], heights[d] = box(a, 8)
            body.append(box(a, 200)[1])
            rough.append(roughness(a * 255 > 8))
        gaps = [(2 * S.VIEW_W - (widths[x] + widths[y]) * S.SCALE_FIT) / S.DPI
                for x, y in S.PAIRS]
        lo = min(heights.values()) * S.SCALE_FIT / S.VIEW_H * 100
        hi = max(heights.values()) * S.SCALE_FIT / S.VIEW_H * 100
        print(f"{theme:<16}{max(body):>8}{lo:>7.1f}-{hi:<5.1f}"
              f"{min(gaps):>14.2f}{max(rough):>13.2f}")


if __name__ == "__main__":
    main()
