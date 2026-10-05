"""Focused structure analysis of the mockup: locate flip cards, digits, and sample exact colours."""
import numpy as np
from PIL import Image

SRC = "\u0418\u0437\u043e\u0431\u0440\u0430\u0436\u0435\u043d\u0438\u0435 ChatGPT 5 \u043e\u043a\u0442. 2026 \u0433., 10_07_27.png"

im = Image.open(SRC).convert("RGB")
a = np.asarray(im).astype(int)
H, W, _ = a.shape
R, G, B = a[:, :, 0], a[:, :, 1], a[:, :, 2]
lum = 0.299 * R + 0.587 * G + 0.114 * B

# bright metallic gold: bright, warm, R clearly above B
gold = (lum > 110) & (R - B > 55) & (R > 150)
# near-white highlights
white = (lum > 200) & (R - B < 60)
print(f"gold px: {gold.sum()}  white px: {white.sum()}  ({100*gold.sum()/(W*H):.2f}%)")

def blocks(mask, min_px, axis_gap=6):
    """Find contiguous row bands (and their x extents) that hold real content."""
    counts = mask.sum(axis=1)
    rows = counts > min_px
    out, start = [], None
    for y, v in enumerate(rows):
        if v and start is None:
            start = y
        elif not v and start is not None:
            out.append((start, y - 1))
            start = None
    if start is not None:
        out.append((start, H - 1))
    merged = []
    for s, e in out:
        if merged and s - merged[-1][1] <= axis_gap:
            merged[-1] = (merged[-1][0], e)
        else:
            merged.append((s, e))
    res = []
    for s, e in merged:
        seg = mask[s:e + 1]
        xs = np.where(seg.any(axis=0))[0]
        if len(xs) == 0:
            continue
        res.append((s, e, xs.min(), xs.max(), int(seg.sum())))
    return res

print("\n== GOLD text blocks (y0,y1,x0,x1,px)  [y scaled to 1.0 of height] ==")
for s, e, x0, x1, n in blocks(gold, 25):
    print(f"  y {s:4d}-{e:4d} ({100*s/H:5.1f}%-{100*e/H:5.1f}%)  x {x0:4d}-{x1:4d} "
          f"({100*x0/W:5.1f}%-{100*x1/W:5.1f}%)  {n:6d}px")

print("\n== overall luminance bands ==")
b = blocks(lum > 40, 60, 4)
for s, e, x0, x1, n in b:
    print(f"  y {s:4d}-{e:4d} ({100*s/H:5.1f}%-{100*e/H:5.1f}%)  x {x0:4d}-{x1:4d}")

print("\n== exact samples ==")
pts = {
    "outer corner bg": (20, 20), "top centre": (470, 30),
    "card1 left half": (200, 400), "card1 mid-left": (120, 420),
    "card2 mid": (620, 420), "gap between cards": (455, 400),
    "below digits": (470, 700), "bottom area": (470, 1500),
}
for k, (x, y) in pts.items():
    print(f"  {k:22s} ({x:4d},{y:4d}) #{R[y,x]:02X}{G[y,x]:02X}{B[y,x]:02X}")

print("\n== gold pixel colour distribution ==")
gp = a[gold]
if len(gp):
    q = (gp // 16 * 16)
    from collections import Counter
    for c, n in Counter(map(tuple, q)).most_common(10):
        print(f"  #{c[0]:02X}{c[1]:02X}{c[2]:02X} {n:6d}")

print("\n== card edges: scan row y=420 for colour transitions ==")
y = 420
prev, seg = None, 0
for x in range(W):
    c = (R[y, x], G[y, x], B[y, x])
    q = c[0] // 12, c[1] // 12, c[2] // 12
    if q != prev:
        if prev is not None and seg > 6:
            print(f"   x {x - seg:4d}-{x:4d}  #{a[y, x-seg][0]:02X}{a[y, x-seg][1]:02X}{a[y, x-seg][2]:02X}")
        prev, seg = q, 1
    else:
        seg += 1