"""Compose the generated assets into a preview sheet for visual review.

Mirrors the real widget layout: matte near-black panels, a split-flap seam across
the full card width, gold hinge barrels at the edges and a weather strip below.
"""
import os

from PIL import Image, ImageDraw, ImageFont, ImageFilter

D = "app/src/main/res/drawable-nodpi"
OUT = "preview_assets.png"
FONT_PATH = "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"

BG = (0, 0, 0, 255)
CARD_TOP = (0x1D, 0x1B, 0x16, 255)
CARD_MID = (0x17, 0x16, 0x11, 255)
CARD_BOT = (0x10, 0x0F, 0x0D, 255)
BORDER = (0x4A, 0x3A, 0x1E, 255)   # card_inner_edge: dimmed in iteration 2
SEAM = (0x06, 0x05, 0x04, 255)
SEAM_HI = (0x8A, 0x6A, 0x34, 255)
PIVOT = (0x24, 0x22, 0x1E, 255)

W, H = 1000, 1320
canvas = Image.new("RGBA", (W, H), BG)
d = ImageDraw.Draw(canvas)
f_title = ImageFont.truetype(FONT_PATH, 26)
f_small = ImageFont.truetype(FONT_PATH, 16)


def label(text, x, y, font=f_small, fill=(150, 130, 95)):
    d.text((x, y), text, fill=fill + (255,), font=font)


def flip_card(x, y, cw, ch):
    """Matte panel with a thin gold edge."""
    d.rounded_rectangle([x, y, x + cw, y + ch], radius=12,
                        fill=CARD_MID, outline=BORDER, width=2)
    # gentle vertical shading so it is not a flat rectangle
    for i in range(int(ch * 0.45)):
        a = 1 - i / (ch * 0.45)
        d.line([(x + 2, y + 2 + i), (x + cw - 2, y + 2 + i)], fill=(int(0x1D * a), int(0x1B * a), int(0x16 * a), 255))


def seam_and_pivots(x, y, cw, ch):
    """Full-width hinge line plus the barrels at both edges."""
    ym = y + ch // 2
    d.rectangle([x + 2, ym - 1, x + cw - 2, ym + 1], fill=SEAM)
    d.rectangle([x + 2, ym + 1, x + cw - 2, ym + 2], fill=SEAM_HI)
    for px in (x + 14, x + cw - 14):
        d.ellipse([px - 4, ym - 16, px + 4, ym + 16], fill=PIVOT, outline=BORDER, width=2)


def put_digit(ch, cx, cy, h, theme, glow=True):
    """Composite the digit with its halo, exactly as the app does."""
    im = Image.open(f"{D}/digit_{ch}_{theme}.webp").convert("RGBA")
    s = h / im.height
    im = im.resize((max(1, int(im.width * s)), h), Image.LANCZOS)
    if glow:
        halo = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
        halo.alpha_composite(im, (int(cx - im.width / 2), int(cy - h / 2)))
        canvas.alpha_composite(halo.filter(ImageFilter.GaussianBlur(18)))
    canvas.alpha_composite(im, (int(cx - im.width / 2), int(cy - h / 2)))


# ---------------- widget mock ----------------
MX, MY = 26, 44
CARD_W, CARD_H, GAP = 452, 300, 32
label("WIDGET - Black Gold Luxury", MX, 10, f_title)

for card_i in range(2):
    cx0 = MX + card_i * (CARD_W + GAP)
    flip_card(cx0, MY, CARD_W, CARD_H)
    for pos, ch in enumerate(("12", "34")[card_i]):
        slot = CARD_W / 2
        put_digit(ch, cx0 + slot * (pos + 0.5), MY + CARD_H / 2, 216, "luxury")
    seam_and_pivots(cx0, MY, CARD_W, CARD_H)

wy = MY + CARD_H + 18
label("TUE, 16 APR", MX + 4, wy, fill=(241, 236, 225))
label("BISHKEK", MX + 4, wy + 26, fill=(183, 138, 56))
icon = Image.open(f"{D}/ic_partly.webp").convert("RGBA").resize((96, 96), Image.LANCZOS)
canvas.alpha_composite(icon, (MX + 430, wy - 12))
d.text((MX + 540, wy - 8), "24°", fill=(232, 190, 118), font=ImageFont.truetype(FONT_PATH, 48))
label("H: 29°   L: 17°", MX + 542, wy + 46, fill=(138, 130, 120))
label("Partly cloudy", MX + 542, wy + 70, fill=(185, 178, 165))

# ---------------- digits per theme ----------------
y = wy + 120
label("DIGITS 0-9 PER THEME", MX, y, f_title)
for ti, (theme, name) in enumerate([("luxury", "Luxury"), ("classic", "Classic"), ("amoled", "AMOLED")]):
    ty = y + 44 + ti * 190
    label(name, MX, ty - 22, fill=(183, 138, 56))
    for i, ch in enumerate("0123456789"):
        put_digit(ch, MX + 46 + i * 95, ty + 62, 124, theme, glow=False)

# ---------------- weather icons ----------------
y = y + 44 + 3 * 190 + 10
label("WEATHER ICONS - Open-Meteo WMO codes", MX, y, f_title)
names = ["ic_clear", "ic_partly", "ic_overcast", "ic_rain", "ic_heavyrain",
         "ic_snow", "ic_thunder", "ic_fog", "ic_clear_night", "ic_partly_night"]
for i, n in enumerate(names):
    cx = MX + i * 95
    ic = Image.open(f"{D}/{n}.webp").convert("RGBA").resize((78, 78), Image.LANCZOS)
    canvas.alpha_composite(ic, (cx, y + 40))
    label(n[3:], cx, y + 124, fill=(120, 105, 80))

canvas.convert("RGB").save(OUT)
print("wrote", OUT, canvas.size, f"{os.path.getsize(OUT)/1024:.0f} KB")