"""Generate metallic-gold split-flap digit WebP assets (0-9) for the widget.

Colours and the vertical gradient stops are measured from the reference mockup
(tools/analyze3.py): bright gold near the top, darkening to ~#AB7B38 at 67%,
lifting again toward the bottom. The split-flap seam sits at 49.8% of the digit
height (measured), so the seam is drawn into the asset itself.
"""
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = "app/src/main/res/drawable-nodpi"

# Metallic gold gradient measured from the mockup (top -> bottom).
GRAD = [
    (0.00, (0xA8, 0x70, 0x30)),
    (0.18, (0xC0, 0x90, 0x50)),
    (0.42, (0xE8, 0xBE, 0x76)),
    (0.50, (0xF0, 0xD0, 0x90)),
    (0.56, (0xB3, 0x84, 0x40)),
    (0.68, (0xA0, 0x70, 0x30)),
    (0.84, (0xC6, 0x9A, 0x56)),
    (1.00, (0xD0, 0xA0, 0x60)),
]
EDGE_SHADOW = (0x2E, 0x20, 0x0C)
GOLD_HALO = (0xC8, 0x96, 0x3E)
SEAM = (0x06, 0x05, 0x04)
SEAM_HI = (0x8A, 0x6A, 0x34)
SPECULAR = (0xFF, 0xE6, 0xA8)

# The two silver themes in the second reference sheet. Their digits are neutral
# chrome, so they cannot be made from the gold gradient by tinting: a tint can
# only pull channels down, and the result would be dirty bronze. These are
# separate gradients, sampled row by row inside the digit strokes of
# etalon/Роскошный погодный UI в трёх темах.png:
#
#   Platinum  236 -> 226 -> 218 -> 202 -> 194 -> 182 -> 172 -> ... -> 212
#   Carbon    220 -> 211 -> 202 -> 192 -> 176 -> 164 -> 157 -> 118 -> ... -> 138
#
# Both are a shallow V around the seam; Carbon falls further below it, which is
# the whole visual difference between "bright platinum" and "dark steel".
SILVER_PLATINUM = [
    (0.00, (0xB4, 0xB5, 0xB8)),
    (0.12, (0xE7, 0xE8, 0xEA)),
    (0.30, (0xDA, 0xDB, 0xDD)),
    (0.44, (0xC3, 0xC4, 0xC7)),
    (0.54, (0xAA, 0xAB, 0xAF)),
    (0.64, (0xAB, 0xAC, 0xB0)),
    (0.78, (0xC2, 0xC3, 0xC7)),
    (0.88, (0xD5, 0xD6, 0xD9)),
    (1.00, (0xE2, 0xE3, 0xE6)),
]
SILVER_CARBON = [
    (0.00, (0x8E, 0x8F, 0x92)),
    (0.12, (0xD5, 0xD6, 0xD9)),
    (0.30, (0xC3, 0xC4, 0xC7)),
    (0.44, (0xA9, 0xAA, 0xAD)),
    (0.54, (0x90, 0x91, 0x94)),
    (0.66, (0x74, 0x75, 0x78)),
    (0.78, (0x7D, 0x7E, 0x81)),
    (0.88, (0x8A, 0x8B, 0x8E)),
    (1.00, (0x9A, 0x9B, 0x9E)),
]

# theme -> the parts of the render that are not gold. Defaults below are the
# gold values, so Classic/AMOLED/Luxury render byte-for-byte as before.
PALETTES = {
    "platinum": dict(
        grad=SILVER_PLATINUM,
        edge_shadow=(0x16, 0x19, 0x1F),
        halo_color=(0x86, 0x92, 0xA4),
        specular=(0xFF, 0xFF, 0xFF),
    ),
    "carbon": dict(
        grad=SILVER_CARBON,
        edge_shadow=(0x10, 0x12, 0x16),
        halo_color=(0x6E, 0x77, 0x84),
        specular=(0xFF, 0xFF, 0xFF),
    ),
}

# theme -> (brightness multiplier, shadow strength, glow strength, tint)
#
# Luxury must read as visibly richer than Classic, so it gets a stronger
# specular, a deeper seam shadow and a warmer halo. AMOLED is the opposite: a
# muted #B78A38 gold over true black with almost no glow, so it stays the most
# economical of the three on a real AMOLED panel.
THEMES = {
    "classic": (1.00, 1.00, 0.40, (0xFF, 0xFF, 0xFF)),
    "luxury": (1.10, 1.45, 0.80, (0xFF, 0xF6, 0xE4)),
    "amoled": (0.62, 0.50, 0.10, (0xB7, 0x8A, 0x38)),

    # The bright end of the gold-intensity slider.
    #
    # Only this direction needs its own pixels. RemoteViews can dim an already
    # rendered digit - View.setAlpha is a @RemotableViewMethod (View.java:19798),
    # so the dim bucket is the normal asset at alpha 0.72 - but it cannot
    # brighten one: ImageView.setColorFilter(int) composites SRC_ATOP, which
    # would flatten the metal to a single colour, and that is exactly the look
    # spec section 4 rules out. So the top bucket is a second baked set.
    #
    # Invariant: a bright set varies ONLY `mult` (and for AMOLED `tint`), never
    # shadow_k or glow_k. Alpha is a function of the glyph mask plus those two
    # coefficients - the drop shadow at int(190*shadow_k) and the halo at
    # int(150*glow_k) - so holding them fixed makes the bright alpha bit-identical
    # to its own theme, and the approved geometry travels with it. The first
    # attempt here did break it: raising luxury's glow_k 0.80 -> 1.00 lengthened
    # the halo tail, digit 4 measured 191 px instead of 189 at the alpha>8 bound,
    # and the 44 pair dropped from 5.4 dp to 3.9 dp, under the >= 5 dp floor the
    # V3 digit growth was accepted against. `mult` and `tint` touch rgb only.
    "classic_bright": (1.22, 1.00, 0.40, (0xFF, 0xFF, 0xFF)),
    "luxury_bright": (1.32, 1.45, 0.80, (0xFF, 0xF6, 0xE4)),
    "amoled_bright": (0.80, 0.50, 0.10, (0xC7, 0x9A, 0x46)),

    # Silver themes. The normal/bright pair of each theme shares shadow_k and
    # glow_k on purpose: that keeps the alpha footprint (bevel, seam shadow and
    # halo) bit-identical between buckets, so the intensity slider changes the
    # metal and never the glyph size - the invariant the gold bright sets follow.
    "platinum": (1.00, 1.25, 0.65, (0xFF, 0xFF, 0xFF)),
    "platinum_bright": (1.12, 1.25, 0.65, (0xFF, 0xFF, 0xFF)),
    "carbon": (0.92, 1.30, 0.45, (0xFF, 0xFF, 0xFF)),
    "carbon_bright": (1.06, 1.30, 0.45, (0xFF, 0xFF, 0xFF)),
}

# Themes whose committed asset is not the raw render.
#
# The Luxury digits were grown to the mockup weight in c988780 (glyph x1.06,
# alpha field +2 px per side horizontally, +7 vertically), and the tool that
# derived that recipe, tools/digit_sweep.py, reads and writes the drawable
# folder. Before this table existed, `python3 tools/gen_digits.py` handed back
# the pre-growth digits for those ten files: the regeneration path silently
# undid an approved decision, which is how this run started. Applying the same
# pass here makes one command reproduce exactly what is committed.
#
# Needs scipy - digit_sweep imports ndimage from it.
#
# Classic and AMOLED are deliberately NOT in here, and the attempt is why.
# Measured by alpha they looked like a glow difference - at alpha>8 the three
# themes fill 76.3 %, 73.9 % and 87.2 % of the canvas, which "минимум glow"
# (clock.md §54) would excuse - but at alpha>200, where only the solid glyph
# counts, Classic and AMOLED are identical to each other at 68.2 % and both
# 13 % under Luxury's 77.4 %. Same canvas, same ImageView, fitCenter: switching
# theme shrinks the clock. Size is not a theme axis.
#
# Reusing this pass to close that gap does not work. `digit_sweep.grow` dilates
# a binary alpha mask with a rectangular structuring element, and a rectangular
# SE on a curved boundary throws a radial comb. Luxury hides it because its
# glow_k=0.80 leaves a soft ramp for the recolour step to blend; Classic at 0.40
# and AMOLED at 0.10 have hard edges, so the comb survives into the asset.
# Rendered digit 3, grown with (1.06, 2, 7): a starburst around the whole glyph
# and a visible blocky offset across the seam. Confirmed on the device in the
# Classic theme, not just in the file.
#
# The fix is to render those themes' glyphs larger at the source - the mask is
# built at SCALE=4 and downscaled, so it stays clean - not to post-warp the
# asset. That is what INK_BOX below does, and this table stays Luxury-only.
GROW = {
    "luxury": (1.06, 2, 7),
    "luxury_bright": (1.06, 2, 7),
}

H = 256           # final digit height in px
SCALE = 4         # supersampling factor for the glyph mask
W = int(H * 0.66) # final digit width in px
PAD = 14          # room for the drop shadow
SEAM_AT = 0.498# measured split-flap position
# How much of the cell the glyph ink may occupy, horizontally. This is the
# single knob for the gap between two digits inside one card: measured on the
# POCO at GLYPH_FILL=0.80 the gap came out at 47px against a 63px digit, i.e.
# 75% of a digit width. 0.85 brings it to roughly 28px, matching the reference.
GLYPH_FILL = 0.92
# Per-theme ink box: (horizontal fill of the cell, vertical stretch on top of
# the font's own aspect).
#
# Classic and AMOLED are drawn bigger than the default because Luxury's
# approved growth (1.06, 2, 7) took its solid body to 223 px tall and the other
# two stayed at 196 px - same canvas, same ImageView, fitCenter, so switching
# theme shrank the clock by 13 %. Growing them here rather than post-warping
# the asset is the whole point: the mask is built at SCALE=4 and downscaled
# once, so there is no binary dilation and no rectangular-SE comb on the curve.
#
# 0.99 is the ceiling, not a choice - ink wider than the cell is clipped by the
# mask itself. The missing height is then paid with the vertical stretch, which
# is what Luxury's own anisotropic (2, 7) growth did to it anyway: Luxury ends
# up 4.2 % taller-for-its-width than the raw font, and 1.05 puts these two at
# 142x223 against Luxury's 144x223, digit by digit.
INK_BOX = {
    "classic": (0.99, 1.05),
    "classic_bright": (0.99, 1.05),
    "amoled": (0.99, 1.05),
    "amoled_bright": (0.99, 1.05),
    # The silver themes are new, so they take the same source-side ink box as
    # Classic/AMOLED and start on the same clock size as the approved Luxury
    # digits without a post-warp.
    "platinum": (0.99, 1.05),
    "platinum_bright": (0.99, 1.05),
    "carbon": (0.99, 1.05),
    "carbon_bright": (0.99, 1.05),
}
FONT_PATH = "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"


def grad_at(t, grad=GRAD):
    """Sample the metallic gradient at t in [0, 1]."""
    t = min(1.0, max(0.0, t))
    for i in range(len(grad) - 1):
        t0, c0 = grad[i]
        t1, c1 = grad[i + 1]
        if t0 <= t <= t1:
            f = 0.0 if t1 == t0 else (t - t0) / (t1 - t0)
            return tuple(c0[k] + (c1[k] - c0[k]) * f for k in range(3))
    return grad[-1][1]


def vertical_gradient(w, h, mult):
    """Solid image whose colour varies only with y - the metal shading."""
    stops = []
    for i in range(h):
        c = grad_at(i / max(1, h - 1))
        stops.append(tuple(min(255, max(0, round(v * mult))) for v in c))
    return Image.fromarray(
        np.repeat(np.array(stops, dtype=np.uint8)[:, None, :], w, axis=1)
    )


def glyph_mask(ch, fill=GLYPH_FILL, stretch=1.0):
    """Alpha mask of ch, optically scaled so every digit fills the same box."""
    font = ImageFont.truetype(FONT_PATH, int(H * SCALE * 0.98))
    bbox = font.getbbox(ch)
    glyph_w = max(1, bbox[2] - bbox[0])
    size = int(H * SCALE * 0.98 * (W * SCALE * fill) / glyph_w)
    font = ImageFont.truetype(FONT_PATH, size)
    bb = font.getbbox(ch)

    mask = Image.new("L", (W * SCALE, H * SCALE), 0)
    ImageDraw.Draw(mask).text(
        ((W * SCALE - (bb[2] + bb[0])) / 2, (H * SCALE - (bb[3] + bb[1])) / 2),
        ch, font=font, fill=255,
    )
    if stretch == 1.0:
        return mask.resize((W, H), Image.LANCZOS)
    # Stretch about the glyph centre; the cell itself stays H tall.
    tall = mask.resize((W, int(round(H * stretch))), Image.LANCZOS)
    out = Image.new("L", (W, H), 0)
    out.paste(tall, (0, (H - tall.height) // 2))
    return out


def _masked(layer, alpha_mask):
    """Return layer restricted to alpha_mask (both "L")."""
    layer.paste(Image.new("RGBA", layer.size, (0, 0, 0, 0)), (0, 0), alpha_mask)
    return layer


def render_digit(ch, mult, shadow_k, glow_k, tint=(0xFF, 0xFF, 0xFF),
                 fill=GLYPH_FILL, stretch=1.0, grad=GRAD,
                 edge_shadow=EDGE_SHADOW, halo_color=GOLD_HALO,
                 specular=SPECULAR):
    """Compose the digit entirely in float RGBA so shading never eats the alpha."""
    mask = np.asarray(glyph_mask(ch, fill, stretch), dtype=np.float32) / 255.0

    # Metallic base colour, varying only with y.
    stops = np.array(
        [grad_at(i / max(1, H - 1), grad) for i in range(H)], dtype=np.float32
    )
    rgb = np.repeat(stops[:, None, :], W, axis=1)
    # Theme tint multiplies towards the theme's own gold, so AMOLED can sit at
    # a muted #B78A38 instead of just "the same gold, darker".
    t = np.array(tint, np.float32) / 255.0
    rgb = rgb * (t + (1.0 - t) * 0.25)
    rgb *= mult

    # Bevel: darken the outer contour using an inward-shifted copy of the mask.
    soft = np.asarray(
        Image.fromarray((mask * 255).astype(np.uint8)).filter(
            ImageFilter.GaussianBlur(2.2)
        ),
        dtype=np.float32,
    ) / 255.0
    ring = np.clip(mask - soft, 0.0, 1.0) * (0.95 * shadow_k)
    rgb = rgb * (1.0 - ring[..., None]) + np.array(edge_shadow, np.float32) * ring[..., None]

    # Specular highlight along the upper edge of the stroke. Luxury pushes this
    # hardest: the bright band just above the seam is what reads as "metal".
    shifted = np.zeros_like(mask)
    shifted[2:, :] = mask[:-2, :]
    spec_k = 0.45 * shadow_k * (1.35 if glow_k > 0.6 else 1.0)
    spec = np.clip((mask - shifted) * 2.0, 0.0, 1.0) * spec_k
    spec_col = np.array(specular, np.float32) * (0.75 + 0.25 * t)
    rgb = rgb * (1.0 - spec[..., None]) + spec_col * spec[..., None]

    # Split-flap seam across the horizontal centre.
    ym = int(H * SEAM_AT)
    seam = np.zeros((H, 1), np.float32)
    seam[max(0, ym - 1):ym + 2, :] = 1.0
    seam[max(0, ym - 2), :] = 0.45
    seam = np.repeat(seam, W, axis=1)
    # A deeper, slightly wider shadow band under the seam gives Luxury its lift.
    depth = 2.0 if glow_k > 0.6 else 1.0
    soft_seam = np.zeros((H, W), np.float32)
    ym_d = int(H * SEAM_AT)
    soft_seam[ym_d + 1:ym_d + 1 + int(depth), :] = 0.55
    rgb = rgb * (1.0 - soft_seam[..., None]) + np.array(SEAM, np.float32) * soft_seam[..., None]
    rgb = rgb * (1.0 - seam[..., None]) + np.array(SEAM, np.float32) * seam[..., None]

    digit = np.dstack([
        rgb.clip(0, 255).astype(np.uint8),
        (mask * 255).astype(np.uint8),
    ])
    digit_img = Image.fromarray(digit, "RGBA")

    canvas = Image.new("RGBA", (W + PAD * 2, H + PAD * 2), (0, 0, 0, 0))

    # Soft drop shadow beneath the glyph.
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    shadow.paste(
        Image.new("RGBA", (W, H), (0, 0, 0, int(190 * shadow_k))),
        (PAD, PAD), Image.fromarray((mask * 255).astype(np.uint8)),
    )
    canvas.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(5)))

    # Warm halo so the gold lifts off the matte black panel instead of looking
    # like a flat sticker. Kept subtle - black must still dominate (spec §3).
    if glow_k > 0:
        halo = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
        halo.paste(
            Image.new("RGBA", (W, H), halo_color + (int(150 * glow_k),)),
            (PAD, PAD), Image.fromarray((mask * 255).astype(np.uint8)),
        )
        canvas.alpha_composite(halo.filter(ImageFilter.GaussianBlur(9)))
        canvas.alpha_composite(halo.filter(ImageFilter.GaussianBlur(3)).point(
            lambda v: int(v * 0.55)))

    canvas.alpha_composite(digit_img, (PAD, PAD))
    return canvas


def grow_asset(path, ch, s, dx, dy, fill=GLYPH_FILL, stretch=1.0):
    """Re-apply the approved growth pass to one freshly rendered digit.

    The ink mask is rebuilt here rather than read off the asset: the file on
    disk is the composite, and its alpha is glyph+halo+shadow, which cannot be
    separated afterwards. sweep.recolour needs the glyph body on its own or it
    mistakes the blurred black drop shadow for ink.
    """
    import digit_sweep as sweep

    arr = np.asarray(Image.open(path).convert("RGBA")).astype(np.float64) / 255.0
    mask = np.asarray(glyph_mask(ch, fill, stretch), dtype=np.float64) / 255.0
    pad = Image.new("RGBA", (W + PAD * 2, H + PAD * 2), (0, 0, 0, 0))
    pad.paste(Image.fromarray((mask * 255).astype(np.uint8)), (PAD, PAD),
              Image.fromarray((mask * 255).astype(np.uint8)))
    pad.putalpha(Image.new("L", pad.size, 255))
    ink = sweep.warp(np.asarray(pad).astype(np.float64) / 255.0, s)[:, :, 0]

    warped = sweep.warp(arr, s)
    alpha, _, _ = sweep.grow(warped, dx, dy, 0.70)
    out = sweep.recolour(warped, alpha, ink)
    Image.fromarray(
        (out * 255).round().clip(0, 255).astype(np.uint8), "RGBA"
    ).save(path, "WEBP", lossless=True, quality=100, method=6)


def main():
    os.makedirs(OUT, exist_ok=True)
    for theme, (mult, shadow_k, glow_k, tint) in THEMES.items():
        fill, stretch = INK_BOX.get(theme, (GLYPH_FILL, 1.0))
        # The bright variants share their base theme's palette: the silver
        # gradient lives under "platinum"/"carbon", not "platinum_bright", so
        # without this strip the top bucket fell through to the gold default and
        # Platinum/Carbon brightened into gold digits.
        base = theme[:-7] if theme.endswith("_bright") else theme
        palette = PALETTES.get(base, {})
        for ch in "0123456789":
            path = os.path.join(OUT, f"digit_{ch}_{theme}.webp")
            render_digit(ch, mult, shadow_k, glow_k, tint, fill, stretch,
                         **palette).save(
                path, "WEBP", lossless=True, quality=100, method=6,
            )
            if theme in GROW:
                grow_asset(path, ch, *GROW[theme], fill=fill, stretch=stretch)
        note = f" (grown {GROW[theme]})" if theme in GROW else ""
        print(f"theme {theme}: 10 digits written{note} ink {fill}x{stretch}")
    print("assets ->", OUT)


if __name__ == "__main__":
    main()