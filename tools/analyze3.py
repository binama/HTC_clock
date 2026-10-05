"""Measure the metallic gradient of the digits and locate the split-flap seam."""
import numpy as np
from PIL import Image

SRC = "\u0418\u0437\u043e\u0431\u0440\u0430\u0436\u0435\u043d\u0438\u0435 ChatGPT 5 \u043e\u043a\u0442. 2026 \u0433., 10_07_27.png"
im = Image.open(SRC).convert("RGB")
a = np.asarray(im).astype(int)
R, G, B = a[:, :, 0], a[:, :, 1], a[:, :, 2]
lum = 0.299 * R + 0.587 * G + 0.114 * B
gold = (lum > 110) & (R - B > 55) & (R > 150)

# digits block
Y0, Y1 = 233, 476
print("== vertical profile of the gold digit block ==")
for y in range(Y0, Y1 + 1, 6):
    row = gold[y]
    xs = np.where(row)[0]
    if len(xs) == 0:
        print(f"  y{y}  (none)")
        continue
    m = xs.mean()
    px = a[y, int(m)]
    print(f"  y{y}  n={len(xs):3d} x[{xs.min()}-{xs.max()}]  meancol #{int(px[0]):02X}{int(px[1]):02X}{int(px[2]):02X}  lum={lum[y, int(m)]:.0f}")

# find the seam: rows where gold coverage drops sharply
cov = gold[Y0:Y1 + 1].sum(axis=1)
print("\n== coverage per row (looking for the split line) ==")
for i, c in enumerate(cov):
    y = Y0 + i
    if y % 3 == 0:
        bar = "#" * min(60, c // 3)
        print(f"  y{y:4d} {c:4d} {bar}")