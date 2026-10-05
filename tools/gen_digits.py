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

# theme -> (brightness multiplier, shadow strength, glow strength)
THEMES = {
    "classic": (1.00, 1.00, 0.40),
    "amoled": (0.78, 0.55, 0.14),
    "luxury": (1.12, 1.30, 0.75),
}

H = 256           # final digit height in px
SCALE = 4         # supersampling factor for the glyph mask
W = int(H * 0.66) # final digit width in px
PAD = 14          # room for the drop shadow
SEAM_AT = 0.498   # measured split-flap position
FONT_PATH = "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"


def grad_at(t):
    """Sample the metallic gradient at t in [0, 1]."""
    t = min(1.0, max(0.0, t))
    for i in range(len(GRAD) - 1):
        t0, c0 = GRAD[i]
        t1, c1 = GRAD[i + 1]
        if t0 <= t <= t1:
            f = 0.0 if t1 == t0 else (t - t0) / (t1 - t0)
            return tuple(c0[k] + (c1[k] - c0[k]) * f for k in range(3))
    return GRAD[-1][1]


def vertical_gradient(w, h, mult):
    """Solid image whose colour varies only with y - the metal shading."""
    stops = []
    for i in range(h):
        c = grad_at(i / max(1, h - 1))
        stops.append(tuple(min(255, max(0, round(v * mult))) for v in c))
    return Image.fromarray(
        np.repeat(np.array(stops, dtype=np.uint8)[:, None, :], w, axis=1)
    )


def glyph_mask(ch):
    """Alpha mask of ch, optically scaled so every digit fills the same box."""
    font = ImageFont.truetype(FONT_PATH, int(H * SCALE * 0.98))
    bbox = font.getbbox(ch)
    glyph_w = max(1, bbox[2] - bbox[0])
    size = int(H * SCALE * 0.98 * (W * SCALE * 0.80) / glyph_w)
    font = ImageFont.truetype(FONT_PATH, size)
    bb = font.getbbox(ch)

    mask = Image.new("L", (W * SCALE, H * SCALE), 0)
    ImageDraw.Draw(mask).text(
        ((W * SCALE - (bb[2] + bb[0])) / 2, (H * SCALE - (bb[3] + bb[1])) / 2),
        ch, font=font, fill=255,
    )
    return mask.resize((W, H), Image.LANCZOS)


def _masked(layer, alpha_mask):
    """Return layer restricted to alpha_mask (both "L")."""
    layer.paste(Image.new("RGBA", layer.size, (0, 0, 0, 0)), (0, 0), alpha_mask)
    return layer


def render_digit(ch, mult, shadow_k, glow_k):
    """Compose the digit entirely in float RGBA so shading never eats the alpha."""
    mask = np.asarray(glyph_mask(ch), dtype=np.float32) / 255.0

    # Metallic base colour, varying only with y.
    stops = np.array(
        [grad_at(i / max(1, H - 1)) for i in range(H)], dtype=np.float32
    )
    rgb = np.repeat(stops[:, None, :], W, axis=1)
    rgb *= mult

    # Bevel: darken the outer contour using an inward-shifted copy of the mask.
    soft = np.asarray(
        Image.fromarray((mask * 255).astype(np.uint8)).filter(
            ImageFilter.GaussianBlur(2.2)
        ),
        dtype=np.float32,
    ) / 255.0
    ring = np.clip(mask - soft, 0.0, 1.0) * (0.95 * shadow_k)
    rgb = rgb * (1.0 - ring[..., None]) + np.array(EDGE_SHADOW, np.float32) * ring[..., None]

    # Specular highlight along the upper edge of the stroke.
    shifted = np.zeros_like(mask)
    shifted[2:, :] = mask[:-2, :]
    spec = np.clip((mask - shifted) * 2.0, 0.0, 1.0) * (0.45 * shadow_k)
    rgb = rgb * (1.0 - spec[..., None]) + np.array(SPECULAR, np.float32) * spec[..., None]

    # Split-flap seam across the horizontal centre.
    ym = int(H * SEAM_AT)
    seam = np.zeros((H, 1), np.float32)
    seam[max(0, ym - 1):ym + 2, :] = 1.0
    seam[max(0, ym - 2), :] = 0.45
    seam = np.repeat(seam, W, axis=1)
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
            Image.new("RGBA", (W, H), GOLD_HALO + (int(150 * glow_k),)),
            (PAD, PAD), Image.fromarray((mask * 255).astype(np.uint8)),
        )
        canvas.alpha_composite(halo.filter(ImageFilter.GaussianBlur(9)))
        canvas.alpha_composite(halo.filter(ImageFilter.GaussianBlur(3)).point(
            lambda v: int(v * 0.55)))

    canvas.alpha_composite(digit_img, (PAD, PAD))
    return canvas


def main():
    os.makedirs(OUT, exist_ok=True)
    for theme, (mult, shadow_k, glow_k) in THEMES.items():
        for ch in "0123456789":
            render_digit(ch, mult, shadow_k, glow_k).save(
                os.path.join(OUT, f"digit_{ch}_{theme}.webp"),
                "WEBP", lossless=True, quality=100, method=6,
            )
        print(f"theme {theme}: 10 digits written")
    print("assets ->", OUT)


if __name__ == "__main__":
    main()