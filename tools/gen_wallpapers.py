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
    """Black Gold Flow - three wide S-ribbons with a metallic core.

    Rebuilt after review: the direction was right but the shape was muddy,
    because a light pool sat under overlapping hairlines and filled the gaps
    between them. This version draws three ribbons and nothing else. Each is a
    body, a shoulder and a thin specular core, with a shadow cast just below it,
    so the form reads as a solid object lit from above rather than as a wash.
    Most of the panel stays pure black.
    """
    base = canvas(h, w)
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)
    m = 0.10 + 0.90 * mask

    yy = np.linspace(0.0, 1.0, h, dtype=np.float32)[:, None]
    xx = np.linspace(0.0, 1.0, w, dtype=np.float32)[None, :]
    warp = noise(h, w, min(h, w) / 2.2, seed=11, octaves=2)

    # Three ribbons, each a sine of its own amplitude and offset, so the curves
    # cross once and read as separate objects.
    for centre, amp, freq, phase, width in (
        (0.62, 0.115, 1.05, 0.0, 0.052),
        (0.80, 0.085, 1.55, 1.9, 0.040),
        (0.46, 0.065, 2.10, 3.4, 0.030),
    ):
        centreline = centre + amp * np.sin(freq * math.pi * (xx + phase)) + 0.02 * (warp - 0.5)
        d = np.abs(yy - centreline)

        paint(lay, GOLD_DEEP, np.clip(1.0 - d / width, 0, 1) ** 1.4 * 0.95 * m)
        paint(lay, GOLD, np.clip(1.0 - d / (width * 0.72), 0, 1) ** 1.4 * 0.95 * m)
        paint(lay, GOLD_HIGHLIGHT,
              np.clip(1.0 - np.abs(d - width * 0.42) / (width * 0.14), 0, 1) ** 1.2 * m)

        # Shadow below the ribbon: the "deep shadows" the brief asks for.
        below = np.clip(1.0 - np.abs(d - width * 1.5) / (width * 0.9), 0, 1) ** 1.6
        base = base * (1.0 - 0.50 * below)[..., None]

    # A single restrained pool, well under the forms, for depth.
    light_pool(lay, w * 0.52, h * 0.86, w * 0.70, GOLD_DEEP, 0.20)

    return compose(vignette(base, 0.46), lay)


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

    # The fine gold contour lines that made this the noisiest piece in the set.
    # Review asked for a 20-30% cut: the threshold moves from 0.55 to 0.70, so
    # only the top of the noise range survives, and the strength drops with it.
    rough = noise(h, w, min(h, w) / 6.5, seed=47, octaves=3)
    paint(lay, GOLD_DIM, np.clip(rough - 0.70, 0, 1) * 1.0 * mask)

    return compose(vignette(base, 0.50), lay)


def gen_tech(h, w):
    """Black Gold Tech - a few large arcs, deliberately asymmetric.

    Rebuilt after review: the old version was an even lattice and read as a
    circuit diagram. The grid is gone entirely. What is left is two off-centre
    arc systems of very different radii, so the composition is unbalanced on
    purpose, plus four bright nodes where a trace meets an arc.
    """
    base = canvas(h, w)
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)
    m = 0.12 + 0.88 * mask

    yy, xx = np.mgrid[0:h, 0:w]

    # Two arc systems, off centre, with periods far apart so they never beat
    # into a repeating pattern.
    for cx, cy, period, squash, phases, widths, alphas in (
        # squash is > 1 on purpose. r = sqrt(dx^2 + (dy*squash)^2): when squash
        # is below 1 the y term barely counts, r collapses to |dx| and the iso
        # lines stand up as vertical bars. Review read the previous 0.50/0.72
        # as "light pillars" - that was this, not the arc count. Rounder
        # ellipses and a longer period give the sweeping curve instead, with
        # no extra detail added.
        (0.20, 0.86, 0.68, 1.30, (0.0, 0.34, 0.68), (0.060, 0.026, 0.010), (0.80, 0.92, 1.00)),
        (0.92, 0.58, 0.46, 1.10, (0.21, 0.55, 0.86), (0.046, 0.019, 0.007), (0.62, 0.80, 0.95)),
    ):
        r = np.sqrt(
            (xx - w * cx) ** 2 + ((yy - h * cy) * (w / h) * squash) ** 2
        ).astype(np.float32)
        # Envelope is load-bearing, not decoration. Without it the arcs tile
        # edge to edge and the first pass measured 62 mean luminance and 64%
        # gold - the whole panel filled, which is the opposite of the brief.
        env = np.exp(-((r / (w * period * 1.05)) ** 2))
        for ph, width, alpha in zip(phases, widths, alphas):
            t = (r / (w * period) + ph) % 1.0
            band = np.exp(-((t - 0.5) ** 2) / (2.0 * (width / period) ** 2))
            paint(lay, GOLD if width < 0.02 else GOLD_DEEP, band * alpha * env * m)

    light_pool(lay, w * 0.30, h * 0.74, w * 0.60, GOLD_DEEP, 0.18)

    # Four bright nodes, placed on the arc intersections rather than on a row.
    for fx, fy, r in ((0.42, 0.60, 0.055), (0.68, 0.74, 0.040),
                      (0.30, 0.80, 0.034), (0.80, 0.52, 0.028)):
        soft_blob(lay, w * fx, h * fy, w * r, w * r, GOLD_LIGHT, 0.95, 12)
        soft_blob(lay, w * fx, h * fy, w * r * 0.34, w * r * 0.34, GOLD_HIGHLIGHT, 1.0, 5)

    return compose(vignette(base, 0.50), lay)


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
    """Black Gold Marble - a few large veins through black stone.

    Rebuilt after review: the previous version read as "gold dust". Two causes,
    both removed here. The turbulence term was mixed in at amplitude 1.1, which
    shattered every vein into grain, and a second cloud overlay added a fine
    sparkle on top. The field is now a low-frequency warp - a handful of veins
    across the whole panel - and the dust is gone.

    The rule the review settled on: a few big forms beat many small ones.
    """
    base = canvas(h, w)
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)
    m = 0.12 + 0.88 * mask

    # Low frequency: scale 2.5 over a warp, so only a few veins cross the panel.
    ux, uy = domain_warp(h, w, seed=71, strength=0.16, scale=2.5)
    field = ux * 1.5 + uy * 2.1

    for i, (rgb, width, alpha) in enumerate(
        [
            (GOLD_DEEP, 0.090, 0.85),
            (GOLD, 0.038, 0.95),
            (GOLD_HIGHLIGHT, 0.012, 1.00),
        ]
    ):
        band = ribbon(field + i * 0.034, width)
        paint(lay, rgb, band * alpha * m)

    # Soft shadow just off the vein, which is what gives stone its depth.
    shadow = ribbon(field + 0.048, 0.130)
    base = base * (1.0 - 0.45 * shadow)[..., None]

    light_pool(lay, w * 0.55, h * 0.66, w * 0.62, GOLD_DEEP, 0.30)

    return compose(vignette(base, 0.50), lay)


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
            (GOLD_DEEP, 0.68, 0.068),
            (GOLD, 0.86, 0.036),
            (GOLD_LIGHT, 0.68, 0.015),
        ]
    ):
        t = (r / period + i * 0.33) % 1.0
        band = np.exp(-((t - 0.5) ** 2) / (2.0 * (width / period) ** 2))
        paint(lay, rgb, band * alpha * (0.13 + 0.87 * mask))

    glow = np.exp(-(r ** 2) / (2.0 * (w * 0.42) ** 2)).astype(np.float32)
    paint(lay, GOLD_DEEP, glow * 0.34 * mask)

    return compose(vignette(base, 0.48), lay)


def gen_luxury(h, w):
    """Black Gold Luxury - the hero wallpaper. Large metal, no straight lines.

    Rebuilt from scratch after review. The previous version was the weakest of
    the set and mixed fine texture with rectangular bars, which is exactly what
    the review asked to go: "no rectangular bars", "minimum fine texture".

    So this is curves only. Three large concentric arc systems of different
    radius and squash, each drawn as body - shoulder - specular edge so it reads
    as a rounded metal surface. Every arc is masked by its own slow radial
    envelope, which is what stops them running edge to edge as a repeating
    pattern and leaves large areas of untouched black. Volume comes from a
    shadow offset under each arc, not from a texture pass.
    """
    base = canvas(h, w)
    lay = gold_layer(h, w)
    mask = safe_zone_mask(h, w)
    m = 0.10 + 0.90 * mask

    yy, xx = np.mgrid[0:h, 0:w]

    # One broad warm pool low in the frame, and a tighter one for the core.
    # Both were larger and stronger than they should have been: GOLD_DEEP has
    # R-B of 112, so a wide pool counts as gold everywhere it touches. At
    # 0.95w and 0.46 strength the pool alone put gold coverage at 47% and the
    # black the brief asks for was gone. The arcs now carry the light.
    light_pool(lay, w * 0.50, h * 0.82, w * 0.72, GOLD_DEEP, 0.30)
    light_pool(lay, w * 0.46, h * 0.66, w * 0.30, GOLD, 0.14)

    systems = (
        # cx,   cy,   period, squash, width,  layers
        (0.46, 1.02, 0.78, 0.42, 0.075, (0.62, 0.36, 0.18, 0.130)),
        (0.14, 0.72, 0.52, 0.60, 0.055, (0.48, 0.28, 0.14, 0.100)),
        (0.92, 0.44, 0.40, 0.52, 0.040, (0.40, 0.22, 0.11, 0.080)),
    )

    for cx, cy, period, squash, width, layers in systems:
        r = np.sqrt(
            (xx - w * cx) ** 2 + ((yy - h * cy) * (w / h) * squash) ** 2
        ).astype(np.float32)

        # Slow envelope: without it the arcs tile the panel edge to edge. It is
        # also what leaves the black the brief asks for - tightened from 1.35 to
        # 1.05, which took gold coverage from 50% to around 30%.
        env = np.exp(-((r / (w * period * 1.05)) ** 2))

        t = (r / (w * period)) % 1.0

        cols = (GOLD_DEEP, GOLD, GOLD_LIGHT)
        for rgb, wf, alpha in zip(cols, (1.0, 0.70, 0.30), layers[:3]):
            b = np.exp(-((t - 0.5) ** 2) / (2.0 * (width * wf / period) ** 2))
            paint(lay, rgb, b * alpha * env * m)

        # The edge light is a separate pass, not a fourth tint layer.
        # paint() composites toward the new colour weighted by alpha, so a
        # highlight layer at 0.13 could never reach GOLD_HIGHLIGHT's own
        # luminance of 218 no matter how bright the source colour is - the tile
        # peaked at 129 while the rest of the set reached 207. Painting a
        # narrow band at high alpha is what actually produces the glint.
        edge = np.exp(-((t - 0.44) ** 2) / (2.0 * (width * 0.16 / period) ** 2))
        paint(lay, GOLD_HIGHLIGHT, edge * 0.95 * env * m)

        # Volume: a soft shadow just inside the arc, on the lower side.
        shadow = np.exp(-((t - 0.62) ** 2) / (2.0 * (width * 2.4 / period) ** 2))
        base = base * (1.0 - 0.42 * shadow * env)[..., None]

    return compose(vignette(base, 0.44), lay)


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
