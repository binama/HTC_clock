#!/usr/bin/env python3
"""The lit edge of a flip card, per side. Audit tail «кант карточки».

STATUS.md carried the claim «у мокапа кант карточки 151-173, у нас
card_inner_edge 59.6» as an un-actioned side finding of the 2.3 audit. This
tool checks it, and the answer is not a single number: the rim is strongly
asymmetric, so a flat stroke cannot be compared to it at all.

The statistic is the peak of a short perpendicular probe at positions chosen
where there is no digit ink. That qualifier is the whole instrument. Sampling a
card side blindly reports the glyph, not the edge: at x=205..230 of the mockup
the brightest pixel in the window is the digit's own stroke at lum 186-246, and
a rim measured that way would read as a line 3x brighter than it is. The ink
band is therefore found first (rows whose interior is mostly bright), and the
probes go above and below it, where the card face is empty.

Rows are probed vertically, columns horizontally, and the value two pixels
outside the box is printed next to the peak: a lit edge that is the same outside
as inside is a smudge on the housing, not a rim.

    python3 tools/card_rim_profile.py [device_screenshot.png]

Without an argument the device block is skipped. Boxes are absolute pixels;
the device boxes are `uiautomator` card_hours / card_minutes bounds - re-dump
before trusting them, the launcher moves the widget between placements.
"""
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MOCKUP = os.path.join(ROOT, "docs/review/typography/reference_mockup.png")
RENDER = os.path.join(ROOT, "app/src/main/res/drawable-nodpi/widget_preview.png")
SHOT = sys.argv[1] if len(sys.argv) > 1 else None

# (label, x0, y0, x1, y1). The mockup's card edges were found as the columns /
# rows holding a peak across the whole side: rims at x=34, 397, 422 and 787,
# face from y=31 - the lip itself sits at 29-30, one row above the face - to
# y=355, below which row 356 is 0.0, the gap under the card. The preview's boxes
# are the 1 px stroke the generator draws: columns x=14 / 242 / 257 / 485 and
# rows y=14 / 232.
#
# Two mockup cards, not four. The lit top row looked like four runs of gold
# separated by dark gaps, which is how the 2.3 audit read it, but the gaps only
# pass the gold colour test: at the mid-face x=215 the row is still lum 64..75,
# while between the two cards (x=384..448) it is 18..21. And no vertical rim
# exists at 215 - probing that side finds its peak at x=228, 232, 214, 211, 210,
# 200, 218, 230 for y=60..345, i.e. wandering over glyph strokes, which an edge
# does not do. One face per digit pair, the same architecture the layout has.
CARDS_MOCKUP = [("hours", 34, 31, 397, 355), ("minutes", 422, 31, 787, 355)]
CARDS_RENDER = [("hours", 14, 14, 243, 233), ("minutes", 257, 14, 486, 233)]
CARDS_DEVICE = [("hours", 119, 195, 580, 627), ("minutes", 640, 195, 1101, 627)]

INK_FRAC = 0.40     # a row is "ink" when this share of its interior is bright
INK_LUM = 110.0     # bright, the same threshold the gold test uses
PROBE = 6           # px searched on each side of the box edge


def lum(a):
    return 0.299 * a[..., 0] + 0.587 * a[..., 1] + 0.114 * a[..., 2]


def ink_band(L, box):
    """Rows occupied by the glyphs: mostly-bright rows inside the card."""
    x0, y0, x1, y1 = box
    inner = L[:, x0 + PROBE + 2:x1 - PROBE - 2]
    frac = (inner > INK_LUM).mean(axis=1)
    rows = [y for y in range(y0 + PROBE, y1 - PROBE) if frac[y] > INK_FRAC]
    if not rows:
        return 0, 0
    pad = int((y1 - y0) * 0.02)
    return rows[0] - pad, rows[-1] + pad


def probes(L, box, side, rows):
    """(position, peak lum, offset of the peak, value 2px outside) per sample."""
    x0, y0, x1, y1 = box
    if side == "top":
        edge, axis, fixed = y0, "row", None
    elif side == "bottom":
        edge, axis, fixed = y1, "row", None
    elif side == "left":
        edge, axis, fixed = x0, "col", rows
    else:
        edge, axis, fixed = x1, "col", rows
    span = range(x0 + PROBE + 2, x1 - PROBE - 2) if axis == "row" else fixed
    away = -1 if side in ("top", "left") else 1
    out = []
    for p in range(span[0], span[-1], max(1, len(span) // 14)):
        window = (slice(edge - PROBE, edge + PROBE), p) if axis == "row" \
            else (p, slice(edge - PROBE, edge + PROBE))
        seg = L[window]
        outside = (L[edge + away * (PROBE + 2), p] if axis == "row"
                   else L[p, edge + away * (PROBE + 2)])
        out.append((p, seg.max(), int(seg.argmax()) - PROBE, outside))
    return out


def report(name, path, cards):
    w = np.asarray(Image.open(path).convert("RGB")).astype(float)
    L = lum(w)
    print(f"=== {name} ===  {path.split('/')[-1]}  {w.shape[1]}x{w.shape[0]}")
    for label, *box in cards:
        print(f"  card {label}  {box[2] - box[0]}x{box[3] - box[1]}"
              f"  ink rows {ink_band(L, box)}")
        for side in ("top", "bottom", "left", "right"):
            rows = None
            if side in ("left", "right"):
                a, b = ink_band(L, box)
                rows = [y for y in list(range(box[1] + PROBE + 1, a))
                        + list(range(b + 1, box[3] - PROBE - 1))
                        if box[1] < y < box[3]]
                if not rows:
                    print(f"    {side:6s} no ink-free rows to probe")
                    continue
            pr = probes(L, box, side, rows)
            pk = np.array([p[1] for p in pr])
            off = np.array([p[2] for p in pr])
            out = np.array([p[3] for p in pr])
            print(f"    {side:6s} peak med {np.median(pk):5.1f} min {pk.min():5.1f}"
                  f" max {pk.max():5.1f}  at offset {np.median(off):+.0f}"
                  f"  outside {np.median(out):5.1f}  n={len(pr)}")
            if side in ("top", "bottom"):
                print(f"           along: " + " ".join(f"{v:4.0f}" for v in pk))


if __name__ == "__main__":
    report("mockup", MOCKUP, CARDS_MOCKUP)
    print()
    report("preview", RENDER, CARDS_RENDER)
    if SHOT:
        print()
        report("device", SHOT, CARDS_DEVICE)
