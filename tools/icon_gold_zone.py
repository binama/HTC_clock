"""Gold share of the weather icons, by zone, on one rule applied to both sides.

Why this tool exists: `ic_partly` has been carried as a Stage 4 tail on the
strength of "70.4 % gold against the mockup's 49.8 %". That comparison mixed two
different ink definitions and, worse, read the wrong colour channel.

The .webp assets store STRAIGHT alpha. A halo pixel at alpha 6 still holds its
raw RGB, which for these icons is hot gold (measured mean over alpha<10:
233,227,72). Scoring `lum > 110 & R-B > 55 & R > 150` on raw RGB therefore calls
an almost invisible pixel bright gold - 89.5 % of the alpha<10 pixels of
`ic_partly` pass that test. Composited the way the launcher actually draws it,
over the dark card, the same pixels are dim and fail.

So the ink rule has to be the reference's rule, applied after compositing:
  composite over black, ink = lum > INK_LUM, gold = lum > 110 & R-B > 55 & R > 150.
Under that rule the reference crop reproduces its own recorded numbers
(49.9 % / R-B 93 against 49.8 % / 92.9), which is what makes the two sides
comparable at all.

Zones: the ink bounding box split at its vertical midpoint, sun half above and
cloud half below, because a single whole-icon number is what hid the original
error.

Usage:
  python3 tools/icon_gold_zone.py                      # every ic_*.webp
  python3 tools/icon_gold_zone.py ic_partly ic_rain    # a subset
  python3 tools/icon_gold_zone.py --raw-alpha-rule     # the old, wrong rule

Never writes anything.
"""
import os
import sys

import numpy as np
from PIL import Image

SRC = "app/src/main/res/drawable-nodpi"
REF_CROP = "docs/review/icons/reference_mockup_icon.png"

INK_LUM = 60            # the reference's own ink rule
GOLD_LUM, GOLD_RB, GOLD_R = 110, 55, 150   # as in analyze2.py

# Measured on the reference box in docs/review/icons/warm_palette.md.
REFERENCE = {"whole": 49.8, "sun": 72.3, "cloud": 36.0, "rb": 92.9}


def zones(rgb, ink):
    """Gold share and mean R-B for the whole ink and for each vertical half."""
    R, G, B = rgb[:, :, 0], rgb[:, :, 1], rgb[:, :, 2]
    lum = 0.299 * R + 0.587 * G + 0.114 * B
    gold = ink & (lum > GOLD_LUM) & ((R - B) > GOLD_RB) & (R > GOLD_R)
    if not ink.any():
        return None
    ys, _ = np.where(ink)
    mid = (ys.min() + ys.max()) // 2
    above = (np.arange(ink.shape[0]) <= mid)[:, None]
    res = {}
    for name, mask in (("whole", ink), ("sun", ink & above), ("cloud", ink & ~above)):
        n = int(mask.sum())
        res[name] = None if n == 0 else dict(
            share=100.0 * int((gold & mask).sum()) / n,
            rb=float((R - B)[mask].mean()),
        )
    res["ink_pct"] = 100.0 * int(ink.sum()) / ink.size
    return res


def lum(rgb):
    return 0.299 * rgb[:, :, 0] + 0.587 * rgb[:, :, 1] + 0.114 * rgb[:, :, 2]


def icon(path, raw=False):
    a = np.asarray(Image.open(path).convert("RGBA")).astype(np.float64)
    alpha = a[:, :, 3:4] / 255.0
    if raw:          # the old rule: uncomposited RGB, alpha used only as ink
        return zones(a[:, :, :3].astype(np.int32), a[:, :, 3] > round(0.08 * 255))
    rgb = (a[:, :, :3] * alpha).astype(np.int32)   # over black, as the launcher draws it
    return zones(rgb, lum(rgb) > INK_LUM)


def ref(path):
    a = np.asarray(Image.open(path).convert("RGB")).astype(np.int32)
    return zones(a, lum(a) > INK_LUM)


def cell(z):
    return " " * 15 if z is None else f"{z['share']:6.1f}% {z['rb']:5.0f}   "


def main():
    raw = "--raw-alpha-rule" in sys.argv
    names = [x for x in sys.argv[1:] if not x.startswith("--")] or sorted(
        f[:-5] for f in os.listdir(SRC) if f.startswith("ic_") and f.endswith(".webp"))
    print("RAW RGB, ink = alpha > 0.08 (the old rule, kept to reproduce the bad number)"
          if raw else
          f"composited over black, ink = lum > {INK_LUM} (same rule as the reference)")
    print(f"{'icon':<20}{'ink %':>7}   {'whole':<15}{'sun half':<15}{'cloud half':<15}")
    print("-" * 82)
    for n in names:
        z = icon(os.path.join(SRC, n + ".webp"), raw)
        print(f"{n:<20}{z['ink_pct']:6.1f}%   {cell(z['whole'])}{cell(z['sun'])}{cell(z['cloud'])}")
    print("-" * 82)
    if os.path.exists(REF_CROP) and not raw:
        z = ref(REF_CROP)
        print(f"{'reference crop':<20}{z['ink_pct']:6.1f}%   "
              f"{cell(z['whole'])}{cell(z['sun'])}{cell(z['cloud'])}")
    print(f"{'reference recorded':<20}{'':>7}   {REFERENCE['whole']:6.1f}% {REFERENCE['rb']:5.0f}   "
          f"{REFERENCE['sun']:6.1f}%        -   {REFERENCE['cloud']:6.1f}%        -")


if __name__ == "__main__":
    main()
