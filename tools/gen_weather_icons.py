"""Generate the bespoke black & gold weather icon set (spec section 8).

Ten states, drawn as vectors at 4x supersample and exported as lossless WebP:
clear, partly cloudy, overcast, rain, heavy rain, snow, thunderstorm, fog,
clear night, night partly cloudy.

Style rules from the spec:
  - gold for sun / precipitation accents / moon
  - white-silver for cloud bodies
  - soft gold glow, never a flat emoji look
  - readable on AMOLED black
"""
import gc
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = "app/src/main/res/drawable-nodpi"
SIZE = 256
SS = 4                      # supersample
S = SIZE * SS

GOLD_HI = (253, 226, 146)
GOLD = (240, 168, 44)
GOLD_DEEP = (146, 86, 16)
MOON = (240, 224, 178)
MOON_DARK = (156, 130, 84)
# Cloud bodies are "white/silver" per spec section 8, but the reference picture
# is warmer than that word suggests. Measured on the mockup inside the icon box
# (320,532,560,672), band by band:
#   cloud zone, L 200-256  R 239 G 216 B 180   (R-B 60)
#   cloud zone, L 140-200  R 199 G 167 B 125   (R-B 74)
#   cloud zone, L  60-140  R 122 G  99 B  71   (R-B 51)
# so the lit top is a warm white and only the shadowed base is grey-brown. The
# previous cool silver (202,202,205 -> R-B -3) is what kept the whole icon at
# 11.9% gold against the mockup's 49.8%, and it read as stock Android artwork.
# These three stops are the mockup's own bands, rounded; the top is still light
# enough to be called white.
CLOUD_TOP = (246, 236, 214)
CLOUD_MID = (206, 190, 164)
CLOUD_BOT = (104, 88, 66)
RAIN = (224, 176, 92)
SNOW = (238, 232, 218)
LIGHTNING = (255, 226, 150)
FOG = (198, 170, 120)


def blank():
    return Image.new("RGBA", (S, S), (0, 0, 0, 0))


_GRID = {}


def grid():
    """The SxS coordinate grid, built once.

    Every radial()/cloud() call used to re-run np.mgrid, which allocates two
    int64 planes (8 MB each at SS=4) plus float copies. That is harmless until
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
    transparent at r_out. Without it the layer is a soft glow (a_in -> a_out).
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


def sun(base, cx, cy, r, glow=True, rays=True, glow_scale=3.4):
    if glow:
        base = over(base, radial(0, r * glow_scale, GOLD, (255, 217, 120), a_in=205, a_out=0, cx=cx, cy=cy))
        base = over(base, radial(0, r * 1.9, GOLD_HI, GOLD, a_in=140, a_out=0, cx=cx, cy=cy))
    if rays:
        lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        d = ImageDraw.Draw(lay)
        for i in range(12):
            ang = np.pi * 2 * i / 12
            r0, r1 = r * 1.42, r * 2.05
            w = S * 0.012
            p0 = (cx + np.cos(ang) * r0, cy + np.sin(ang) * r0)
            p1 = (cx + np.cos(ang) * r1, cy + np.sin(ang) * r1)
            d.line([p0, p1], fill=GOLD + (215,), width=int(w))
        lay = lay.filter(ImageFilter.GaussianBlur(S * 0.006))
        base = Image.alpha_composite(base, lay)
    # Body. On the real screen the disc read as a small brownish dot: the old
    # gradient fell all the way to GOLD_DEEP across the whole radius, so almost
    # every pixel of the sun was in shadow. Keep the disc bright gold and put
    # the deep tone only in the outer rim, where it still reads as an edge.
    base = over(base, radial(0, r * 1.07, GOLD_HI, GOLD, a_in=255, cx=cx, cy=cy, hard=True))
    base = over(base, radial(r * 0.78, r * 1.07, GOLD, GOLD_DEEP, a_in=255,
                             a_out=255, cx=cx, cy=cy, hard=True))
    # Hot core, wide enough to survive being scaled down to 104dp on AMOLED.
    # Not white: the mockup's brightest sun pixels are R252 G224 B141, so a
    # near-white core flattened the disc into a pale bulb.
    base = over(base, radial(0, r * 0.80, (255, 240, 190), GOLD_HI, a_in=255, a_out=0, cx=cx, cy=cy))
    base = over(base, radial(0, r * 0.42, (255, 234, 172), (255, 226, 150), a_in=225, a_out=0, cx=cx, cy=cy))
    return base


def star(base, cx, cy, r):
    """A four-point sparkle: a blurred cross plus a hot core."""
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    d.line([(cx - r * 2.6, cy), (cx + r * 2.6, cy)], fill=GOLD_HI + (200,), width=int(r * 0.5))
    d.line([(cx, cy - r * 2.6), (cx, cy + r * 2.6)], fill=GOLD_HI + (200,), width=int(r * 0.5))
    base = Image.alpha_composite(base, lay.filter(ImageFilter.GaussianBlur(r * 0.55)))
    return over(base, radial(0, r, (255, 246, 224), GOLD_HI, a_in=255, cx=cx, cy=cy, hard=True))


def moon(base, cx, cy, r):
    """Full moon: a warm disc with a shaded limb, three maria and a gold glow.

    A crescent was built first and failed on the real screen. On a black card
    the eye completes the concave cut into a circle, so "clear night" read as
    an eclipse - a dark disc with one bright edge (see the device capture in
    docs/review/icons/). A lit disc cannot be misread, fills the 104dp tile the
    way the sun does, and is the same shape language the reference uses for its
    day icon.
    """
    yy, xx = grid()
    d = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)
    # Explicit disc mask. radial(hard=True) fades from r_in outward, so with
    # r_in=0 - the form the sun uses, where a second opaque ring supplies the
    # edge - it is a linear falloff everywhere and the moon came out as a soft
    # ball with no limb.
    disc = np.zeros((S, S, 4), np.float32)
    disc[..., :3] = np.array(MOON, np.float32)
    disc[..., 3] = np.clip((r * 1.04 - d) / (r * 0.10), 0, 1) * 255.0
    # Limb darkening only in the outer quarter of the radius: a ramp across the
    # whole disc turns the moon brown.
    edge = np.clip((d - r * 0.74) / (r * 0.30), 0, 1)[..., None]
    disc[..., :3] = disc[..., :3] * (1 - edge) + np.array(MOON_DARK, np.float32) * edge
    # Maria, off-centre, so the disc is not a coin.
    for mx, my, mr, md in ((-0.26, -0.20, 0.26, 0.22), (0.20, 0.06, 0.20, 0.17),
                           (0.00, 0.44, 0.16, 0.14), (-0.34, 0.30, 0.13, 0.12)):
        patch = np.clip(1.0 - np.sqrt((xx - (cx + mx * r)) ** 2
                                     + (yy - (cy + my * r)) ** 2) / (mr * r), 0, 1) ** 1.5
        disc[..., :3] *= (1.0 - md * patch[..., None])
    # Near-side highlight, upper left: the same light direction as the sun.
    hot = np.clip(1.0 - np.sqrt((xx - (cx - r * 0.30)) ** 2
                                + (yy - (cy - r * 0.34)) ** 2) / (r * 0.85), 0, 1) ** 1.6
    disc[..., :3] = (disc[..., :3] * (1 - 0.30 * hot[..., None])
                     + np.array((255, 252, 240), np.float32) * (0.30 * hot[..., None]))
    disc = disc.clip(0, 255).astype(np.uint8)
    glow = np.asarray(Image.fromarray(disc, "RGBA").filter(ImageFilter.GaussianBlur(r * 0.46)),
                      np.float32)
    glow[..., :3] = np.array(GOLD, np.float32)
    glow[..., 3] *= 0.62
    base = over(base, glow.clip(0, 255).astype(np.uint8))
    return over(base, disc)


def cloud(base, cx, cy, scale, tint=None, dim=0.0):
    """Layered silver cloud with a vertical gradient and a soft top highlight."""
    blobs = [
        (-0.52, 0.10, 0.36), (-0.20, -0.16, 0.50), (0.18, -0.22, 0.56),
        (0.52, 0.02, 0.40), (0.02, 0.16, 0.44), (-0.62, 0.24, 0.28),
    ]
    m = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(m)
    for bx, by, br in blobs:
        x = cx + bx * scale * 2
        y = cy + by * scale * 2
        rr = br * scale * 2
        d.ellipse([x - rr, y - rr, x + rr, y + rr], fill=255)
    # Flatten the base, but only as wide as the body: the previous full-width
    # rectangle is what produced the trapezoid slab seen on the device.
    d.rectangle([cx - scale * 1.45, cy + scale * 0.26, cx + scale * 1.45, cy + scale * 0.62], fill=255)
    d.ellipse([cx - scale * 1.55, cy + scale * 0.10, cx + scale * 1.55, cy + scale * 0.90], fill=255)
    m = m.filter(ImageFilter.GaussianBlur(S * 0.012))

    yy, xx = grid()
    top, bot = cy - scale * 0.90, cy + scale * 0.90
    t = np.clip((yy - top) / max(1e-6, bot - top), 0, 1)[..., None]
    c_top = np.array(tint or CLOUD_TOP, np.float32)
    c_mid = np.array(tint or CLOUD_MID, np.float32)
    c_bot = np.array(tint or CLOUD_BOT, np.float32)
    rgb = np.where(t < 0.55,
                   c_top * (1 - t / 0.55) + c_mid * (t / 0.55),
                   c_mid * (1 - (t - 0.55) / 0.45) + c_bot * ((t - 0.55) / 0.45))
    if dim:
        rgb = rgb * (1.0 - dim)
    # Warm gold underlight along the bottom edge: the cloud is lit from below by
    # the same gold as the digits, which is what ties the two together.
    under = np.clip((t - 0.40) / 0.60, 0, 1) ** 1.4
    rgb = rgb * (1.0 - 0.85 * under) + np.array(GOLD_DEEP, np.float32) * (0.85 * under)
    # Specular dome: a bright core high on the body, the "volume" cue.
    dome = np.clip(1.0 - ((t - 0.30) / 0.34) ** 2, 0, 1) ** 1.2
    rgb = rgb * (1.0 - 0.52 * dome) + np.array((250, 252, 255), np.float32) * (0.52 * dome)
    # Second, cooler lobe on the left flank. One symmetric dome reads as a flat
    # gradient ramp; the offset lobe is what gives the body a lit side and a
    # shaded side, i.e. actual volume, at 104dp on AMOLED.
    side = np.clip(1.0 - np.abs((xx - cx) / (scale * 2.0) + 0.40) / 0.60, 0, 1)
    # NB: t already carries a trailing axis; broadcasting side against it as-is
    # would build an (S, S, S) cube and OOM the generator.
    lobe = (np.clip(1.0 - ((t - 0.34) / 0.26) ** 2, 0, 1) ** 1.3) * side[..., None]
    rgb = rgb * (1.0 - 0.32 * lobe) + np.array((236, 238, 245), np.float32) * (0.32 * lobe)
    # Gold rim light along the top edge. On the real screen the cloud read as a
    # plain white silhouette because nothing separated it from the black body;
    # this warm contour is what gives it the Black & Gold edge the mockup has.
    # Widened so it stays a *soft* band rather than a hard 1px contour once the
    # 256px master is scaled down to 104dp.
    rim = np.clip(1.0 - np.abs(t - 0.075) / 0.145, 0, 1)
    rgb = rgb * (1.0 - 0.78 * rim) + np.array(GOLD_HI, np.float32) * (0.78 * rim)
    # A second, weaker warm band just under the rim: two soft gold contours read
    # as reflected light off the body, one alone reads as an outline.
    rim2 = np.clip(1.0 - np.abs(t - 0.190) / 0.080, 0, 1) * 0.28
    rgb = rgb * (1.0 - rim2) + np.array(GOLD, np.float32) * rim2
    # And a cooler silver flank below the rim, so the top reads as lit rather
    # than as a flat gradient ramp.
    flank = np.clip(1.0 - np.abs(t - 0.28) / 0.185, 0, 1)
    rgb = rgb * (1.0 - 0.40 * flank) + np.array((224, 228, 238), np.float32) * (0.40 * flank)
    mask = np.asarray(m).astype(np.float32)[..., None] / 255.0
    layer = np.dstack([rgb.clip(0, 255), mask[..., 0] * 255]).astype(np.uint8)

    a = np.asarray(base, np.float32)
    l = np.asarray(Image.fromarray(layer, "RGBA"), np.float32)
    out = l[..., 3:] / 255.0 * l[..., :3] + (1 - l[..., 3:] / 255.0) * a[..., :3]
    na = l[..., 3:] + a[..., 3:] * (1 - l[..., 3:] / 255.0)
    res = np.dstack([out, na]).clip(0, 255).astype(np.uint8)
    return Image.fromarray(res, "RGBA")


def streaks(base, color, count, x0, x1, y0, y1, slant, length, width, alpha=225):
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    for i in range(count):
        f = (i + 0.5) / count
        x = x0 + (x1 - x0) * f
        y = y0 + (y1 - y0) * ((i % 2) * 0.28)
        d.line([(x, y), (x + slant * length, y + length)],
               fill=color + (alpha,), width=int(width))
    return Image.alpha_composite(base, lay.filter(ImageFilter.GaussianBlur(S * 0.003)))


def dots(base, color, count, x0, x1, y0, y1, r, alpha=240):
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    for i in range(count):
        f = (i + 0.5) / count
        x = x0 + (x1 - x0) * f
        y = y0 + (y1 - y0) * ((i % 3) / 3.0)
        d.ellipse([x - r, y - r, x + r, y + r], fill=color + (alpha,))
    return Image.alpha_composite(base, lay)


def bolt(base, cx, cy, s):
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    pts = [(0.10, -1.0), (-0.52, 0.10), (-0.06, 0.10), (-0.24, 1.0),
           (0.56, -0.16), (0.10, -0.16), (0.62, -1.0)]
    d.polygon([(cx + px * s, cy + py * s) for px, py in pts], fill=LIGHTNING + (255,))
    lay = lay.filter(ImageFilter.GaussianBlur(S * 0.006))
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    glow.alpha_composite(lay.filter(ImageFilter.GaussianBlur(S * 0.028)))
    base = Image.alpha_composite(base, glow)
    return Image.alpha_composite(base, lay)


# ---------------------------------------------------------------- icons ----
def icon_clear_day():
    # A standalone sun fills the tile on its own, so its halo has to stay well
    # inside the canvas: at the default glow_scale the disc bled to the corners
    # and the icon read as a flat gold square rather than a light source.
    return sun(blank(), S * 0.5, S * 0.5, S * 0.205, glow_scale=2.15)


def _drop_shadow(base, cx, cy, scale):
    """Soft contact shadow so the cloud sits above the surface, not on it."""
    yy, xx = grid()
    d = ((xx - cx) / (scale * 2.5)) ** 2 + ((yy - (cy + scale * 1.15)) / (scale * 0.55)) ** 2
    a = np.clip(1.0 - d, 0, 1) ** 1.6 * 150
    # Warm, not neutral: a pure black shadow cooled the icon down and pulled it
    # back toward stock Android artwork.
    rgb = np.array(GOLD_DEEP, np.float32) * 0.55
    layer = np.dstack([
        np.full_like(a, rgb[0]), np.full_like(a, rgb[1]), np.full_like(a, rgb[2]), a
    ]).astype(np.uint8)
    return over(base, layer)


def icon_partly_cloudy():
    """The reference icon: a volumetric gold sun behind a silver cloud.

    This is also the fallback the home screen widget shows before any weather
    arrives, so it carries the Black & Gold look on its own.
    """
    b = blank()
    # The sun is the hero of this icon. Measured on a real screenshot the
    # previous version was only 24% gold against 76% white cloud: the body was
    # so large and so high that it buried the disc. So the sun now sits high and
    # left with a generous exposed area, and the cloud is small, low and right.
    b = over(b, radial(0, S * 0.50, GOLD, (255, 214, 118), a_in=170, a_out=0,
                       cx=S * 0.335, cy=S * 0.315))
    b = sun(b, S * 0.335, S * 0.315, S * 0.225, glow=False, rays=True)
    b = _drop_shadow(b, S * 0.615, S * 0.705, S * 0.175)
    return cloud(b, S * 0.615, S * 0.705, S * 0.175)


def icon_overcast():
    b = cloud(blank(), S * 0.44, S * 0.40, S * 0.225, dim=0.18)
    b = cloud(b, S * 0.56, S * 0.58, S * 0.255)
    return b


def icon_rain():
    b = cloud(blank(), S * 0.50, S * 0.44, S * 0.245)
    return streaks(b, RAIN, 4, S * 0.30, S * 0.70, S * 0.68, S * 0.70, 0.34, S * 0.085, S * 0.022)


def icon_heavy_rain():
    b = cloud(blank(), S * 0.50, S * 0.40, S * 0.235, dim=0.12)
    b = streaks(b, RAIN, 6, S * 0.26, S * 0.74, S * 0.60, S * 0.62, 0.38, S * 0.115, S * 0.026)
    b = streaks(b, GOLD, 3, S * 0.32, S * 0.68, S * 0.78, S * 0.80, 0.38, S * 0.115, S * 0.030, 200)
    return b


def icon_snow():
    b = cloud(blank(), S * 0.50, S * 0.44, S * 0.245, tint=(226, 230, 238))
    return dots(b, SNOW, 4, S * 0.30, S * 0.70, S * 0.70, S * 0.82, S * 0.028)


def icon_thunder():
    b = cloud(blank(), S * 0.50, S * 0.40, S * 0.235, dim=0.14)
    b = bolt(b, S * 0.52, S * 0.70, S * 0.115)
    return streaks(b, GOLD, 2, S * 0.24, S * 0.34, S * 0.62, S * 0.64, 0.38, S * 0.085, S * 0.020, 170)


def icon_fog():
    b = cloud(blank(), S * 0.50, S * 0.36, S * 0.215, dim=0.22)
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    for i, (fy, fw, a) in enumerate([(0.63, 0.80, 190), (0.72, 0.66, 165), (0.81, 0.74, 140)]):
        w = S * fw
        d.line([(S * 0.5 - w / 2, S * fy), (S * 0.5 + w / 2, S * fy)],
               fill=FOG + (a,), width=int(S * 0.030))
    return Image.alpha_composite(b, lay.filter(ImageFilter.GaussianBlur(S * 0.006)))


def icon_clear_night():
    b = moon(blank(), S * 0.47, S * 0.47, S * 0.225)
    for sx, sy, sr in ((0.795, 0.235, 0.020), (0.205, 0.700, 0.015), (0.775, 0.735, 0.012)):
        b = star(b, S * sx, S * sy, S * sr)
    return b


def icon_night_cloudy():
    b = moon(blank(), S * 0.34, S * 0.31, S * 0.165)
    b = star(b, S * 0.775, S * 0.215, S * 0.016)
    return cloud(b, S * 0.55, S * 0.60, S * 0.235, dim=0.10)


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
    os.makedirs(OUT, exist_ok=True)
    for name, fn in ICONS.items():
        im = fn().resize((SIZE, SIZE), Image.LANCZOS)
        im.save(os.path.join(OUT, f"{name}.webp"), "WEBP", lossless=True, quality=100, method=6)
        print(f"  {name}.webp  coverage={100*(np.asarray(im)[:,:,3]>8).mean():.1f}%")
        del im
        gc.collect()
    print("icons ->", OUT)


if __name__ == "__main__":
    main()