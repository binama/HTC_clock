#!/usr/bin/env python3
"""Point 4 review tooling: reproducible digit-growth sweep.

Answers the question "how much can the flip-card digits grow before something
else has to give?" without touching the product.

Geometry, measured from the live widget (uiautomator view-bounds of
digit_h_tens at 480 dpi, i.e. 3 px/dp):
  - the digit slot is 227 px wide and 446 px tall;
  - the digit canvas is 196 x 284 px, so fitCenter scales by
    min(227/196, 446/284) = 1.158 -> the WIDTH binds, not the height;
  - the widest glyph in the set is `4` at 175 px, leaving 21 px of margin.

A configuration is (S, DX, DY):
  S   uniform scale of the glyph about the canvas centre (keeps the seam cut
      in the same place);
  DX  horizontal growth of the soft alpha field, px per side;
  DY  vertical growth of the soft alpha field, px per side.

Every enclosed counter (0/4/6/8/9) is guarded: the guard is solved ON the same
alpha>127 threshold the audit reports, and iterated until the measured hole
area actually keeps >= KEEP of its own pre-growth area.

Constraints encoded below (the Point 4 decision):
  - glyph height on the card 63-65 % of the 446 px slot;
  - inter-digit gap >= 5 dp for every pair that a real clock can show
    (hours 00-23, minutes 00-59) AND for the review pair `88`, which no real
    clock shows but which was requested to be checked;
  - counters keep >= 75 % of their area (safe level demonstrated by V2 = 77.9 %);
  - aspect drift reported but not capped: the compromise deliberately pays
    drift to keep the gap.

Usage:
  python3 tools/digit_sweep.py              # sweep + table of the feasible set
  python3 tools/digit_sweep.py --render 1.05 1 9 --out /tmp/dig_v3
                                            # render one config to PNG-free
                                            # lossless WebP files
  python3 tools/digit_sweep.py --render 1.06 2 7 --theme luxury_bright \\
      --out /tmp/dig_bright
                                            # apply the same recipe to another
                                            # bucket so the silhouette matches
Never writes into app/src; --render writes only to --out.
"""
import argparse
import os
import sys

import numpy as np
from PIL import Image
from scipy import ndimage

SRC = "app/src/main/res/drawable-nodpi"
CW, CH = 196, 284          # digit canvas, see gen_digits.py
VIEW_W, VIEW_H = 227.0, 446.0   # live slot, px @3x
SCALE_FIT = min(VIEW_W / CW, VIEW_H / CH)   # 1.158, width binds
DPI = 3.0                  # px per dp on this device

# pairs a real clock can show, as (left digit, right digit)
def real_pairs():
    hrs = {(str(a), str(b)) for a in range(0, 3) for b in range(0, 10) if a * 10 + b <= 23}
    mins = {(str(a), str(b)) for a in range(0, 6) for b in range(0, 10)}
    return sorted(hrs | mins)

PAIRS = real_pairs() + [("8", "8")]     # + the requested non-real review pair

def load(name):
    return np.asarray(Image.open(os.path.join(SRC, name)).convert("RGBA")).astype(np.float64) / 255.0

def warp(a, s):
    """Uniform scale about the canvas centre.

    Resampling goes through premultiplied colour - that is the only way a
    bicubic filter can average a soft edge without dragging the transparent
    pixels through it - but the result is un-multiplied before it is returned.
    Handing premultiplied RGB to recolour() bakes the old alpha into the colour
    of every pixel whose alpha the grow pass raises: gold that stayed
    multiplied by 0.5..0.8 while its alpha went to 1.0. Measured on digit_3,
    undoing it is worth 3 of the 35 luminance levels the whole fix gains
    (mean over ink 125.8 -> 129.1 on the old recolour path, and 0.1 once
    recolour is correct) - which is also how it became clear this was not the
    main cause. The opaque black wedges come from recolour taking the drop
    shadow for ink; that is what the `ink` argument below fixes.
    """
    al = a[:, :, 3]
    pm = np.dstack([a[:, :, :3] * al[..., None], al])
    src = Image.fromarray((pm * 255).round().clip(0, 255).astype(np.uint8), "RGBA")
    inv = 1.0 / s
    cx, cy = (CW - 1) / 2.0, (CH - 1) / 2.0
    out = np.asarray(src.transform((CW, CH), Image.AFFINE,
                                   (inv, 0, cx * (1 - inv), 0, inv, cy * (1 - inv)),
                                   resample=Image.BICUBIC)).astype(np.float64) / 255.0
    al_out = out[:, :, 3]
    rgb = out[:, :, :3] / np.maximum(al_out, 1e-4)[..., None]
    return np.dstack([np.clip(rgb, 0.0, 1.0), al_out])

def counters_of(mask):
    lab, n = ndimage.label(ndimage.binary_fill_holes(mask) & ~mask)
    return [c for i in range(1, n + 1)
            for c in [(lab == i)] if c.sum() >= 20]

def grow(w, dx, dy, keep, thr=127):
    """Grow the soft alpha field by (dx, dy), keeping every counter >= keep."""
    al = w[:, :, 3]
    cut = thr / 255.0
    target = [int(c.sum()) * keep for c in counters_of(al >= cut)]
    depth = 0
    al_new = al
    got = []
    for _ in range(12):
        forb = np.zeros(al.shape, bool)
        if depth:
            se = np.ones((2 * depth + 1, 2 * dx + 1))
            for c in counters_of(al >= cut):
                forb |= ndimage.binary_erosion(c, se)
        al_g = ndimage.grey_dilation(al, size=(2 * dy + 1, 2 * dx + 1))
        soft = ndimage.gaussian_filter(forb.astype(float), 1.0)
        al_new = al_g * (1.0 - soft) + al * soft
        got = counters_of(al_new >= cut)
        if len(got) != len(target) or all(g.sum() >= t for g, t in zip(got, target)):
            return al_new, got, target
        depth += 1
    return al_new, got, target

def recolour(w, al_new, ink=None):
    """Give the newly exposed rim the colour of the nearest original ink pixel.

    Two limits, each learned from an artifact it was missing:

      `ink` says which pixels are actually glyph body. Without it the test is
      "alpha >= 0.5" on the whole canvas, and the canvas the generator hands
      over already has the blurred black drop shadow and the warm halo
      composited under the glyph - so a shadow pixel counts as ink, and a grown
      pixel whose nearest "ink" neighbour happens to be shadow is painted
      (0,0,0) at alpha 1.0. On seven of the ten Luxury digits that is a hard
      black wedge over the terminals; digit_3_luxury lost its whole left side
      to it.

      Only pixels that were not ink before are touched. The grow pass raises
      alpha well inside the body as well as at the silhouette, and repainting
      those too replaced the bevel and the specular band with the flat colour
      of whatever ink pixel happened to be nearest - gold tabs sticking out of
      the terminals of 1, 3 and 6.
    """
    al = w[:, :, 3]
    solid = al >= 0.5 if ink is None else ink >= 0.98
    _, idx = ndimage.distance_transform_edt(~solid, return_indices=True)
    base = np.dstack([w[:, :, :3], np.ones_like(al)])[idx[0], idx[1]]
    rim = (al_new > al + 0.02) & ~solid
    rgb = np.where(rim[..., None], base[:, :, :3], w[:, :, :3])
    return np.dstack([np.clip(rgb, 0, 1), al_new])

def bbox(al, thr=8):
    ys, xs = np.where(al * 255 > thr)
    return int(xs.max() + 1 - xs.min()), int(ys.max() + 1 - ys.min())

DIGITS = sorted(f for f in os.listdir(SRC)
                if f.startswith("digit_") and f.endswith("_luxury.webp"))
NAME = {f[6]: f for f in DIGITS}          # '0' -> digit_0_luxury.webp

def evaluate(s, dx, dy, keep=0.70):
    """Full per-digit evaluation of one configuration."""
    ws, hs, drift, keep_min = {}, {}, {}, {}
    base = {d: bbox(load(NAME[d])[:, :, 3]) for d in NAME}
    for d in NAME:
        w = warp(load(NAME[d]), s)
        al_new, got, _ = grow(w, dx, dy, keep)
        wh = bbox(al_new)
        ws[d], hs[d] = wh
        drift[d] = (wh[1] / wh[0]) / (base[d][1] / base[d][0]) - 1
        m = w[:, :, 3] * 255 > 127
        b = [c.sum() for c in counters_of(m)]
        if b:
            g = sorted([c.sum() for c in got], reverse=True)
            b = sorted(b, reverse=True)
            keep_min[d] = min(x / y for x, y in zip(g, b))
    # gap between the two glyphs of a pair, on screen, in dp
    def gap(pair):
        wsum = (ws[pair[0]] + ws[pair[1]]) * SCALE_FIT
        return (2 * VIEW_W - wsum) / DPI
    gaps = {p: gap(p) for p in PAIRS}
    return dict(ws=ws, hs=hs, drift=drift, keep=keep_min, gaps=gaps)

def height_pct(hs):
    return min(hs.values()) * SCALE_FIT / VIEW_H * 100, max(hs.values()) * SCALE_FIT / VIEW_H * 100

def feasible(res, h_lo=63.0, h_hi=65.0, gap_dp=5.0, keep_floor=0.75):
    lo, hi = height_pct(res["hs"])
    return (h_lo <= lo and hi <= h_hi
            and min(res["gaps"].values()) >= gap_dp
            and (not res["keep"] or min(res["keep"].values()) >= keep_floor))

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--render", nargs=3, metavar=("S", "DX", "DY"))
    ap.add_argument("--out", default="/tmp/dig_render")
    ap.add_argument("--theme", default="luxury",
                    help="digit set to grow, as the asset suffix. Anything "
                         "gen_digits.py can emit works, so the bright bucket "
                         "gets the identical S/DX/DY recipe.")
    ap.add_argument("--h-hi", type=float, default=65.0)
    ap.add_argument("--gap", type=float, default=5.0)
    ap.add_argument("--keep", type=float, default=0.75)
    args = ap.parse_args()

    if args.render:
        s, dx, dy = float(args.render[0]), int(args.render[1]), int(args.render[2])
        os.makedirs(args.out, exist_ok=True)
        files = sorted(f for f in os.listdir(SRC)
                       if f.startswith("digit_") and f.endswith(f"_{args.theme}.webp"))
        print(f"render theme={args.theme} S={s} DX={dx} DY={dy} -> {args.out} "
              f"({len(files)} digits)")
        for f in files:
            w = warp(load(f), s)
            al_new, got, _ = grow(w, dx, dy, 0.70)
            out = recolour(w, al_new)
            img = Image.fromarray((out * 255).round().clip(0, 255).astype(np.uint8), "RGBA")
            img.save(os.path.join(args.out, f), "WEBP", lossless=True, quality=100, method=6)
            wh = bbox(al_new)
            kp = [round(100 * c.sum() / b.sum()) for c, b in
                  zip(sorted(got, key=lambda c: -c.sum()),
                      sorted(counters_of(warp(load(f), s)[:, :, 3] * 255 > 127),
                             key=lambda c: -c.sum()))]
            print(f"  {f:22s} {wh[0]:3d} x {wh[1]:3d}  {wh[1]*SCALE_FIT/VIEW_H*100:5.1f} %  "
                  f"counters kept {kp or '-'}")
        return

    print(f"fitCenter scale {SCALE_FIT:.4f} (width binds); pairs checked: "
          f"{len(PAIRS)} (incl. non-real 88)")
    rows = []
    for s in np.arange(1.00, 1.141, 0.01):
        for dx in range(0, 5):
            for dy in range(0, 13):
                res = evaluate(round(float(s), 2), dx, dy)
                rows.append((round(float(s), 2), dx, dy, res))
    ok = [r for r in rows if feasible(r[3], gap_dp=args.gap, keep_floor=args.keep)]
    ok.sort(key=lambda r: -height_pct(r[3]["hs"])[1])
    print(f"\n{len(rows)} configurations evaluated; {len(ok)} feasible under "
          f"h 63-{args.h_hi:.0f} %, gap >= {args.gap} dp, keep >= {args.keep*100:.0f} %\n")
    print(f"{'S':>5} {'DX':>3} {'DY':>3} {'height %':>11} {'worst gap dp':>13} "
          f"{'drift %':>8} {'keep %':>7}   worst real pair")
    for s, dx, dy, res in ok[:15]:
        lo, hi = height_pct(res["hs"])
        worst = min(res["gaps"], key=lambda p: res["gaps"][p])
        print(f"{s:5.2f} {dx:3d} {dy:3d} {lo:5.1f}-{hi:5.1f} {res['gaps'][worst]:13.1f} "
              f"{100*max(res['drift'].values()):8.1f} {100*min(res['keep'].values()):7.1f}   "
              f"{worst[0]}{worst[1]}")

if __name__ == "__main__":
    main()
