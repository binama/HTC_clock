"""Hero-sized weather art for the Compose app — same artwork, more pixels.

Why this exists separately: the widget's `ic_*` set is 256 px in
`drawable-nodpi`. On the POCO X6 Pro (~480 dpi) the Home hero draws at 104 dp,
which is ~312 device px, so the shipped art was being upscaled and read soft —
`ic_overcast` and `ic_partly` most of all.

This script re-renders the *identical* artwork at 512 px so the app downscales
instead. Nothing about the drawing is reinterpreted: it imports the frozen
generator and only raises the raster size. The per-function RNG seeds
(`random.Random(17/29/41)`) are fixed inside those functions, so the shapes come
out the same, not merely similar.

The widget's files are not written, not resized and not re-encoded — they stay
byte-identical. Output names are prefixed `weather_hero_` for exactly that
reason, and the assertion below makes an accidental collision fail loudly.

Run from the repository root:

    python3 tools/gen_weather_hero_icons.py
"""
import gc
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import gen_weather_icons as base  # noqa: E402
import numpy as np  # noqa: E402
from PIL import Image  # noqa: E402

HERO_SIZE = 512
PREFIX = "weather_hero_"
OUT = "app/src/main/res/drawable-nodpi"


def main():
    # The icon functions read S / SIZE as module globals at call time, so
    # raising them here re-renders the same vectors at the new resolution.
    base.SIZE = HERO_SIZE
    base.S = HERO_SIZE * base.SS

    os.makedirs(OUT, exist_ok=True)
    for name, fn in base.ICONS.items():
        target = f"{PREFIX}{name.removeprefix('ic_')}.webp"
        assert not target.startswith("ic_"), f"refusing to touch widget asset {target}"
        im = fn().resize((HERO_SIZE, HERO_SIZE), Image.LANCZOS)
        im.save(os.path.join(OUT, target), "WEBP", lossless=True, quality=100, method=6)
        coverage = 100 * (np.asarray(im)[:, :, 3] > 8).mean()
        print(f"  {target}  {im.size[0]}x{im.size[1]}  coverage={coverage:.1f}%")
        del im
        gc.collect()

    print(f"hero icons -> {OUT} (widget ic_* untouched)")


if __name__ == "__main__":
    main()
