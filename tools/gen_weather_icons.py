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
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = "app/src/main/res/drawable-nodpi"
SIZE = 256
SS = 4                      # supersample
S = SIZE * SS

GOLD_HI = (255, 226, 150)
GOLD = (214, 168, 75)
GOLD_DEEP = (160, 112, 48)
MOON = (232, 216, 178)
MOON_DARK = (150, 132, 98)
CLOUD_TOP = (245, 241, 232)
CLOUD_MID = (196, 192, 184)
CLOUD_BOT = (108, 105, 99)
RAIN = (168, 186, 205)
SNOW = (226, 232, 240)
LIGHTNING = (255, 226, 150)
FOG = (150, 146, 138)


def blank():
    return Image.new("RGBA", (S, S), (0, 0, 0, 0))


def radial(r_in, r_out, c_in, c_out, a_in=255, a_out=0, cx=None, cy=None, hard=False):
    """Radial fill in numpy RGBA.

    hard=True makes a solid disc: fully opaque out to r_in, then fading to fully
    transparent at r_out. Without it the layer is a soft glow (a_in -> a_out).
    """
    cx = S / 2 if cx is None else cx
    cy = S / 2 if cy is None else cy
    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32)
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


def sun(base, cx, cy, r, glow=True, rays=True):
    if glow:
        base = over(base, radial(0, r * 2.9, GOLD, (255, 217, 120), a_in=115, a_out=0, cx=cx, cy=cy))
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
    # body: bright hot centre falling to deep gold at the rim
    base = over(base, radial(0, r * 1.07, GOLD_HI, GOLD_DEEP, a_in=255, cx=cx, cy=cy, hard=True))
    base = over(base, radial(0, r * 0.55, (255, 244, 214), GOLD_HI, a_in=210, a_out=0, cx=cx, cy=cy))
    return base


def moon(base, cx, cy, r):
    base = over(base, radial(0, r * 2.6, GOLD, (255, 217, 120), a_in=95, a_out=0, cx=cx, cy=cy))
    base = over(base, radial(0, r * 1.07, MOON, MOON_DARK, a_in=255, cx=cx, cy=cy, hard=True))
    # crescent bite
    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32)
    bite = ((xx - (cx + r * 0.62)) ** 2 + (yy - (cy - r * 0.30)) ** 2) < (r * 0.92) ** 2
    a = np.asarray(base).copy()
    a[bite, 3] = 0
    base = Image.fromarray(a, "RGBA")
    return base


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
    # flatten the base into a straight bottom edge, like real cloud art
    d.rectangle([cx - scale * 2, cy + scale * 0.28, cx + scale * 2, cy + scale * 0.95], fill=255)
    m = m.filter(ImageFilter.GaussianBlur(S * 0.004))

    yy = np.mgrid[0:S, 0:S][0].astype(np.float32)
    top, bot = cy - scale * 0.95, cy + scale * 0.95
    t = np.clip((yy - top) / max(1e-6, bot - top), 0, 1)[..., None]
    c_top = np.array(tint or CLOUD_TOP, np.float32)
    c_mid = np.array(tint or CLOUD_MID, np.float32)
    c_bot = np.array(tint or CLOUD_BOT, np.float32)
    rgb = np.where(t < 0.55,
                   c_top * (1 - t / 0.55) + c_mid * (t / 0.55),
                   c_mid * (1 - (t - 0.55) / 0.45) + c_bot * ((t - 0.55) / 0.45))
    if dim:
        rgb = rgb * (1.0 - dim)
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
    return sun(blank(), S * 0.5, S * 0.5, S * 0.20)


def icon_partly_cloudy():
    b = sun(blank(), S * 0.36, S * 0.34, S * 0.155, rays=True)
    return cloud(b, S * 0.54, S * 0.60, S * 0.235)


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
    return moon(blank(), S * 0.52, S * 0.50, S * 0.195)


def icon_night_cloudy():
    b = moon(blank(), S * 0.36, S * 0.33, S * 0.135)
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
    print("icons ->", OUT)


if __name__ == "__main__":
    main()