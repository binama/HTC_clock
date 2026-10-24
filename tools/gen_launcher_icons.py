"""Generate the launcher icon (mipmap, adaptive) and the widget picker preview."""
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFont

import seam_variants as sv

RES = "app/src/main/res"
DRAW = f"{RES}/drawable-nodpi"
SS = 4
FONT_PATH = "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"

# ---- widget geometry, px @3x on the POCO X6 Pro (480 dpi) -------------------
# Body from uiautomator: x=89..1130, y=165..979. The rest are the layout's own
# numbers: padding 10dp, card marginEnd 10dp, weights 62/38, slot 227x446,
# weather_icon 104dp, corner radius 20dp outside / 18.5dp inside.
BODY_W, BODY_H = 1042, 815
PAD = 30
CARD_GAP = 30
CARDS_W, WEATHER_W = 62, 38
SLOT_W, SLOT_H = 227, 446
ICON = 312
PIVOT_W, PIVOT_H, PIVOT_MARGIN = 15, 90, 6      # 5dp x 30dp, inset 2dp
R_OUT, R_IN = 60, 55.5

# ---- colours, all read back out of the shipped resources -------------------
FRAME_TOP, FRAME_MID, FRAME_BOT = (0xDE, 0xC0, 0x8B), (0x7F, 0x5A, 0x2B), (0xBF, 0x9E, 0x5D)
FACE_TOP, FACE_MID, FACE_BOT = (0x0F, 0x0D, 0x09), (0x08, 0x07, 0x05), (0x12, 0x0F, 0x0A)
HAIR_EDGE, HAIR_PEAK = (0x3E, 0x35, 0x27), (0x7E, 0x62, 0x38)   # @color/hairline_*
HAIR_MARGIN, HAIR_H = 18, 3                     # 6 dp gap + 1 dp line, in device px
INNER_EDGE = (0x4A, 0x3A, 0x1E)      # @color/card_inner_edge
LIP_TOP, LIP_BOT = (0xCA, 0xAF, 0x84), (0xC7, 0x9D, 0x51)   # @color/card_lip_*
PIVOT_CAP, PIVOT_LIT, PIVOT_SHADE = (0x3A, 0x2A, 0x10), (0xFA, 0xEA, 0xC8), (0x1A, 0x0E, 0x01)
PIVOT_BAND, PIVOT_PIN = (0xC9, 0x80, 0x1A), (0x05, 0x04, 0x03)   # @color/pivot_*
TEXT_PRIMARY = (0xF1, 0xEC, 0xE1)    # @color/text_primary
TEXT_MUTED = (0x8A, 0x82, 0x78)      # @color/text_muted
GOLD_LIGHT = (0xF2, 0xD5, 0x8A)      # @color/gold_light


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


def widget_preview(width=500, height=None):
    """The image shown in the launcher's widget picker.

    Rewritten because the previous version hand-typed its colours and geometry
    and had drifted from the widget it was supposed to depict, on all four axes
    that a preview is judged by:

      - canvas 2:1, while the body on the POCO measures 1042x815 px = 1.28:1;
      - cards 187x135 landscape, while a real card is 476x468 px @3x - close to
        square, because it holds two PORTRAIT digit slots of 227x446;
      - card face a flat #171611, which is the middle stop of the three-stop
        gradient and also ignores card_face_texture, the opaque layer the app
        actually draws (flip_card.xml layer 0.5, gravity=fill);
      - housing edge #A87838, which is @color/gold_border - a real colour, but
        not the frame: widget_bg_p100 gradients DEC08B -> 7F5A2B -> BF9E5D.

    So every number below is either lifted from a shipped file or measured, and
    the seam comes from seam_variants.VARIANTS["C_FINAL"], the same recipe that
    produced flip_card.xml. What this still cannot claim is to be a screenshot:
    the only faithful preview is a screencap of the running widget, and the POCO
    is off the USB bus. Text follows the mockup (TUE, 16 APR / SINGAPORE / 24\u00b0),
    and the "\u041e\u0431\u043d\u043e\u0432\u043b\u0435\u043d\u043e" line is deliberately absent - the mockup has none.
    """
    s = width / BODY_W
    if height is None:
        height = round(BODY_H * s)
    def px(v):
        return max(1, int(round(v * s)))

    img = Image.new("RGBA", (width, height), (0, 0, 0, 0))

    # ---- housing: gold gradient ring over the warm graphite face -----------
    ring = _vgrad_rounded((width, height), px(R_OUT),
                          [(0.0, FRAME_TOP), (0.5, FRAME_MID), (1.0, FRAME_BOT)])
    img.alpha_composite(ring)
    inset = px(R_OUT - R_IN)
    face = _vgrad_rounded((width - 2 * inset, height - 2 * inset), px(R_IN),
                          [(0.0, FACE_TOP), (0.5, FACE_MID), (1.0, FACE_BOT)])
    img.alpha_composite(face, (inset, inset))

    # ---- geometry straight out of widget_clock_luxury.xml ------------------
    content_x, content_y = px(PAD), px(PAD)
    content_w, content_h = width - 2 * px(PAD), height - 2 * px(PAD)
    # The bevel is a non-weighted child, so it comes off the top before the
    # 62/38 split - which is also what updated_text does on device and is not
    # modelled here, i.e. the cards are already a little taller than reality.
    fixed = px(HAIR_MARGIN + HAIR_H)
    cards_h = round((content_h - fixed) * CARDS_W / (CARDS_W + WEATHER_W))
    strip_h = content_h - cards_h - fixed
    card_w = (content_w - px(CARD_GAP)) // 2
    # The slot is uiautomator's own number, not a derivation: 227x446 px @3x.
    slot_w, slot_h = px(SLOT_W), px(SLOT_H)

    for i, pair in enumerate(("12", "34")):
        x = content_x + i * (card_w + px(CARD_GAP))
        img.alpha_composite(_card((card_w, cards_h), px(30)), (x, content_y))
        for j, ch in enumerate(pair):
            glyph = Image.open(f"{DRAW}/digit_{ch}_luxury.webp").convert("RGBA")
            k = min(slot_w / glyph.width, slot_h / glyph.height)     # fitCenter
            glyph = glyph.resize((max(1, int(glyph.width * k)), max(1, int(glyph.height * k))),
                                 Image.LANCZOS)
            cx = x + j * (card_w // 2) + (card_w // 2 - glyph.width) // 2
            cy = content_y + (cards_h - glyph.height) // 2
            img.alpha_composite(glyph, (cx, cy))
        _pivots(img, (x, content_y, card_w, cards_h), px)

    # ---- bevel, then weather strip -----------------------------------------
    # The row spans the housing, not the content box: widget_clock_luxury.xml
    # carries the 10 dp ring on its children instead of on `content` precisely so
    # this line can reach the frame, and its 1.5 dp margins are the frame band.
    hy = content_y + cards_h + px(HAIR_MARGIN)
    hair_x, hair_w = inset, width - 2 * inset
    img.alpha_composite(
        _hgrad((hair_w, max(1, px(HAIR_H))),
               [(0.0, HAIR_EDGE), (0.5, HAIR_PEAK), (1.0, HAIR_EDGE)]),
        (hair_x, hy))                              # widget_hairline.xml

    wy = content_y + cards_h + fixed
    d = ImageDraw.Draw(img)
    d.text((content_x, wy + int(strip_h * 0.18)), "TUE, 16 APR", font=_font(px(45)),
           fill=TEXT_PRIMARY + (255,))                          # date_text 15sp
    d.text((content_x, wy + int(strip_h * 0.18) + px(56)), "SINGAPORE", font=_font(px(33)),
           fill=TEXT_MUTED + (255,))                            # city_text 11sp

    icon = Image.open(f"{DRAW}/ic_partly.webp").convert("RGBA")
    # weather_icon is 104dp, but the strip is only 38 % of the content height, so
    # the box is clamped the way the ImageView's own bounds clamp it on device.
    side = min(px(ICON), strip_h - px(8))
    icon = icon.resize((side, side), Image.LANCZOS)
    img.alpha_composite(icon, (width // 2 - side // 2 + px(30), wy + (strip_h - side) // 2))

    right = width - content_x
    # The mockup row is  temp | hairline | H/L stacked , all right-aligned, so the
    # widths are measured rather than guessed - the first cut put H/L under the 42sp
    # temperature and they collided.
    f_hl, f_desc, f_temp = _font(px(36)), _font(px(30)), _font(px(126))
    w_hl = max(_text_w(d, "H: 29\u00b0", f_hl), _text_w(d, "L: 17\u00b0", f_hl))
    w_temp = _text_w(d, "24\u00b0", f_temp)
    hl_x = right - w_hl                       # H/L block, right aligned
    rule_x = hl_x - px(16)
    temp_x = rule_x - px(16) - w_temp
    top = wy + px(10)
    d.text((temp_x, top - px(6)), "24\u00b0", font=f_temp, fill=GOLD_LIGHT + (255,))
    d.line([(rule_x, top + px(16)), (rule_x, top + px(84))], fill=INNER_EDGE + (255,))
    d.text((hl_x, top + px(14)), "H: 29\u00b0", font=f_hl, fill=TEXT_PRIMARY + (255,))
    d.text((hl_x, top + px(58)), "L: 17\u00b0", font=f_hl, fill=TEXT_PRIMARY + (255,))
    d.text((right - _text_w(d, "Partly cloudy", f_desc), wy + strip_h - px(44)),
           "Partly cloudy", font=f_desc, fill=TEXT_PRIMARY + (255,))
    return img


def _text_w(draw, text, font):
    b = draw.textbbox((0, 0), text, font=font)
    return b[2] - b[0]


def _font(size):
    return ImageFont.truetype(FONT_PATH, size)


def _ramp(n, stops):
    """Colour ramp over n samples; stops = [(t, rgb)].

    Segments are half-open except the last. With closed segments a shared stop
    belongs to both neighbours and gets added twice, which put #FEB456 on the
    mid-height ring instead of the declared #7F5A2B - exactly double it.
    """
    out = np.zeros((n, 3), np.float64)
    t = np.linspace(0.0, 1.0, n)[:, None]
    last = len(stops) - 2
    for i in range(len(stops) - 1):
        t0, c0 = stops[i]
        t1, c1 = stops[i + 1]
        u = np.clip((t - t0) / max(t1 - t0, 1e-9), 0.0, 1.0)
        band = (t >= t0) & ((t < t1) if i < last else (t <= t1))
        out[band[:, 0]] = (np.array(c0) * (1 - u) + np.array(c1) * u)[band[:, 0]]
    return out


def _hgrad(size, stops):
    """Opaque rect filled by a left->right colour ramp."""
    w, h = size
    cols = np.repeat(_ramp(w, stops)[None, :, :], h, axis=0)
    return Image.fromarray(cols.clip(0, 255).astype(np.uint8), "RGB").convert("RGBA")


def _vgrad_rounded(size, radius, stops):
    """Rounded rect filled by a top->bottom colour ramp; stops = [(t, rgb)]."""
    w, h = size
    rows = np.repeat(_ramp(h, stops)[:, None, :], w, axis=1)
    img = Image.fromarray(rows.clip(0, 255).astype(np.uint8), "RGB").convert("RGBA")
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, w - 1, h - 1], radius=radius, fill=255)
    img.putalpha(mask)
    return img


def _seam_modulation(rows):
    """The shipped seam as a per-row brightness ratio, from the C-final recipe.

    seam_variants renders its card on the spec gradient, so dividing that column
    by the gradient leaves the seam alone - a ratio that can be applied to
    whatever face the app really draws, which is card_face_texture.
    """
    face = sv.face_column(sv.SLOT_H).astype(np.float64)
    card = sv.render(**sv.VARIANTS["C_FINAL"])[:, 0, :].astype(np.float64)
    ratio = card / np.maximum(face, 1e-6)
    x = np.linspace(0, len(ratio) - 1, rows)
    return np.stack([np.interp(x, np.arange(len(ratio)), ratio[:, c]) for c in range(3)], 1)


def _pivots(img, box, px):
    """The two hinge barrels that sit on the seam at both card edges.

    Mirrors flip_pivot.xml: a 5x30 dp rounded rect of radius 1.5 dp, gradient
    pivot_cap -> pivot_lit at 22 % -> pivot_shade, a 5dp pivot_band with a
    triangular alpha sitting 2dp off the bottom and a 1.5x2.5 dp pivot_pin hole
    6dp from the top. They are overlay children of the card, so they draw over
    the digits.
    """
    x, y, w, h = box
    pw, ph = px(PIVOT_W), px(PIVOT_H)
    body = _vgrad_rounded((pw, ph), px(4.5),
                          [(0.0, PIVOT_CAP), (0.22, PIVOT_LIT), (1.0, PIVOT_SHADE)])
    band_h = max(3, px(15))
    band = Image.new("RGBA", (pw, band_h), (0, 0, 0, 0))
    bp = band.load()
    for yy in range(band_h):                       # triangular alpha: 0 -> 255 -> 0
        a = int(round(255 * min(1.0, 2.0 * min(yy, band_h - 1 - yy) / max(1, band_h - 1))))
        for xx in range(pw):
            bp[xx, yy] = PIVOT_BAND + (a,)
    hole = (px(4.5), px(7.5))
    d = ImageDraw.Draw(img)
    for left in (True, False):
        px0 = x + px(PIVOT_MARGIN) if left else x + w - px(PIVOT_MARGIN) - pw
        top = y + (h - ph) // 2
        img.alpha_composite(body, (px0, top))
        img.alpha_composite(band, (px0, top + ph - px(6) - band_h))
        hx = px0 + (pw - hole[0]) // 2
        d.ellipse([hx, top + px(18), hx + hole[0], top + px(18) + hole[1]],
                  fill=PIVOT_PIN + (255,))


def _card(size, radius):
    """One flip card: the shipped texture, its inner edge, the lit lips, the seam."""
    w, h = size
    tex = Image.open(f"{DRAW}/card_face_texture.png").convert("RGBA").resize((w, h), Image.LANCZOS)
    a = np.asarray(tex).astype(np.float64)
    a[:, :, :3] *= _seam_modulation(h)[:, None, :]
    img = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, w - 1, h - 1], radius=radius, fill=255)
    img.putalpha(mask)
    edge = ImageDraw.Draw(img)
    edge.rounded_rectangle([0, 0, w - 1, h - 1], radius=radius,
                           outline=INNER_EDGE + (255,), width=max(1, radius // 10))
    # flip_card.xml: the same two 1 dp lines over the ring, inset by the radius
    # so they do not cross the rounded corner.
    lip = max(1, radius // 10)
    edge.rectangle([radius, 0, w - 1 - radius, lip - 1], fill=LIP_TOP + (255,))
    edge.rectangle([radius, h - lip, w - 1 - radius, h - 1], fill=LIP_BOT + (255,))
    return img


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