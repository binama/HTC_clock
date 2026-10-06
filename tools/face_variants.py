#!/usr/bin/env python3
"""Point 1 preview: card-face variants on top of the accepted C-final seam.

Face field = spec vertical gradient, then optionally:
  top light  - a bright band at the card top (mockup r0 ~45 vs our 28),
               cosine falloff over the upper ~30% of the card;
  recovery   - the face brightens again below the seam (mockup r4 ~25-34);
  mottle     - a few large soft blobs, +-5% of face brightness (mockup field
               varies 22..34 within one row);
  grain      - soft structured speckle, hf std ~8, blob scale ~3 px
               (mockup autocorrelation 0.44 - soft blobs, not pixel noise).

The seam (C-final: valley + shadows + band + softened joint) is applied on top
of every variant exactly as accepted in Point 5, so the sheet answers the two
questions: does the new face conflict with valley/seam, and does it hurt digit
legibility.
"""
import numpy as np
from PIL import Image
from scipy import ndimage

SLOT_W, SLOT_H = 227, 446
PXDP = 3.0
MID = SLOT_H // 2

FACE_TOP, FACE_MID, FACE_BOT = (29,27,22), (23,22,17), (16,15,13)
SEAM_DARK  = (6,5,4)
SEAM_GOLD  = (196,158,84)     # C-final softened joint, primary row
SEAM_GOLD_SOFT = (112,90,49)  # C-final second row (55%)

def face_column(h=SLOT_H):
    col = np.zeros((h, 3), float)
    for y in range(h):
        t = y / (h - 1)
        if t < 0.5:
            a, b, u = FACE_TOP, FACE_MID, t / 0.5
        else:
            a, b, u = FACE_MID, FACE_BOT, (t - 0.5) / 0.5
        col[y] = [a[i] + (b[i] - a[i]) * u for i in range(3)]
    return col

def top_light(field, peak=1.55, reach=0.30):
    """Brighten the top of the card, cosine falloff, mockup r0 ~45 vs base 28."""
    h = field.shape[0]
    for y in range(h):
        t = y / (h * reach)
        if t < 1.0:
            field[y] *= 1.0 + (peak - 1.0) * 0.5 * (1 + np.cos(np.pi * t))
    return field

def lower_recovery(field, peak=1.22, centre=0.62, reach=0.22):
    """Below-seam recovery band: face rises to ~peak around centre*height."""
    h = field.shape[0]
    for y in range(h):
        t = abs((y / h) - centre) / reach
        if t < 1.0:
            field[y] *= 1.0 + (peak - 1.0) * 0.5 * (1 + np.cos(np.pi * t))
    return field

def mottle(field, amp=0.06, seed=7):
    """A few large soft blobs, +-amp of local brightness."""
    rng = np.random.default_rng(seed)
    h, w = field.shape[:2]
    acc = np.zeros((h, w), float)
    for _ in range(6):
        cy, cx = rng.integers(0, h), rng.integers(0, w)
        r = rng.integers(60, 130)
        sign = 1.0 if rng.random() < 0.5 else -1.0
        ys, xs = np.mgrid[0:h, 0:w]
        d = np.sqrt((ys - cy) ** 2 + (xs - cx) ** 2)
        acc += sign * 0.5 * (1 + np.cos(np.pi * np.clip(d / r, 0, 1)))
    acc /= np.abs(acc).max()
    field *= (1.0 + amp * acc)[..., None]
    return field

def grain_tile(std=7.0, size=128, sigma=1.4, seed=11):
    """Soft structured speckle: gaussian-blurred noise, tileable-ish."""
    rng = np.random.default_rng(seed)
    n = rng.normal(0, std, (size, size))
    n = ndimage.gaussian_filter(n, sigma)
    n = n / n.std() * std
    # mirror-tile to avoid visible seams
    tile = np.block([[n, n[:, ::-1]], [n[::-1, :], n[::-1, ::-1]]])[:size, :size]
    return tile

def apply_grain(field, std=6.0, seed=11):
    h, w = field.shape[:2]
    tile = grain_tile(std, seed=seed)
    reps_y = -(-h // tile.shape[0]); reps_x = -(-w // tile.shape[1])
    big = np.tile(tile, (reps_y, reps_x))[:h, :w]
    return field + big[..., None]

def apply_seam_cfinal(field):
    """The accepted Point 5 seam: valley + shadows + band + two-row joint."""
    h, w = field.shape[:2]
    band = 13; half = band // 2
    # valley (cosine, 84 px half width, 45%)
    for y in range(h):
        dist = abs(y - MID)
        if dist < 84:
            t = 0.5 * (1 + np.cos(np.pi * dist / 84.0))
            field[y] *= 1.0 - 0.45 * t
    # soft shadows
    for dy in (-1, 1):
        for k in (1, 2):
            a = 0.35 * (1.0 - (k - 0.5) / 2)
            y = MID + dy * (half + k)
            field[y] *= 1.0 - a
    # band
    for y in range(MID - half, MID + half + 1):
        field[y] = SEAM_DARK
    # joint rows: MID full, MID+1 at 55%
    field[MID] = SEAM_GOLD
    field[MID + 1] = [g * 0.55 + s * 0.45 for g, s in zip(SEAM_GOLD, SEAM_DARK)]
    return field

VARIANTS = {
    "CURRENT":  dict(),
    "L1 LIGHT": dict(top_light=True),
    "L2 MOTTLE": dict(top_light=True, recovery=True, mottle=True),
    "L3 GRAIN": dict(top_light=True, recovery=True, mottle=True, grain=True),
    "L2.5": dict(top_light=True, recovery=True, mottle=True, grain=0.25),
}

def render_face(name, w=SLOT_W, h=SLOT_H, with_seam=True):
    col = face_column(h)
    field = np.repeat(col[:, None, :], w, axis=1).astype(float)
    kw = VARIANTS[name]
    if kw.get("top_light"):
        field = top_light(field)
    if kw.get("recovery"):
        field = lower_recovery(field)
    if kw.get("mottle"):
        field = mottle(field)
    if kw.get("grain"):
        g = kw["grain"]
        field = apply_grain(field, std=6.0 * (g if isinstance(g, float) else 1.0))
    if with_seam:
        field = apply_seam_cfinal(field)
    return field.clip(0, 255).astype(np.uint8)

if __name__ == "__main__":
    import os, sys
    out = sys.argv[1] if len(sys.argv) > 1 else "/tmp/facev"
    os.makedirs(out, exist_ok=True)
    for name in VARIANTS:
        Image.fromarray(render_face(name)).save(f"{out}/card_{name.replace(' ','_')}.png")
        print(name, "rendered")
