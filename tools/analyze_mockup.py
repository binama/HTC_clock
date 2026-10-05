"""Analyse the reference mockup PNG: extract palette + layout structure as a coarse ASCII map."""
from PIL import Image
from collections import Counter

SRC = "\u0418\u0437\u043e\u0431\u0440\u0430\u0436\u0435\u043d\u0438\u0435 ChatGPT 5 \u043e\u043a\u0442. 2026 \u0433., 10_07_27.png"

# Palette anchors from spec section 3
KEY = [
    ("#000000", "black"),
    ("#10100F", "panel"),
    ("#181714", "bg2"),
    ("#24221E", "grey"),
    ("#D6A84B", "gold"),
    ("#F2D58A", "gold_lt"),
    ("#FFD978", "gold_hi"),
    ("#F1ECE1", "white"),
]

KEY_RGBA = [((int(k[1:3], 16), int(k[3:5], 16), int(k[5:7], 16)), n) for k, n in KEY]


def nearest(rgb):
    best, bestd = None, 1e9
    for (kr, kg, kb), name in KEY_RGBA:
        d = (rgb[0] - kr) ** 2 + (rgb[1] - kg) ** 2 + (rgb[2] - kb) ** 2
        if d < bestd:
            bestd, best = d, name
    return best, bestd


im = Image.open(SRC).convert("RGB")
W, H = im.size
print("size:", W, "H")

# ---- top colour histogram (quantised) ----
q = im.quantize(colors=12, method=Image.MEDIANCUT).convert("RGB")
cnt = Counter(q.getdata())
print("\n== dominant colours ==")
for c, n in cnt.most_common(12):
    print(f"  #{c[0]:02X}{c[1]:02X}{c[2]:02X}  {100.0*n/(W*H):5.2f}%")

# ---- ASCII layout map ----
COLS, ROWS = 58, 78
print("\n== layout map (each cell = nearest key palette colour) ==")
print("    " + "".join(str((c * 10 // COLS) % 10) for c in range(COLS)))
for r in range(ROWS):
    y0, y1 = r * H // ROWS, (r + 1) * H // ROWS
    row = []
    for c in range(COLS):
        x0, x1 = c * W // COLS, (c + 1) * W // COLS
        cell = im.crop((x0, y0, x1, y1))
        px = list(cell.getdata())
        # average then classify, but keep bright outliers (digits) visible
        avg = tuple(sum(p[i] for p in px) // len(px) for i in range(3))
        name, dist = nearest(avg)
        brite = max(avg)
        if brite > 200 and name in ("black", "panel", "bg2"):
            name = "white" if brite > 235 else "gold_hi"
        row.append(name)
    # compress runs
    out, prev, n = [], None, 0
    for nme in row:
        if nme == prev:
            n += 1
        else:
            if prev is not None:
                out.append(f"{prev[0]}{n}")
            prev, n = nme, 1
    out.append(f"{prev[0]}{n}")
    print(f"{r:3d} " + "".join(out))

# ---- find gold regions (digits) bounding boxes ----
print("\n== gold mask rows (count of gold-ish px per row band) ==")
import numpy as np
a = np.asarray(im).astype(int)
goldish = (a[:, :, 0] > 120) & (a[:, :, 0] > a[:, :, 2] + 40) & (a[:, :, 1] > a[:, :, 2])
bands = goldish.sum(axis=1)
ys = np.where(bands > 0)[0]
if len(ys):
    print("  gold y-range:", ys.min(), ys.max(), "of", H)
    # column profile within that range
    cols = goldish[ys.min():ys.max() + 1].sum(axis=0)
    xs = np.where(cols > 0)[0]
    print("  gold x-range:", xs.min(), xs.max(), "of", W)
    # print 20 row bands with gold density
    step = len(ys) // 20 or 1
    prof = []
    for i, y in enumerate(range(ys.min(), ys.max() + 1, step)):
        seg = goldish[y:y + step]
        c = seg.sum()
        if c:
            xs2 = np.where(seg.any(axis=0))[0]
            prof.append(f"y={y}:{c}px x[{xs2.min()}-{xs2.max()}]")
    for p in prof:
        print("   ", p)