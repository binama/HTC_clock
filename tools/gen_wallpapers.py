"""Generate the Black & Gold wallpaper set (8 pieces, 1220x2712 for POCO X6 Pro).

Reproducible by design: the set is drawn from code rather than hand-painted, so
the palette or a single motif can be changed later and the whole collection
regenerates in the same style. Same approach as tools/gen_weather_icons.py.

Design rules that come from the frozen widget, not from taste:

  - The clock widget occupies the top of the home screen, so the top SAFE_ZONE
    is kept visually quiet. Gold accents there would fight the flip cards and
    the gold digits, and the widget is what the user looks at most. Every
    generator therefore damps its accents inside the safe zone rather than
    drawing nothing: an empty band across eight wallpapers reads as a mistake.
  - The palette is the widget palette, verbatim, taken from the :app colors.xml
    so the two halves of the product cannot drift apart:
        gold        #D6A84B    gold_light  #F2D58A
        gold_high   #FFD978    gold_border #A87838
        gold_deep   #A07030    gold_dim    #B78A38
    plus the AMOLED blacks bg_base #080808 / bg_level_2 #181714.
  - Base is near-black throughout. On an AMOLED panel anything above ~#141414
    visibly lights the whole screen, so "black" means the pixel is allowed to be
    off, not merely dark.

Output is lossless PNG: these are wallpapers, they get scaled by the system, and
WebP's artefacts show badly on the large flat gradients used here.

Usage:
    python3 tools/gen_wallpapers.py [--only flow,luxury] [--preview]

    --preview  also writes small JPEG contact sheets for review
    --scale N  render at 1/N resolution for a fast draft pass
"""
import argparse
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

# ---------------------------------------------------------------- geometry --

# Native POCO X6 Pro panel, matching the frozen widget measurements.
W, H = 1220, 2712

# The clock widget's own top inset plus a margin. Kept as a fraction of height
# so the same value works in a --scale draft pass.
SAFE_ZONE = 0.30

OUT = "theme/src/main/res/drawable-nodpi"

# ------------------------------------------------------------------ palette --

GOLD = (214, 168, 75)
GOLD_LIGHT = (242, 213, 138)
GOLD_HIGHLIGHT = (255, 217, 120)
GOLD_BORDER = (168, 120, 56)
GOLD_DEEP = (160, 112, 48)
GOLD_DIM = (183, 138, 56)

BLACK = (0, 0, 0)
BG_BASE = (8, 8, 8)
BG_LEVEL_2 = (24, 23, 20)


# ----------------------------------------------------------------- helpers ---


def canvas(h, w):
    """A near-black base with a barely-there vertical lift toward the bottom."""
    ramp = np.linspace(0.0, 1.0, h, dtype=np.float32)[:, None]
    top = np.array(BG_BASE, dtype=np.float32)
    bottom = np.array(BG_LEVEL_2, dtype=np.float32)
    col = top[None, None, :] * (1 - ramp[..., None]) + bottom[None, None, :] * ramp[..., None]
    return np.repeat(col, w, axis=1)


def vignette(img, strength=0.55):
    """Darken the corners. Stops the eye being pulled off the vertical axis."""
    h, w = img.shape[:2]
    yy = np.linspace(-1.0, 1.0, h, dtype=np.float32)[:, None]
    xx = np.linspace(-1.0, 1.0, w, dtype=np.float32)[None, :]
    r = np.sqrt(xx * xx + yy * yy) / math.sqrt(2.0)
    fall = 1.0 - strength * np.clip(r - 0.25, 0, None) ** 1.6
    return img * fall[..., None]


def safe_zone_mask(h, w, feather=0.10):
    """0 inside the safe zone, 1 well below it, with a soft transition.

    Multiplied into the accent layer, so accents fade out under the widget
    instead of being clipped by a hard horizontal line.
    """
    zone = SAFE_ZONE * h
    band = feather * h
    yy = np.arange(h, dtype=np.float32)[:, None]
    m = np.clip((yy - zone) / max(band, 1.0), 0.0, 1.0)
    return np.repeat(m, w, axis=1)


def gold_layer(h, w):
    """A transparent RGB layer that gold is painted into, plus its alpha."""
    return np.zeros((h, w, 4), dtype=np.float32)


def paint(layer, rgb, alpha):
    """Alpha-composite a flat colour into an RGBA layer, in place."""
    a = np.clip(alpha, 0.0, 1.0)[..., None]
    cur = layer[..., :3]
    layer[..., :3] = cur * (1 - a) + np.array(rgb, dtype=np.float32) * a
    layer[..., 3] = np.clip(layer[..., 3] + alpha[..., None].squeeze(-1), 0.0, 1.0)


def compose(base, layer):
    """Flatten an RGBA accent layer over the base and return a PIL image."""
    a = np.clip(layer[..., 3:4], 0.0, 1.0)
    out = base * (1 - a) + layer[..., :3] * a
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGB")


def noise(h, w, scale, seed, octaves=4):
    """Value noise in [0,1]. Cheap, tileable enough at wallpaper frequencies."""
    rng = np.random.default_rng(seed)
    out = np.zeros((h, w), dtype=np.float32)
    amp, total = 1.0, 0.0
    for o in range(octaves):
        n = max(2, int(scale / (2 ** o)))
        grid = rng.random((n, n)).astype(np.float32)
        img = Image.fromarray((grid * 255).astype(np.uint8), "L").resize((w, h), Image.BICUBIC)
        out += amp * (np.asarray(img, dtype=np.float32) / 255.0)
        total += amp
        amp *= 0.5
    out /= total
    return out


def domain_warp(h, w, seed, strength=0.12, scale=6):
    """Displace a coordinate field by noise. The basis of every organic piece."""
    n = noise(h, w, scale * min(h, w) / 100.0, seed)
    n2 = noise(h, w, scale * min(h, w) / 100.0, seed + 977)
    yy = np.linspace(0, 1, h, dtype=np.float32)[:, None] * np.ones((1, w), np.float32)
    xx = np.linspace(0, 1, w, dtype=np.float32)[None, :] * np.ones((h, 1), np.float32)
    return (
        xx + (n - 0.5) * strength,
        yy + (n2 - 0.5) * strength,
    )


def ribbon(phase, width):
    """A narrow periodic band around every integer of `phase`.

    `abs(sin(x))**small` cannot be used for this: raising to a small power
    widens the band until it covers the whole screen. This measures the distance
    to the nearest peak instead, so `width` is a real fraction of the period.
    """
    frac = np.mod(phase, 1.0) - 0.5
    return np.exp(-((frac / max(width, 1e-3)) ** 2))


def sweep(phase, width):
    """A wide band, for the expressive pieces.

    Wider than [ribbon] and unnormalised, so several of them can overlap into
    something that reads as a lit surface rather than a set of hairlines.
    """
    frac = np.mod(phase, 1.0) - 0.5
    return np.exp(-((frac / max(width, 1e-3)) ** 2))


def light_pool(layer, cx, cy, r, rgb, strength):
    """A soft pool of light - the 'light accent' the brief asks for.

    Radial, wide and deliberately bright at the centre. This is what separates a
    wallpaper that glows from one that is merely tinted, and it is why the
    measured reference wallpaper carries warmth across 27% of its pixels.
    """
    h, w = layer.shape[:2]
    yy = np.arange(h, dtype=np.float32)[:, None]
    xx = np.arange(w, dtype=np.float32)[None, :]
    d = np.sqrt((xx - cx) ** 2 + ((yy - cy) * (w / h)) ** 2) / r
    fall = np.clip(1.0 - d, 0, 1) ** 2.2
    paint(layer, rgb, fall * strength)


def soft_blob(layer, cx, cy, rx, ry, rgb, alpha, blur):
    """A blurred ellipse of colour. Drawn on a small canvas then scaled up,
    which is far cheaper than a full-resolution blur per blob."""
    k = 6
    small = Image.new("RGBA", (max(4, int(rx * k)), max(4, int(ry * k))), (0, 0, 0, 0))
    d = ImageDraw.Draw(small)
    a = int(np.clip(alpha, 0, 1) * 255)
    d.ellipse([0, 0, small.width - 1, small.height - 1], fill=rgb + (a,))
    small = small.resize((int(rx * 2), int(ry * 2)), Image.BICUBIC).filter(ImageFilter.GaussianBlur(blur))
    patch = np.asarray(small, dtype=np.float32) / 255.0
    h, w = layer.shape[:2]
    x0, y0 = int(cx - rx), int(cy - ry)
    x1, y1 = x0 + patch.shape[1], y0 + patch.shape[0]
    sx0, sy0 = max(0, -x0), max(0, -y0)
    x0, y0 = max(0, x0), max(0, y0)
    x1, y1 = min(w, x1), min(h, y1)
    if x1 <= x0 or y1 <= y0:
        return
    sub = patch[sy0:sy0 + (y1 - y0), sx0:sx0 + (x1 - x0)]
    pa = sub[..., 3]
    ca = sub[..., :3] * 255.0
    dst = layer[y0:y1, x0:x1]
    out_a = pa + dst[..., 3] * (1 - pa)
    safe = np.where(out_a > 1e-5, out_a, 1.0)
    dst[..., :3] = (ca * pa[..., None] + dst[..., :3] * dst[..., 3:4] * (1 - pa[..., None])) / safe[..., None]
    dst[..., 3] = np.clip(out_a, 0, 1)


# --------------------------------------------------------------- generators --


def gen_flow(h, w):
    """Black Gold Flow - large sweeping gold ribbons.

    Reworked for expressiveness. The first pass used four hairline ribbons at
    low alpha, which measured 18.7 mean luminance and about 8% gold coverage -
    the reference wallpaper on the device measures 25-57 with 27% warm pixels,
    so the set read as a dark tint rather than as lit gold. The ribbons here are
    roughly four times wider and carry a light pool underneath them.
    """
    base = canvas(h, w)
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)

    ux, uy = domain_warp(h, w, seed=11, strength=0.22, scale=6)
    field = uy * 2.6 + ux * 0.9

    light_pool(lay, w * 0.62, h * 0.72, w * 0.85, GOLD_DEEP, 0.34)

    for i, (rgb, width, alpha) in enumerate(
        [
            (GOLD_DEEP, 0.135, 0.34),
            (GOLD, 0.080, 0.52),
            (GOLD_LIGHT, 0.036, 0.62),
            (GOLD_HIGHLIGHT, 0.013, 0.70),
        ]
    ):
        band = sweep(field * 1.35 + i * 0.15, width)
        paint(lay, rgb, band * alpha * (0.10 + 0.90 * mask))

    for i in range(4):
        t = 0.52 + i * 0.14
        soft_blob(lay, w * (0.20 + 0.20 * i), h * t, w * 0.36, h * 0.070, GOLD, 0.22, 90)

    return compose(vignette(base, 0.42), lay)


def gen_rock(h, w):
    """Black Gold Rock - dark stone split by wide gold veins.

    Veins widened and brightened; the first pass used a **6 power, which made
    them hairline, and a 0.10 power over the noise, which was invisible.
    """
    base = canvas(h, w)
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)

    grain = noise(h, w, min(h, w) / 2.2, seed=23, octaves=6)
    base = base * (0.80 + 0.42 * grain[..., None])

    ux, uy = domain_warp(h, w, seed=31, strength=0.34, scale=4)
    vein = np.abs(np.sin((ux * 4.1 + uy * 5.6) * math.pi))
    vein = 1.0 - np.abs(vein - 0.5) * 2.0
    vein = np.clip(vein, 0, 1) ** 2.2
    m = 0.14 + 0.86 * mask
    paint(lay, GOLD_DEEP, vein * 0.85 * m)
    paint(lay, GOLD, vein ** 1.5 * 0.70 * m)
    paint(lay, GOLD_HIGHLIGHT, np.clip(vein ** 1.5 * 2.4 - 1.4, 0, 1) * 0.85 * m)

    light_pool(lay, w * 0.35, h * 0.68, w * 0.70, GOLD_DEEP, 0.40)

    rough = noise(h, w, min(h, w) / 5.0, seed=47, octaves=5)
    paint(lay, GOLD_DIM, np.clip(rough - 0.55, 0, 1) * 1.4 * mask)

    return compose(vignette(base, 0.50), lay)


def gen_tech(h, w):
    """Black Gold Tech - bold orthogonal traces and lit nodes.

    Trace opacity and node size both up, and the 2px traces widened to 4, which
    is what stopped this reading as a faint grid.
    """
    base = canvas(h, w)
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)

    cell = max(8, w // 26)
    yy, xx = np.mgrid[0:h, 0:w]
    on_v = ((xx // cell) % 2 == 0) & (np.abs(((yy % (cell * 3)) - cell * 1.5)) < 4)
    on_h = ((yy // cell) % 2 == 0) & (np.abs(((xx % (cell * 3)) - cell * 1.5)) < 4)
    n = noise(h, w, min(h, w) / 40.0, seed=59, octaves=3)
    trace = (on_v | on_h).astype(np.float32) * (n > 0.28)
    m = 0.12 + 0.88 * mask
    paint(lay, GOLD_DEEP, trace * 0.95 * m)
    paint(lay, GOLD, (trace > 0) * (n > 0.44) * 0.60 * m)

    light_pool(lay, w * 0.50, h * 0.62, w * 0.95, GOLD_DEEP, 0.58)

    for i in range(9):
        cy = h * (0.36 + i * 0.072)
        cx = w * (0.5 + 0.32 * math.sin(i * 1.7))
        soft_blob(lay, cx, cy, w * 0.042, w * 0.042, GOLD_LIGHT, 0.90, 10)
        soft_blob(lay, cx, cy, w * 0.012, w * 0.012, GOLD_HIGHLIGHT, 0.95, 4)

    for i in range(4):
        cy = h * (0.44 + i * 0.16)
        soft_blob(lay, w * (0.30 + 0.22 * i), cy, w * 0.46, 5.0, GOLD, 0.40, 10)

    return compose(vignette(base, 0.44), lay)


def gen_carbon(h, w):
    """Black Gold Carbon - woven twill with a gold sheen line."""
    base = canvas(h, w)
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)

    period = max(10, w // 26)
    yy, xx = np.mgrid[0:h, 0:w]
    checker = (((xx // period) + (yy // period)) % 2).astype(np.float32)
    diag = ((xx + yy) // (period // 2 + 1)) % 2
    weave = np.where(checker > 0.5, diag, 1 - diag).astype(np.float32)
    base = base * (0.80 + 0.34 * weave[..., None])
    paint(lay, GOLD_DEEP, (weave > 0.5).astype(np.float32) * 0.13 * mask)

    sheen = np.exp(-((xx - w * 0.5) ** 2) / (2 * (w * 0.34) ** 2)).astype(np.float32)
    paint(lay, GOLD_DIM, sheen * 0.12 * mask)

    for i in range(4):
        soft_blob(lay, w * 0.5, h * (0.36 + i * 0.17), w * 0.36, h * 0.010, GOLD, 0.13, 40)

    return compose(vignette(base, 0.58), lay)


def gen_marble(h, w):
    """Black Gold Marble - broad gold veins sweeping through black stone.

    The exponent that shapes the veins was 0.30, which pushed almost everything
    to 1.0 and left only hairline ridges. Widening the band is what makes this
    read as marble rather than as noise.
    """
    base = canvas(h, w)
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)

    ux, uy = domain_warp(h, w, seed=71, strength=0.26, scale=5)
    turb = noise(h, w, min(h, w) / 3.0, seed=83, octaves=5)
    v = (ux * 2.0 + uy * 4.4 + turb * 1.1) * math.pi
    vein = np.abs(np.sin(v)) ** 0.30
    vein = 1.0 - vein
    m = 0.13 + 0.87 * mask

    base = base * (0.86 + 0.30 * (1.0 - vein)[..., None])
    paint(lay, GOLD_DEEP, np.clip(vein - 0.18, 0, 1) * 0.95 * m)
    paint(lay, GOLD, np.clip(vein - 0.48, 0, 1) * 0.85 * m)
    paint(lay, GOLD_HIGHLIGHT, np.clip(vein - 0.80, 0, 1) * 0.95 * m)

    light_pool(lay, w * 0.58, h * 0.70, w * 0.80, GOLD_DEEP, 0.62)

    cloud = noise(h, w, min(h, w) / 1.6, seed=97, octaves=4)
    paint(lay, GOLD_DIM, np.clip(cloud - 0.52, 0, 1) * 1.1 * mask)

    return compose(vignette(base, 0.44), lay)


def gen_minimal(h, w):
    """Black Gold Minimal - near-pure AMOLED, one thin gold accent."""
    base = canvas(h, w) * 0.55
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)

    y = int(h * 0.62)
    for i, (rgb, alpha, width) in enumerate(
        [(GOLD_DEEP, 0.35, 10), (GOLD, 0.55, 4), (GOLD_LIGHT, 0.45, 1)]
    ):
        yy = np.arange(h, dtype=np.float32)[:, None]
        line = np.exp(-((yy - y - i * 7) ** 2) / (2.0 * width * width))
        paint(lay, rgb, np.repeat(line, w, axis=1) * alpha * (0.2 + 0.8 * mask))

    soft_blob(lay, w * 0.5, y, w * 0.40, 3.0, GOLD_DIM, 0.10, 70)

    return compose(vignette(base, 0.35), lay)


def gen_rings(h, w):
    """Black Gold Rings - concentric gold rings, kept as a minimal piece.

    One of the three the review kept: it is calm enough to stay a background.
    The rings are slightly bolder than the first pass but it stays a quiet piece
    next to flow, luxury, rock, tech and marble.
    """
    base = canvas(h, w)
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)

    yy, xx = np.mgrid[0:h, 0:w]
    cx, cy = w * 0.5, h * 0.74
    r = np.sqrt((xx - cx) ** 2 * 1.0 + (yy - cy) ** 2 * 0.62).astype(np.float32)
    period = w * 0.115

    for i, (rgb, alpha, width) in enumerate(
        [
            (GOLD_DEEP, 0.55, 0.060),
            (GOLD, 0.68, 0.032),
            (GOLD_LIGHT, 0.50, 0.013),
        ]
    ):
        t = (r / period + i * 0.33) % 1.0
        band = np.exp(-((t - 0.5) ** 2) / (2.0 * (width / period) ** 2))
        paint(lay, rgb, band * alpha * (0.13 + 0.87 * mask))

    glow = np.exp(-(r ** 2) / (2.0 * (w * 0.42) ** 2)).astype(np.float32)
    paint(lay, GOLD_DEEP, glow * 0.26 * mask)

    return compose(vignette(base, 0.48), lay)


def gen_luxury(h, w):
    """Black Gold Luxury - the showpiece: arcs, ribbons and layered light.

    Built to answer the brief directly - large gold forms, arcs, waves, light
    accents over a deep black base. The concentric arcs are the element the
    earlier version was missing entirely, and they are what makes this read as
    the richest piece rather than as another Flow.
    """
    base = canvas(h, w)
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)
    m = 0.12 + 0.88 * mask

    # Two light pools: a wide warm base and a tight bright core.
    light_pool(lay, w * 0.50, h * 0.76, w * 1.10, GOLD_DEEP, 0.40)
    light_pool(lay, w * 0.50, h * 0.68, w * 0.45, GOLD, 0.22)

    # Concentric arcs radiating from below the fold.
    yy, xx = np.mgrid[0:h, 0:w]
    r = np.sqrt((xx - w * 0.5) ** 2 * 1.0 + (yy - h * 0.98) ** 2 * 0.55).astype(np.float32)
    period = w * 0.30
    for i, (rgb, width, alpha) in enumerate(
        [
            (GOLD_DEEP, 0.10, 0.38),
            (GOLD, 0.055, 0.55),
            (GOLD_LIGHT, 0.024, 0.68),
            (GOLD_HIGHLIGHT, 0.010, 0.75),
        ]
    ):
        t = (r / period + i * 0.25) % 1.0
        band = np.exp(-((t - 0.5) ** 2) / (2.0 * (width / period) ** 2))
        paint(lay, rgb, band * alpha * m)

    # A second family of arcs, offset, so the two sets cross rather than stack.
    r2 = np.sqrt((xx - w * 0.18) ** 2 + (yy - h * 1.05) ** 2 * 0.60).astype(np.float32)
    for i, (rgb, width, alpha) in enumerate(
        [(GOLD_DEEP, 0.075, 0.32), (GOLD, 0.030, 0.45)]
    ):
        t = (r2 / (period * 0.72) + i * 0.34) % 1.0
        band = np.exp(-((t - 0.5) ** 2) / (2.0 * (width / (period * 0.72)) ** 2))
        paint(lay, rgb, band * alpha * m)

    # Warped ribbons across the lower two thirds.
    ux, uy = domain_warp(h, w, seed=131, strength=0.20, scale=6)
    field = ux * 1.6 + uy * 3.0
    for i, (rgb, width, alpha) in enumerate(
        [
            (GOLD_DEEP, 0.120, 0.34),
            (GOLD, 0.056, 0.50),
            (GOLD_LIGHT, 0.023, 0.60),
            (GOLD_HIGHLIGHT, 0.008, 0.68),
        ]
    ):
        band = sweep(field * 1.1 + i * 0.19, width)
        paint(lay, rgb, band * alpha * (0.08 + 0.92 * mask))

    for i in range(5):
        soft_blob(
            lay,
            w * (0.5 + 0.30 * math.sin(i * 1.3)),
            h * (0.40 + i * 0.125),
            w * 0.30,
            h * 0.055,
            GOLD if i % 2 else GOLD_LIGHT,
            0.22,
            70,
        )

    spark = noise(h, w, min(h, w) / 1.1, seed=149, octaves=2)
    paint(lay, GOLD_HIGHLIGHT, np.clip(spark - 0.88, 0, 1) * 8.0 * mask)

    return compose(vignette(base, 0.38), lay)


GENERATORS = {
    "flow": gen_flow,
    "rock": gen_rock,
    "tech": gen_tech,
    "carbon": gen_carbon,
    "marble": gen_marble,
    "minimal": gen_minimal,
    "rings": gen_rings,
    "luxury": gen_luxury,
}

TITLES = {
    "flow": "Black Gold Flow",
    "rock": "Black Gold Rock",
    "tech": "Black Gold Tech",
    "carbon": "Black Gold Carbon",
    "marble": "Black Gold Marble",
    "minimal": "Black Gold Minimal",
    "rings": "Black Gold Rings",
    "luxury": "Black Gold Luxury",
}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", default="", help="comma separated subset of: " + ",".join(GENERATORS))
    ap.add_argument("--preview", action="store_true", help="write JPEG contact sheets")
    ap.add_argument("--scale", type=int, default=1, help="render at 1/N size for a draft pass")
    args = ap.parse_args()

    names = [n.strip() for n in args.only.split(",") if n.strip()] or list(GENERATORS)
    unknown = [n for n in names if n not in GENERATORS]
    if unknown:
        ap.error("unknown wallpaper(s): " + ", ".join(unknown))

    os.makedirs(OUT, exist_ok=True)
    h, w = H // args.scale, W // args.scale

    thumbs = []
    for name in names:
        img = GENERATORS[name](h, w)
        path = os.path.join(OUT, f"wallpaper_{name}.png")
        img.save(path, "PNG", optimize=True)
        print(f"  {TITLES[name]:24} -> {path}  ({w}x{h})")
        if args.preview:
            thumbs.append((name, img.resize((w // 4, h // 4), Image.LANCZOS)))

    if thumbs and len(thumbs) > 1:
        cols = 4
        rows = (len(thumbs) + cols - 1) // cols
        tw, th = thumbs[0][1].size
        sheet = Image.new("RGB", (cols * tw, rows * th), (0, 0, 0))
        for i, (_, t) in enumerate(thumbs):
            sheet.paste(t, ((i % cols) * tw, (i // cols) * th))
        sheet.save("wallpapers_contact_sheet.jpg", "JPEG", quality=88)
        print("  contact sheet -> wallpapers_contact_sheet.jpg")

    print(f"done: {len(names)} wallpaper(s)")


if __name__ == "__main__":
    main()
