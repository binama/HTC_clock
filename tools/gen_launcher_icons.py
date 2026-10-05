"""Generate the launcher icon (mipmap, adaptive) and the widget picker preview."""
import os

from PIL import Image, ImageDraw

RES = "app/src/main/res"
DRAW = f"{RES}/drawable-nodpi"
SS = 4


def glyph_layer(size, ring_scale=1.0):
    """The split-flap card mark: two panels with a gold seam."""
    s = size * SS
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    m = s * 0.14
    gap = s * 0.045
    card_w = (s - 2 * m - gap) / 2
    card_h = s * 0.46
    y0 = (s - card_h) / 2
    for i in range(2):
        x0 = m + i * (card_w + gap)
        d.rounded_rectangle(
            [x0, y0, x0 + card_w, y0 + card_h],
            radius=s * 0.035,
            fill=(0x17, 0x16, 0x11, 255),
            outline=(0xA8, 0x78, 0x38, 255),
            width=max(1, int(s * 0.012)),
        )
        ym = y0 + card_h / 2
        d.rectangle(
            [x0 + s * 0.012, ym - s * 0.006, x0 + card_w - s * 0.012, ym + s * 0.006],
            fill=(0x06, 0x05, 0x04, 255),
        )
    return img.resize((size, size), Image.LANCZOS)


def launcher_icon(size, adaptive=False):
    s = size * SS
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))

    if adaptive:
        # Adaptive foreground: the safe zone is the centre 66%.
        fg = glyph_layer(size)
        fg = fg.resize((int(size * 0.70), int(size * 0.70)), Image.LANCZOS)
        img.alpha_composite(fg, (int(size * 0.15), int(size * 0.15)))
    else:
        img.alpha_composite(glyph_layer(size))

    return img.resize((size, size), Image.LANCZOS)


def adaptive_background(size):
    s = size * SS
    bg = Image.new("RGBA", (s, s), (0x00, 0x00, 0x00, 255))
    d = ImageDraw.Draw(bg)
    # A faint gold vignette so the icon reads as luxury without brightening it.
    for i in range(int(s * 0.5), 0, -1):
        a = int(26 * (1 - i / (s * 0.5)))
        d.ellipse([s / 2 - i, s / 2 - i, s / 2 + i, s / 2 + i], outline=(0xD6, 0xA8, 0x4B, a))
    return bg.resize((size, size), Image.LANCZOS)


def widget_preview(width=500, height=250):
    """The image shown in the launcher's widget picker."""
    img = Image.new("RGBA", (width, height), (0, 0, 0, 255))
    d = ImageDraw.Draw(img)
    m = 18
    d.rounded_rectangle(
        [m, m, width - m, height - m],
        radius=18,
        fill=(0x00, 0x00, 0x00, 255),
        outline=(0xA8, 0x78, 0x38, 255),
        width=2,
    )

    card_w = (width - 2 * m - 60 - 30) / 2
    card_h = height * 0.54
    y0 = m + 14
    for i in range(2):
        x0 = m + 14 + i * (card_w + 30)
        d.rounded_rectangle(
            [x0, y0, x0 + card_w, y0 + card_h],
            radius=10,
            fill=(0x17, 0x16, 0x11, 255),
            outline=(0xA8, 0x78, 0x38, 255),
            width=2,
        )
        ym = y0 + card_h / 2
        d.rectangle([x0 + 3, ym - 1, x0 + card_w - 3, ym + 1], fill=(0x06, 0x05, 0x04, 255))
        for px in (x0 + 10, x0 + card_w - 10):
            d.ellipse([px - 3, ym - 9, px + 3, ym + 9], fill=(0x24, 0x22, 0x1E),
                      outline=(0x8A, 0x6A, 0x34), width=1)

    # Digits pulled from the generated assets so the preview is truthful.
    card_hours_x = m + 14
    slot_w = card_w / 2
    for idx, ch in enumerate("1234"):
        card = idx // 2
        pos = idx % 2
        digit = Image.open(f"{DRAW}/digit_{ch}_luxury.webp").convert("RGBA")
        target_h = int(card_h * 0.78)
        scale = target_h / digit.height
        digit = digit.resize((int(digit.width * scale), target_h), Image.LANCZOS)
        x = int(card_hours_x + card * (card_w + 30) + pos * slot_w + (slot_w - digit.width) / 2)
        y = int(y0 + (card_h - target_h) / 2)
        img.alpha_composite(digit, (int(x), int(y)))

    strip_y = y0 + card_h + 14
    d.text((m + 16, strip_y), "TUE, 16 APR", fill=(0xF1, 0xEC, 0xE1))
    d.text((m + 16, strip_y + 20), "BISHKEK", fill=(0xB9, 0x8A, 0x38))

    icon = Image.open(f"{DRAW}/ic_partly.webp").convert("RGBA").resize((44, 44), Image.LANCZOS)
    img.alpha_composite(icon, (int(width - m - 150), int(strip_y - 6)))
    d.text((width - m - 96, strip_y + 2), "24\u00b0", fill=(0xE8, 0xBE, 0x76))
    d.text((width - m - 96, strip_y + 30), "H: 29\u00b0  L: 17\u00b0", fill=(0x8A, 0x82, 0x78))

    return img.convert("RGBA")


def main():
    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}

    for name, base in densities.items():
        folder = f"{RES}/mipmap-{name}"
        os.makedirs(folder, exist_ok=True)

        launcher_icon(base).save(f"{folder}/ic_launcher.png", "PNG")
        launcher_icon(base).save(f"{folder}/ic_launcher_round.png", "PNG")

        fg = launcher_icon(int(base * 1.5), adaptive=True)
        fg.save(f"{folder}/ic_launcher_foreground.png", "PNG")
        adaptive_background(int(base * 1.5)).save(f"{folder}/ic_launcher_background.png", "PNG")

    os.makedirs(f"{RES}/drawable-nodpi", exist_ok=True)
    widget_preview().save(f"{DRAW}/widget_preview.png", "PNG")
    print("launcher icons + widget preview written")


if __name__ == "__main__":
    main()