"""Analyse the real device screenshot proba.jpg: locate the widget and measure it."""
import numpy as np
from PIL import Image

im = Image.open("proba.jpg").convert("RGB")
a = np.asarray(im).astype(int)
H, W, _ = a.shape
R, G, B = a[:, :, 0], a[:, :, 1], a[:, :, 2]
lum = 0.299 * R + 0.587 * G + 0.114 * B

gold = (lum > 110) & (R - B > 55) & (R > 150)
print(f"size {W}x{H}  gold px: {gold.sum()} ({100*gold.sum()/(W*H):.2f}%)")

print("\n== gold row profile ==")
rows = gold.sum(axis=1)
prev = False
start = None
for y in range(H):
    on = rows[y] > 8
    if on and start is None:
        start = y
    elif not on and start is not None:
        if y - start > 2:
            xs = np.where(gold[start:y].any(axis=0))[0]
            print(f"  y {start:4d}-{y-1:4d} ({100*start/H:5.1f}%-{100*(y-1)/H:5.1f}%)  "
                  f"x {xs.min():4d}-{xs.max():4d} ({100*xs.min()/W:5.1f}%-{100*xs.max()/W:5.1f}%)  "
                  f"{int(gold[start:y].sum()):6d}px")
        start = None

print("\n== bright (non-black) bounding box of any content ==")
bright = lum > 22
ys = np.where(brows := bright.any(axis=1))[0]
xs = np.where(bright.any(axis=0))[0]
if len(ys):
    print(f"  y {ys.min()}-{ys.max()}   x {xs.min()}-{xs.max()}")
    print(f"  left margin {xs.min()}px ({100*xs.min()/W:.1f}%)  right margin {W-1-xs.max()}px ({100*(W-1-xs.max())/W:.1f}%)")
    print(f"  top  margin {ys.min()}px ({100*ys.min()/H:.1f}%)  bottom margin {H-1-ys.max()}px ({100*(H-1-ys.max())/H:.1f}%)")

print("\n== colour samples ==")
pts = {
    "screen top-left": (10, 10),
    "far bottom": (W // 2, H - 20),
    "mid screen left edge": (5, H // 2),
    "centre": (W // 2, int(H * 0.10)),
}
for k, (x, y) in pts.items():
    print(f"  {k:24s} ({x:4d},{y:4d}) #{R[y,x]:02X}{G[y,x]:02X}{B[y,x]:02X}")

print("\n== vertical scan through the top area (looking for the seam) ==")
x0, x1 = int(W*0.12), int(W*0.88)
for y in range(0, int(H*0.35), 4):
    seg = gold[y, x0:x1]
    print(f"  y{y:4d} gold={int(seg.sum()):3d} meancol=  "
          f"#{int(R[y,x0:x1].mean()):02X}{int(G[y,x0:x1].mean()):02X}{int(B[y,x0:x1].mean()):02X}")