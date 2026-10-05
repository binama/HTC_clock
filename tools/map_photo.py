"""Coarse colour map of proba.jpg so the screen layout can be read without viewing it."""
import numpy as np
from PIL import Image

im = Image.open("proba.jpg").convert("RGB")
W, H = im.size

KEY = [
    ("#000000", "black"),
    ("#0A0908", "near_blk"),
    ("#141210", "dk_grey"),
    ("#1D1B17", "panel"),
    ("#2A2724", "md_grey"),
    ("#3A3733", "lt_grey"),
    ("#6B6A66", "grey"),
    ("#9C7B4F", "gold_dim"),
    ("#D6A84B", "gold"),
    ("#F2D58A", "gold_lt"),
    ("#F1ECE1", "white"),
]
KEYRGB = [((int(k[1:3], 16), int(k[3:5], 16), int(k[5:7], 16)), n) for k, n in KEY]


def classify(rgb):
    best, bd = None, 1e9
    for (kr, kg, kb), n in KEYRGB:
        d = sum((rgb[i] - [kr, kg, kb][i]) ** 2 for i in range(3))
        if d < bd:
            bd, best = d, n
    return best


COLS, ROWS = 72, 90
print("    " + "".join(str((c * 10 // COLS) % 10) for c in range(COLS)))
for r in range(ROWS):
    y0, y1 = r * H // ROWS, (r + 1) * H // ROWS
    row = []
    for c in range(COLS):
        x0, x1 = c * W // COLS, (c + 1) * W // COLS
        cell = im.crop((x0, y0, x1, y1))
        px = list(cell.getdata())
        avg = tuple(sum(p[i] for p in px) // len(px) for i in range(3))
        mx = max(max(p) for p in px)
        name = classify(avg)
        # promote a cell if it contains anything clearly bright (text/icons)
        if mx > 170 and name in ("black", "near_blk", "dk_grey", "panel"):
            name = "gold" if avg[0] - avg[2] > 35 else "white"
        elif mx > 110 and name in ("black", "near_blk"):
            name = "gold_dim"
        row.append(name)
    out, prev, n = [], None, 0
    for nme in row:
        if nme == prev:
            n += 1
        else:
            if prev is not None:
                out.append(f"{prev}{n}")
            prev, n = nme, 1
    out.append(f"{prev}{n}")
    print(f"{r:3d} " + "".join(out))