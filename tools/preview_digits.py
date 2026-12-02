"""Render a contact sheet + a mock widget preview from the generated digit WebP assets."""
from pathlib import Path
from tempfile import mkdtemp
from PIL import Image, ImageDraw, ImageFont

D = "app/src/main/res/drawable-nodpi"
out_dir = Path(mkdtemp(prefix="htc-clock-digits-"))
FONT = "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"

# ---- contact sheet: 0-9 for the luxury theme on black ----
sheet = Image.new("RGB", (10 * 200, 300), (8, 8, 8))
for i, ch in enumerate("0123456789"):
    im = Image.open(f"{D}/digit_{ch}_luxury.webp").convert("RGBA")
    s = 180 / im.height
    im = im.resize((int(im.width * s), 180), Image.LANCZOS)
    sheet.paste(im, (i * 200 + 10, 60), im)
sheet_path = out_dir / "digits_sheet.png"
sheet.save(sheet_path)
print("sheet ->", sheet_path, sheet.size)

# ---- mock widget: two flip cards, like the reference ----
W, H = 941, 520
canvas = Image.new("RGBA", (W, H), (0, 0, 0, 255))

CARD_W, CARD_H, GAP, MARGIN = 400, 300, 45, 48
CARD_BG = (0x17, 0x16, 0x11, 255)
BORDER = (0xA8, 0x78, 0x38, 255)
SEAM = (0x06, 0x05, 0x04, 255)

def card(d, x, y):
    d.rounded_rectangle([x, y, x + CARD_W, y + CARD_H], radius=14,
                        fill=CARD_BG, outline=BORDER, width=3)
    ym = y + CARD_H // 2
    d.rectangle([x + 2, ym - 1, x + CARD_W - 2, ym + 1], fill=SEAM)
    # mechanical pivot details on both sides
    for px in (x + 16, x + CARD_W - 16):
        d.ellipse([px - 6, ym - 16, px + 6, ym + 16], fill=(0x24, 0x22, 0x1E, 255),
                  outline=(0x8A, 0x6A, 0x34, 255), width=2)

def digit_img(ch, theme="luxury", height=215):
    im = Image.open(f"{D}/digit_{ch}_{theme}.webp").convert("RGBA")
    s = height / im.height
    return im.resize((int(im.width * s), height), Image.LANCZOS)

d = ImageDraw.Draw(canvas)
card(d, MARGIN, 60)
card(d, MARGIN + CARD_W + GAP, 60)

for slot, (cx, ch) in enumerate([(MARGIN + 92, "1"), (MARGIN + 268, "2"),
                                 (MARGIN + CARD_W + GAP + 92, "3"), (MARGIN + CARD_W + GAP + 268, "4")]):
    img = digit_img(ch)
    canvas.alpha_composite(img, (cx, 60 + (CARD_H - img.height) // 2))

# weather strip
f = ImageFont.truetype(FONT, 26)
d.text((MARGIN, 400), "TUE, 16 APR", fill=(0xF1, 0xEC, 0xE1, 255), font=f)
d.text((MARGIN, 440), "BISHKEK", fill=(0x9C, 0x7B, 0x4F, 255), font=f)
f2 = ImageFont.truetype(FONT, 54)
d.text((MARGIN + 560, 400), "24\u00b0", fill=(0xE8, 0xBE, 0x76, 255), font=f2)
preview_path = out_dir / "widget_preview.png"
canvas.convert("RGB").save(preview_path)
print("preview ->", preview_path, canvas.size)

# ---- numeric check of the generated gradient ----
im = Image.open(f"{D}/digit_8_luxury.webp").convert("RGBA")
a = im.load()
h = im.height
print("\n== generated digit vertical gradient (coloured px per row) ==")
for y in range(0, h, h // 16):
    cols = [a[x, y] for x in range(im.width) if a[x, y][3] > 200]
    if cols:
        r = sum(c[0] for c in cols) // len(cols)
        g = sum(c[1] for c in cols) // len(cols)
        b = sum(c[2] for c in cols) // len(cols)
        print(f"  t={y/h:.2f} y{y:3d} n={len(cols):3d}  #{r:02X}{g:02X}{b:02X}")