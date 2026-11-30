"""Generate the bespoke weather icon set (spec section 8).

Ten states, drawn as vectors at 4x supersample and exported as lossless WebP:
clear, partly cloudy, overcast, rain, heavy rain, snow, thunderstorm, fog,
clear night, night partly cloudy.

The look follows the reference sheets in etalon/: a photographic golden orb
with a fine corona, and white cumulus clouds whose lit crowns fade into cool
grey bases.  The earlier set used a flat 12-ray sun and a cream-coloured
cloud; on a device that read as clip art next to the digit assets.  The
colours below are sampled from the reference icons (sun rim 254,236,157;
cloud crown 210,208,206; cloud base 75,77,80; rain 103,131,154;
moon 216,217,220) and keep the cloud neutral rather than warm so the same
artwork sits on the gold, platinum and carbon widgets alike.

Clouds are built from a union of overlapping domes: the puffs define one
continuous height field, whose normals are lit once.  Shading each puff
separately gave every lobe its own bright cap and dark seam, which on device
read as a pile of eggs; a single surface keeps the white crown continuous and
turns the gaps between lobes into soft creases.
"""
import argparse
import gc
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = "app/src/main/res/drawable-nodpi"
SIZE = 256
SS = 4                      # supersample
S = SIZE * SS

# Sun.  The reference disc is close to flat gold with a near-white rim; the
# deep amber is used only at the limb, so the orb never turns into a brown dot
# (the failure mode of the first generator).
GOLD_HI = (255, 240, 168)
GOLD = (255, 201, 62)
GOLD_MID = (243, 166, 30)
GOLD_DEEP = (198, 116, 12)
SUN_RIM = (255, 247, 205)

MOON_LIT = (246, 247, 249)
MOON_MID = (191, 194, 200)
MOON_DARK = (138, 140, 145)
MOON_WARM = (159, 148, 130)

# Neutral silver-white cumulus, sampled band by band from the reference.
CLOUD_TOP = (252, 252, 253)
CLOUD_LIT = (238, 240, 242)
CLOUD_MID = (180, 184, 190)
CLOUD_DEEP = (68, 72, 78)

RAIN_LIGHT = (200, 235, 250)
RAIN = (104, 170, 221)
RAIN_DEEP = (36, 94, 160)
SNOW = (246, 250, 254)
LIGHTNING = (255, 238, 190)
FOG = (192, 200, 210)

# Fold occlusion tuning (see cloud()).  CREASE_FLOOR is the hmax a saddle must
# fall below before it starts to darken; CREASE_DEPTH is how far a full crease
# darkens the lit surface.
CREASE_FLOOR = 0.85
CREASE_DEPTH = 0.62


def blank():
    return Image.new("RGBA", (S, S), (0, 0, 0, 0))


_GRID = {}


def grid():
    """The SxS coordinate grid, built once.

    Every radial()/cloud() call used to re-run np.mgrid, which allocates two
    int64 planes (8 MB each at SS=4) plus float copies.  That is harmless until
    the box is also running Gradle daemons, at which point the generator gets
    OOM-killed halfway through the set.
    """
    if not _GRID:
        yy, xx = np.mgrid[0:S, 0:S]
        _GRID["yy"] = yy.astype(np.float32)
        _GRID["xx"] = xx.astype(np.float32)
    return _GRID["yy"], _GRID["xx"]


def radial(r_in, r_out, c_in, c_out, a_in=255, a_out=0, cx=None, cy=None, hard=False):
    """Radial fill in numpy RGBA.

    hard=True makes a solid disc: fully opaque out to r_in, then fading to fully
    transparent at r_out.  Without it the layer is a soft glow (a_in -> a_out).
    """
    cx = S / 2 if cx is None else cx
    cy = S / 2 if cy is None else cy
    yy, xx = grid()
    d = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)
    t = np.clip((d - r_in) / max(1e-6, r_out - r_in), 0, 1)
    rgb = np.array(c_in, np.float32) * (1 - t[..., None]) + np.array(c_out, np.float32) * t[..., None]
    if hard:
        a = a_in * (1.0 - t)
    else:
        a = a_in * (1 - t) + a_out * t
    return np.dstack([rgb.clip(0, 255), a.clip(0, 255)]).astype(np.uint8)


def over(base, layer):
    return Image.alpha_composite(base, Image.fromarray(layer, "RGBA"))


def mix(a, b, t):
    """Blend two RGB tuples; t may be a scalar or an (H,W,1) float plane."""
    a = np.array(a, np.float32)
    b = np.array(b, np.float32)
    return a * (1 - t) + b * t


def sun(base, cx, cy, r, rays=True, halo_scale=2.15):
    """Golden orb with a near-white limb and an irregular corona.

    The corona is 34 thin spikes of jittered length and width rather than 12
    evenly spaced spokes: at 104dp the regular version read as a generic
    clip-art sun, while the reference's spikes vary in both length and
    brightness the way a real lens star does.
    """
    base = over(base, radial(0, r * halo_scale, GOLD, (255, 218, 120),
                             a_in=105, a_out=0, cx=cx, cy=cy))
    base = over(base, radial(0, r * 1.55, (255, 226, 140), (255, 196, 60),
                             a_in=95, a_out=0, cx=cx, cy=cy))
    if rays:
        lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        d = ImageDraw.Draw(lay)
        rng = random.Random(17)
        count = 40
        step = math.tau / count
        for i in range(count):
            ang = i * step + rng.uniform(-0.34, 0.34) * step
            length = r * (0.18 + rng.random() ** 1.6 * 0.62)
            width = max(2, int(r * (0.022 + rng.random() * 0.040)))
            alpha = int(88 + rng.random() * 150)
            p0 = (cx + math.cos(ang) * r * 0.99, cy + math.sin(ang) * r * 0.99)
            p1 = (cx + math.cos(ang) * (r * 0.99 + length),
                  cy + math.sin(ang) * (r * 0.99 + length))
            d.line([p0, p1], fill=GOLD_HI + (alpha,), width=width)
        lay = lay.filter(ImageFilter.GaussianBlur(S * 0.004))
        base = Image.alpha_composite(base, lay)

    yy, xx = grid()
    nx = (xx - cx) / r
    ny = (yy - cy) / r
    dist = np.sqrt(nx * nx + ny * ny)
    disc = np.clip((1.0 - dist) / 0.025, 0, 1)

    # Surface ramp: bright core, saturated middle, amber only in the last 10%.
    t = np.clip(dist, 0, 1)[..., None]
    inner = mix(GOLD_HI, GOLD, np.clip(t / 0.52, 0, 1))
    middle = mix(GOLD, GOLD_MID, np.clip((t - 0.52) / 0.38, 0, 1))
    limb = mix(GOLD_MID, GOLD_DEEP, np.clip((t - 0.90) / 0.10, 0, 1))
    rgb = np.where(t < 0.52, inner, np.where(t < 0.90, middle, limb))

    # Light from the upper left, as on the reference: the lower-right limb is
    # roughly 20% darker, which is all the sphere needs at icon size.
    face = np.clip(-(nx * 0.55 + ny * 0.78) * 0.5 + 0.5, 0, 1)[..., None]
    rgb = rgb * (0.80 + 0.26 * face)

    # Near-white rim, strongest where the light hits, plus a thin outer edge.
    ring = np.exp(-((dist - 0.945) / 0.045) ** 2)[..., None]
    rgb = rgb * (1 - 0.76 * ring) + np.array(SUN_RIM, np.float32) * (0.76 * ring)
    edge = np.exp(-((dist - 1.0) / 0.018) ** 2)[..., None]
    rgb = rgb * (1 - 0.58 * edge) + np.array((255, 252, 225), np.float32) * (0.58 * edge)

    layer = np.dstack([rgb.clip(0, 255), disc * 255]).astype(np.uint8)
    return over(base, layer)


def star(base, cx, cy, r):
    """A four-point sparkle: a blurred cross plus a hot core."""
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    d.line([(cx - r * 2.6, cy), (cx + r * 2.6, cy)], fill=(228, 238, 255, 175), width=max(2, int(r * 0.5)))
    d.line([(cx, cy - r * 2.6), (cx, cy + r * 2.6)], fill=(228, 238, 255, 175), width=max(2, int(r * 0.5)))
    base = Image.alpha_composite(base, lay.filter(ImageFilter.GaussianBlur(r * 0.55)))
    return over(base, radial(0, r, (255, 255, 255), (222, 235, 255),
                             a_in=255, cx=cx, cy=cy, hard=True))


CRATERS = (
    (-0.46, -0.14, 0.20, 0.28),
    (-0.54, 0.26, 0.13, 0.23),
    (-0.20, 0.44, 0.11, 0.17),
    (-0.62, -0.52, 0.11, 0.19),
)


def moon(base, cx, cy, r):
    """Crescent moon with a bright limb, grey-blue maria and a cool glow.

    The crescent opens to the upper right, as in the reference.  The first
    crescent attempt read as an eclipse on AMOLED: a dark disc with one bright
    edge, where the eye completes the missing circle.  What makes this one
    read is the lit outer limb, the grey inner surface and the blue-white
    halo, none of which the old attempt had.
    """
    yy, xx = grid()
    d_out = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / r
    ccx, ccy = cx + r * 0.46, cy - r * 0.16
    d_cut = np.sqrt((xx - ccx) ** 2 + (yy - ccy) ** 2) / (r * 0.92)
    outer = np.clip((1.02 - d_out) / 0.030, 0, 1)
    cut = np.clip((1.02 - d_cut) / 0.030, 0, 1)
    alpha = outer * (1 - cut)

    # Base tone: bright toward the lit outer limb, cooler toward the cut.
    lit = np.clip((0.88 - d_out) / 0.55, 0, 1)[..., None]
    rgb = mix(MOON_MID, MOON_LIT, 1 - lit)
    nx = (xx - cx) / r
    ny = (yy - cy) / r
    face = np.clip(-(nx * 0.52 + ny * 0.72) * 0.5 + 0.5, 0, 1)[..., None]
    rgb = rgb * (0.86 + 0.18 * face)
    limb = np.exp(-((d_out - 0.80) / 0.20) ** 2)[..., None]
    rgb = rgb * (1 - 0.55 * limb) + np.array(MOON_LIT, np.float32) * (0.55 * limb)
    edge = np.exp(-((d_out - 0.965) / 0.035) ** 2)[..., None]
    rgb = rgb * (1 - 0.45 * edge) + np.array((255, 255, 255), np.float32) * (0.45 * edge)
    for mx, my, mr, md in CRATERS:
        patch = np.clip(1.0 - np.sqrt((nx - mx) ** 2 + (ny - my) ** 2) / mr, 0, 1) ** 1.5
        tone = np.array(MOON_WARM, np.float32)
        rgb = rgb * (1 - md * patch[..., None]) + tone * (md * patch[..., None])
    inner = np.exp(-((d_cut - 0.96) / 0.10) ** 2)[..., None]
    rgb = rgb * (1 - 0.20 * inner) + np.array(MOON_DARK, np.float32) * (0.20 * inner)
    rgb = np.clip(rgb, 0, 255)

    disc = np.dstack([rgb, alpha * 255]).astype(np.uint8)
    glow = np.asarray(Image.fromarray(disc, "RGBA").filter(ImageFilter.GaussianBlur(r * 0.28)), np.float32)
    glow[..., :3] = np.array((172, 198, 232), np.float32)
    glow[..., 3] *= 0.55
    base = over(base, glow.clip(0, 255).astype(np.uint8))
    return over(base, disc)


# Puff layout for one cumulus bank: x, y, rx, ry in units of `scale`.  Base
# row, middle row, crowns, then small satellites; painted bottom-up.  The base
# row is flatter than wide, as on the reference, so the bank does not read as
# a bunch of equal spheres; small crowns give the cauliflower edge real
# cumulus has.
_PUFFS = (
    (-1.20, 0.34, 0.55, 0.42), (-0.30, 0.44, 0.66, 0.50), (0.72, 0.36, 0.58, 0.44),
    (-1.02, -0.06, 0.50, 0.44), (-0.42, -0.14, 0.60, 0.52), (0.30, -0.12, 0.62, 0.52),
    (0.98, -0.02, 0.46, 0.40),
    (-0.70, -0.44, 0.38, 0.34), (-0.28, -0.56, 0.34, 0.32), (0.16, -0.52, 0.36, 0.33),
    (0.55, -0.38, 0.32, 0.30),
    (-0.08, -0.74, 0.22, 0.20), (0.36, -0.62, 0.20, 0.19),
    (-0.92, -0.68, 0.16, 0.13), (-0.52, -0.72, 0.17, 0.16), (0.40, -0.70, 0.16, 0.15),
)


def cloud(base, cx, cy, scale, sun_at=None, dim=0.0):
    """Cumulus as one continuous height field over overlapping puffs.

    Compositing each puff as its own shaded sphere gave the bank a pile-of-
    eggs look at 200 px: every lobe had its own bright cap and a dark seam.
    The puffs here only define a union surface -- height and normal come from
    the dominant dome at each pixel, and the surface is lit once.  Neighbouring
    lobes then share one white crown, and the creases between them are valleys
    in the field rather than painted rings.
    """
    top = min(py - ry for px, py, rx, ry in _PUFFS)
    bottom = max(py + ry for px, py, rx, ry in _PUFFS)
    yy, xx = grid()
    alpha = np.zeros((S, S), np.float32)
    psum = np.zeros((S, S), np.float32)
    px_sum = np.zeros((S, S), np.float32)
    py_sum = np.zeros((S, S), np.float32)
    hmax = np.zeros((S, S), np.float32)

    for px, py, rx, ry in _PUFFS:
        pcx = cx + px * scale
        pcy = cy + py * scale
        rrx = rx * scale
        rry = ry * scale
        nx = (xx - pcx) / rrx
        ny = (yy - pcy) / rry
        d2 = nx * nx + ny * ny
        d = np.sqrt(d2)
        # Wide fade: a narrow one leaves a hard circular edge around every
        # puff, which at icon size reads as a bead outline.
        alpha = np.maximum(alpha, np.clip((1.06 - d) / 0.40, 0, 1))
        h = np.sqrt(np.clip(1 - d2, 0, 1))
        hmax = np.maximum(hmax, h)
        # Smooth union (p-norm).  A plain max() height field put a hard
        # normal break between every pair of lobes, which shaded as mosaic
        # facets; the p-norm merges the domes with continuous curvature.
        psum += h * h * h
        px_sum += nx * h
        py_sum += ny * h

    safe = np.maximum(psum, 1e-4)
    # d/dn of psum^(1/3) = psum^(-2/3) * d(psum)/dn, and d(psum)/dn = -3*px_sum.
    slope = 0.78 * safe ** (-2.0 / 3.0)
    nX = np.clip(px_sum * slope, -4.0, 4.0)
    nY = np.clip(py_sum * slope, -4.0, 4.0)

    inv = 1.0 / np.sqrt(nX * nX + nY * nY + 1.0)
    # Light from the upper left, as on the reference sheets.
    diff = np.clip((nX * -0.44 + nY * -0.58 + 0.69) * inv, 0, 1)

    v = np.clip((yy - (cy + top * scale)) / ((bottom - top) * scale), 0, 1)[..., None]
    alb = np.where(v < 0.42, mix(CLOUD_TOP, CLOUD_LIT, v / 0.42),
                   np.where(v < 0.78, mix(CLOUD_LIT, CLOUD_MID, (v - 0.42) / 0.36),
                            mix(CLOUD_MID, CLOUD_DEEP, (v - 0.78) / 0.22)))
    rgb = alb * (0.72 + 0.38 * diff[..., None])

    # Fold occlusion.  The lit surface alone leaves the bank too flat: the
    # reference's creases between lobes reach lum ~75, ours bottomed at ~156.
    # The p-norm surface is deliberately smooth, so its own curvature is a thin
    # line, not a valley; the *max* field, though, still knows how deep each
    # saddle is (hmax dips where two lobes meet).  Darkening by that depth
    # carves broad folds exactly in the gaps and leaves the flat crown alone.
    interior = np.clip((alpha - 0.80) / 0.20, 0, 1)
    cavity = np.clip((CREASE_FLOOR - hmax) / CREASE_FLOOR, 0, 1) * interior
    cavity = np.asarray(
        Image.fromarray((cavity * 255).astype(np.uint8), "L")
        .filter(ImageFilter.GaussianBlur(S * 0.009)), np.float32) / 255.0
    rgb = rgb * (1.0 - CREASE_DEPTH * cavity[..., None])

    if sun_at is not None:
        sx, sy = sun_at
        near = np.clip(1.0 - math.hypot(cx - sx, cy - sy) / (3.4 * scale), 0, 1)
        warm = np.clip(-(nX * 0.5 + nY * 0.75) * inv, 0, 1) * near
        rgb = rgb * (1 - 0.32 * warm[..., None]) + np.array((255, 232, 180), np.float32) * (0.32 * warm[..., None])

    # A bright band just inside the top silhouette: that thin sunlit rim is
    # what separates the crown from the sky on a dark card.
    shift = int(S * 0.020)
    down = np.roll(alpha, shift, axis=0)
    down[:shift, :] = 0
    rim = (np.clip(alpha - down, 0, 1) * alpha) ** 0.7
    rgb = rgb * (1 - 0.52 * rim[..., None]) + np.array((252, 252, 252), np.float32) * (0.52 * rim[..., None])

    rgb = np.clip(rgb * (1.0 - dim), 0, 255)
    layer = np.dstack([rgb, np.clip(alpha * 255, 0, 255)]).astype(np.uint8)
    return Image.alpha_composite(base, Image.fromarray(layer, "RGBA"))


def drops(base, count, x0, x1, y0, y1, length, bulb, slant=0.16, alpha=235):
    """Blue teardrops with a bright core and a soft glow."""
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    rng = random.Random(29)
    positions = []
    for i in range(count):
        f = (i + 0.5) / count
        x = x0 + (x1 - x0) * f + rng.uniform(-0.015, 0.015) * S
        y = y0 + (y1 - y0) * rng.random()
        ln = length * rng.uniform(0.80, 1.25)
        positions.append((x, y, ln))
        tip = (x + slant * ln * 0.5, y)
        bx = x + slant * ln
        by = y + ln
        d.polygon([tip, (bx - bulb, by - bulb * 0.9), (bx + bulb, by - bulb * 0.9)],
                  fill=RAIN_DEEP + (alpha,))
        d.ellipse([bx - bulb, by - bulb * 1.15, bx + bulb, by + bulb * 0.85],
                  fill=RAIN + (alpha,))
    base = Image.alpha_composite(base, lay.filter(ImageFilter.GaussianBlur(S * 0.010)))
    d = ImageDraw.Draw(lay)
    for x, y, ln in positions:
        tip = (x + slant * ln * 0.5, y + ln * 0.12)
        bx = x + slant * ln
        by = y + ln
        d.polygon([tip, (bx - bulb * 0.62, by - bulb * 0.85), (bx + bulb * 0.62, by - bulb * 0.85)],
                  fill=RAIN + (170,))
        d.ellipse([bx - bulb * 0.62, by - bulb * 1.0, bx + bulb * 0.62, by + bulb * 0.55],
                  fill=RAIN_LIGHT + (185,))
        d.ellipse([bx - bulb * 0.35, by - bulb * 0.62, bx - bulb * 0.02, by - bulb * 0.24],
                  fill=(255, 255, 255, 210))
    return Image.alpha_composite(base, lay)


def snowflakes(base, count, x0, x1, y0, y1, r, alpha=235):
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    rng = random.Random(41)
    for i in range(count):
        f = (i + 0.5) / count
        cx = x0 + (x1 - x0) * f + rng.uniform(-0.02, 0.02) * S
        cy = y0 + (y1 - y0) * rng.random()
        rr = r * rng.uniform(0.80, 1.20)
        for k in range(6):
            ang = math.tau * k / 6 + math.pi / 6
            ca, sa = math.cos(ang), math.sin(ang)
            d.line([(cx, cy), (cx + ca * rr, cy + sa * rr)],
                   fill=SNOW + (alpha,), width=max(2, int(rr * 0.16)))
            for bf, bl in ((0.52, 0.30), (0.74, 0.24)):
                bx, by = cx + ca * rr * bf, cy + sa * rr * bf
                for side in (-1, 1):
                    ba = ang + side * math.pi / 3.2
                    d.line([(bx, by), (bx + math.cos(ba) * rr * bl, by + math.sin(ba) * rr * bl)],
                           fill=SNOW + (alpha,), width=max(1, int(rr * 0.11)))
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    glow.alpha_composite(lay.filter(ImageFilter.GaussianBlur(S * 0.008)))
    base = Image.alpha_composite(base, glow)
    return Image.alpha_composite(base, lay.filter(ImageFilter.GaussianBlur(S * 0.0012)))


def bolt(base, cx, cy, s):
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    pts = [(0.10, -1.0), (-0.52, 0.10), (-0.06, 0.10), (-0.24, 1.0),
           (0.56, -0.16), (0.10, -0.16), (0.62, -1.0)]
    d.polygon([(cx + px * s, cy + py * s) for px, py in pts], fill=LIGHTNING + (255,))
    lay = lay.filter(ImageFilter.GaussianBlur(S * 0.004))
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    glow.alpha_composite(lay.filter(ImageFilter.GaussianBlur(S * 0.026)))
    base = Image.alpha_composite(base, glow)
    d = ImageDraw.Draw(lay)
    d.polygon([(cx + px * s, cy + py * s) for px, py in pts], fill=(255, 250, 225, 255))
    return Image.alpha_composite(base, lay)


# ---------------------------------------------------------------- icons ----
def icon_clear_day():
    # A standalone sun fills the tile, so its halo stays well inside the
    # canvas: a wider glow made the icon read as a gold square on AMOLED.
    return sun(blank(), S * 0.5, S * 0.49, S * 0.205, halo_scale=2.05)


def icon_partly_cloudy():
    """Gold orb behind a cumulus bank, the reference's hero weather icon."""
    b = blank()
    b = sun(b, S * 0.48, S * 0.33, S * 0.198, halo_scale=2.15)
    return cloud(b, S * 0.50, S * 0.655, S * 0.29, sun_at=(S * 0.48, S * 0.33))


def icon_overcast():
    return cloud(blank(), S * 0.50, S * 0.54, S * 0.27)


def icon_rain():
    b = cloud(blank(), S * 0.50, S * 0.46, S * 0.255, dim=0.04)
    return drops(b, 5, S * 0.31, S * 0.69, S * 0.72, S * 0.75, S * 0.100, S * 0.024)


def icon_heavy_rain():
    b = cloud(blank(), S * 0.50, S * 0.43, S * 0.25, dim=0.10)
    return drops(b, 7, S * 0.27, S * 0.73, S * 0.65, S * 0.69, S * 0.120, S * 0.027, slant=0.22)


def icon_snow():
    b = cloud(blank(), S * 0.50, S * 0.44, S * 0.25, dim=0.04)
    return snowflakes(b, 4, S * 0.31, S * 0.69, S * 0.71, S * 0.80, S * 0.046)


def icon_thunder():
    b = cloud(blank(), S * 0.50, S * 0.40, S * 0.245, dim=0.10)
    return bolt(b, S * 0.53, S * 0.70, S * 0.115)


def icon_fog():
    b = cloud(blank(), S * 0.50, S * 0.38, S * 0.235, dim=0.14)
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    for fy, fw, a in ((0.64, 0.80, 175), (0.73, 0.66, 150), (0.82, 0.74, 125)):
        w = S * fw
        d.line([(S * 0.5 - w / 2, S * fy), (S * 0.5 + w / 2, S * fy)],
               fill=FOG + (a,), width=int(S * 0.028))
    return Image.alpha_composite(b, lay.filter(ImageFilter.GaussianBlur(S * 0.007)))


def icon_clear_night():
    b = moon(blank(), S * 0.47, S * 0.48, S * 0.25)
    for sx, sy, sr in ((0.795, 0.235, 0.018), (0.205, 0.700, 0.014), (0.775, 0.735, 0.011)):
        b = star(b, S * sx, S * sy, S * sr)
    return b


def icon_night_cloudy():
    b = moon(blank(), S * 0.35, S * 0.31, S * 0.17)
    b = star(b, S * 0.775, S * 0.205, S * 0.015)
    b = star(b, S * 0.135, S * 0.545, S * 0.010)
    return cloud(b, S * 0.57, S * 0.665, S * 0.245)


ICONS = {
    "ic_clear": icon_clear_day,
    "ic_partly": icon_partly_cloudy,
    "ic_overcast": icon_overcast,
    "ic_rain": icon_rain,
    "ic_heavyrain": icon_heavy_rain,
    "ic_snow": icon_snow,
    "ic_thunder": icon_thunder,
    "ic_fog": icon_fog,
    "ic_clear_night": icon_clear_night,
    "ic_partly_night": icon_night_cloudy,
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--widget-only", action="store_true", help="Use the existing square icons as input")
    args = parser.parse_args()
    os.makedirs(OUT, exist_ok=True)
    for name, fn in ICONS.items():
        path = os.path.join(OUT, f"{name}.webp")
        if args.widget_only:
            with Image.open(path) as source:
                im = source.convert("RGBA")
        else:
            im = fn().resize((SIZE, SIZE), Image.LANCZOS)
            im.save(path, "WEBP", lossless=True, quality=100, method=6)
            print(f"  {name}.webp  coverage={100*(np.asarray(im)[:,:,3]>8).mean():.1f}%")
        # Keep the halo and every visible pixel. Trim only the empty canvas so
        # wide artwork can fill the low weather strip without being cropped.
        left, top, right, bottom = im.getchannel("A").getbbox()
        widget_icon = im.crop((left - 6, top - 6, right + 6, bottom + 6))
        widget_icon.save(os.path.join(OUT, f"widget_{name}.webp"), "WEBP", lossless=True, quality=100, method=6)
        del im
        gc.collect()
    print("icons ->", OUT)


if __name__ == "__main__":
    main()
