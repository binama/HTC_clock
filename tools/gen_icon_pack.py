"""Generate the Black & Gold icon pack (18 icons, 192x192, PNG in drawable-nodpi).

The set has one job: sit next to the frozen clock widget and look like the same
product. Two rules follow from that, and both are checked by measurement
afterwards rather than by eye.

  1. Palette is taken verbatim from the frozen widget's colors.xml. Not a
     brighter "gold" - a launcher full of saturated yellow next to the clock's
     calm metal would read as two products. The clock uses #D6A84B as its
     working gold with #A07030 / #A87838 for depth; that is the same ramp here.
  2. The base is near-black, not a coloured squircle. On AMOLED an icon with a
     light plate is a lit rectangle on an unlit screen, which is exactly what
     the wallpapers and the widget avoid.

These are NOT copies of the apps' own marks. Each glyph is a generic symbol for
what the app does - a gear, a camera body, a compass rose - drawn from the same
primitives so optical weight matches across the set. No logo is reproduced.

Geometry: every glyph is drawn inside a normalised 0..1 box on a 5x5 grid and
scaled from there, so stroke weight and margins stay consistent no matter how
many segments a particular symbol needs. That is what keeps the set reading as
one family rather than eighteen separate drawings.

Readable at 48-96dp: strokes are 0.085-0.10 of the canvas, and a 2px-equivalent
inner highlight is kept off the smallest sizes' critical detail.

Usage:
    python3 tools/gen_icon_pack.py                 # all 18
    python3 tools/gen_icon_pack.py --only ic_clock # subset
    python3 tools/gen_icon_pack.py --sheet         # contact sheet for review
"""
import argparse
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = "theme/src/main/res/drawable-nodpi"
SHEET = "docs/review/icons_contact_sheet.jpg"

SIZE = 192
SS = 4                       # supersample; icon packs are read small
S = SIZE * SS

# --- palette, verbatim from app/src/main/res/values/colors.xml ---------------
AMOLED = (0, 0, 0)
CARD = (16, 16, 15)           # card_face
CARD_HI = (25, 24, 20)        # card_face_high
GOLD = (214, 168, 75)         # gold
GOLD_LIGHT = (242, 213, 138)  # gold_light
GOLD_HIGHLIGHT = (255, 217, 120)  # gold_highlight
GOLD_BORDER = (168, 120, 56)  # gold_border
GOLD_DEEP = (160, 112, 48)    # gold_deep
GOLD_DIM = (183, 138, 56)     # gold_dim

# The glyphs are drawn in a normalised box; this is the fraction of the canvas
# the drawing area occupies, so every icon carries the same optical margin.
BOX = 0.62


def canvas():
    """The dark base every icon shares.

    A barely-there vertical lift plus a soft top highlight, so the plate reads
    as a surface with a light source rather than a flat black square.
    """
    y = np.linspace(0.0, 1.0, S, dtype=np.float32)[:, None]
    # Both ends sit near the widget's card_face (#10100F) rather than spanning
    # card_face_high -> card_face. A grid of icons is a lot of lit area at once:
    # the earlier span measured a mean of 28 per icon against the clock's 16,
    # which is enough to make a home screen look grey on AMOLED.
    top = np.array([14, 14, 12], dtype=np.float32)
    bot = np.array([10, 10, 9], dtype=np.float32)
    col = top[None, None, :] * (1 - y[..., None]) + bot[None, None, :] * y[..., None]
    img = np.repeat(col, S, axis=1)

    # A very soft pool of light behind the glyph. This is the "moderate
    # metallic" cue: it lifts the glyph off the plate without a glow that
    # would smear at 48dp. Kept low, because it is a full-canvas addition.
    r = radial(S, S, 0.5, 0.46, 0.62)
    img += (np.array(GOLD_DEEP, dtype=np.float32)[None, None, :] *
            (r * 0.030)[..., None])
    return np.clip(img, 0, 255)


def radial(w, h, cx, cy, rad):
    yy, xx = np.mgrid[0:h, 0:w]
    dx = (xx / w - cx)
    dy = (yy / h - cy) * (h / w) * (w / h)
    d = np.sqrt(dx * dx + dy * dy) / rad
    return np.clip(1.0 - d, 0, 1) ** 2


def px(v):
    """Normalised 0..1 -> supersampled pixels."""
    return v * S


class Draw:
    """A thin wrapper that keeps every glyph in the same normalised space.

    Draw in 0..1; the class scales to the canvas and applies the shared BOX
    margin. Without this, one icon drawn at 0.9 and another at 0.6 immediately
    reads as two different sets.
    """

    def __init__(self, supersample=SS, box=BOX):
        self.k = S * box
        self.o = S * (1 - box) / 2
        self.img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.img)

    def p(self, v):
        return self.o + v * self.k

    def stroke_path(self, pts, width, colour, joint="curve"):
        xy = [(self.p(x), self.p(y)) for x, y in pts]
        self.d.line(xy, fill=colour, width=int(width * self.k), joint=joint)

    def circle(self, cx, cy, r, width, colour, fill=None):
        box = [self.p(cx - r), self.p(cy - r), self.p(cx + r), self.p(cy + r)]
        self.d.ellipse(box, outline=colour, width=int(width * self.k), fill=fill)

    def disc(self, cx, cy, r, colour):
        box = [self.p(cx - r), self.p(cy - r), self.p(cx + r), self.p(cy + r)]
        self.d.ellipse(box, fill=colour)

    def rrect(self, x0, y0, x1, y1, rad, width, colour, fill=None):
        box = [self.p(x0), self.p(y0), self.p(x1), self.p(y1)]
        self.d.rounded_rectangle(
            box, radius=rad * self.k, outline=colour,
            width=int(width * self.k), fill=fill,
        )

    def arc(self, cx, cy, r, start, end, width, colour):
        box = [self.p(cx - r), self.p(cy - r), self.p(cx + r), self.p(cy + r)]
        self.d.arc(box, start, end, fill=colour, width=int(width * self.k))

    def polygon(self, pts, colour, fill=None):
        self.d.polygon([(self.p(x), self.p(y)) for x, y in pts], fill=fill,
                       outline=colour if fill is None else None)

    def line(self, x0, y0, x1, y1, width, colour):
        self.d.line([(self.p(x0), self.p(y0)), (self.p(x1), self.p(y1))],
                    fill=colour, width=int(width * self.k))

    def output(self):
        return self.img


# --- shared glyph vocabulary -------------------------------------------------
# One metal ramp reused by every icon: the body is GOLD_DEEP->GOLD, with a
# GOLD_LIGHT top edge and a GOLD_HIGHLIGHT specular line. Identical ramp
# everywhere is what makes the set look machined from one block of metal.
W_MAIN = 0.075      # principal stroke
W_THIN = 0.048      # secondary stroke
W_HAIR = 0.030      # detail / specular
# A lighter principal weight for shapes that carry an inner element. Visual
# review flagged the heavier outline as making those glyphs read as boxes with
# something in them rather than as one object, so the frame steps back and the
# inner form leads.
W_FRAME_LIGHT = 0.058


def metal_vertical(top=GOLD_LIGHT, mid=GOLD, bot=GOLD_DEEP):
    """A vertical metal ramp as a 1-D LUT over a mask."""
    stops = np.array([top, mid, bot], dtype=np.float32)
    n = 256
    lut = np.zeros((n, 3), dtype=np.float32)
    for i in range(3):
        t = np.linspace(0, 1, n)
        lut[:, i] = np.interp(t, [0.0, 0.45, 1.0], [stops[0][i], stops[1][i], stops[2][i]])
    return lut


LUT = metal_vertical()


def apply_metal(rgba, highlight=True):
    """Tint an RGBA glyph with the shared metal ramp, plus a specular top.

    Works on the alpha channel only, so the shape comes from the drawing and the
    colour comes from the ramp - that is how the set stays consistent without
    every glyph repeating its own gradient.
    """
    rgba = np.asarray(rgba, dtype=np.float32)
    a = rgba[..., 3] / 255.0
    if a.max() <= 0:
        return rgba
    ys = np.linspace(0, 1, rgba.shape[0])
    ramp = np.zeros((rgba.shape[0], 3), dtype=np.float32)
    for i in range(3):
        ramp[:, i] = np.interp(ys, [0.0, 0.45, 1.0],
                               [LUT[0][i], LUT[128][i], LUT[255][i]])
    out = np.zeros_like(rgba)
    # ramp is (H, 3); broadcasting it across the width tints every column.
    out[..., :3] = ramp[:, None, :]
    out[..., 3] = (a * 255).astype(np.uint8)

    if highlight:
        # Specular: the upper part of each stroke catches a thin brighter line.
        # Modelled as a vertical light bias rather than a real light source -
        # at 48dp a real one just turns to mush.
        edge = np.clip((0.30 - ys) / 0.30, 0, 1) ** 2
        spec = (edge * a * 0.55)[..., None]
        out[..., :3] = np.clip(out[..., :3] + spec * np.array(
            [GOLD_HIGHLIGHT], dtype=np.float32), 0, 255)
    return out


def compose(base, glyph, plate=True):
    """Flatten the glyph onto the dark plate, and round the plate's corners.

    A launcher mask will crop the icon anyway, but a preview and a widget grid
    do not, so the plate is pre-rounded here to look right in both.
    """
    if plate:
        mask = Image.new("L", (S, S), 0)
        md = ImageDraw.Draw(mask)
        pad = int(S * 0.055)
        md.rounded_rectangle([pad, pad, S - pad, S - pad],
                             radius=int(S * 0.22), fill=255)
        base = np.asarray(Image.fromarray(base.astype(np.uint8)).convert("RGB"), dtype=np.float32)
        base = base * (np.asarray(mask, dtype=np.float32)[..., None] / 255.0)

    g = apply_metal(glyph)
    a = (g[..., 3:4] / 255.0).astype(np.float32)
    out = base * (1 - a) + g[..., :3].astype(np.float32) * a
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGB")


# ===========================================================================
#  The 18 glyphs. Each is a generic symbol for the app's function - none of
#  them reproduces a vendor logo.
# ===========================================================================


def ic_settings(d):
    """Gear: a ring with eight teeth."""
    d.circle(0.5, 0.5, 0.30, W_MAIN, GOLD)
    d.circle(0.5, 0.5, 0.115, W_MAIN, GOLD)
    for i in range(8):
        a = i * math.pi / 4
        x0 = 0.5 + math.cos(a) * 0.30
        y0 = 0.5 + math.sin(a) * 0.30
        x1 = 0.5 + math.cos(a) * 0.435
        y1 = 0.5 + math.sin(a) * 0.435
        d.line(x0, y0, x1, y1, W_THIN, GOLD)


def ic_camera(d):
    """Camera: body, hump, lens ring."""
    d.rrect(0.10, 0.30, 0.90, 0.76, 0.10, W_MAIN, GOLD)
    d.rrect(0.34, 0.20, 0.62, 0.32, 0.04, W_THIN, GOLD)
    d.circle(0.5, 0.53, 0.175, W_THIN, GOLD)
    d.disc(0.5, 0.53, 0.075, GOLD)
    d.disc(0.755, 0.395, 0.042, GOLD_LIGHT)


def ic_gallery(d):
    """Photo: frame, sun and a short horizon.

    Visual review said this read as a "double box" - the heaviest of the set.
    Two changes: the outer frame is 15% lighter (0.075 -> 0.064), and the
    horizon is pulled in off the frame edges. It used to run 0.16 to 0.86 while
    the frame ran 0.12 to 0.88, and that near-parallel pair at almost the same
    inset is what produced the second box rather than a landscape.
    """
    d.rrect(0.12, 0.16, 0.88, 0.84, 0.10, W_FRAME_LIGHT, GOLD)
    d.disc(0.35, 0.38, 0.090, GOLD_LIGHT)
    d.stroke_path([(0.24, 0.66), (0.40, 0.50), (0.54, 0.60), (0.68, 0.46), (0.78, 0.56)],
                  W_THIN, GOLD)


def ic_notes(d):
    """Notes: a sheet with ruled lines and a folded corner."""
    d.rrect(0.18, 0.12, 0.82, 0.88, 0.06, W_MAIN, GOLD)
    d.stroke_path([(0.64, 0.12), (0.82, 0.30)], W_THIN, GOLD)
    d.line(0.64, 0.12, 0.64, 0.30, W_THIN, GOLD)
    for i, y in enumerate((0.44, 0.56, 0.68)):
        d.line(0.30, y, 0.70 if i < 2 else 0.58, y, W_HAIR, GOLD_DIM)


def ic_compass(d):
    """Compass: ring, cardinal ticks, a two-tone needle."""
    d.circle(0.5, 0.5, 0.40, W_MAIN, GOLD)
    for a in (0, 90, 180, 270):
        r = math.radians(a)
        d.line(0.5 + math.cos(r) * 0.32, 0.5 + math.sin(r) * 0.32,
               0.5 + math.cos(r) * 0.40, 0.5 + math.sin(r) * 0.40, W_THIN, GOLD)
    # Needle split light/dark so it has a direction without a second colour.
    d.polygon([(0.5, 0.22), (0.60, 0.52), (0.5, 0.44)], GOLD, fill=GOLD_LIGHT)
    d.polygon([(0.5, 0.78), (0.40, 0.48), (0.5, 0.56)], GOLD, fill=GOLD_DEEP)
    d.disc(0.5, 0.5, 0.055, GOLD)


def ic_weather(d):
    """Weather: sun behind a cloud."""
    for i in range(8):
        a = i * math.pi / 4
        d.line(0.40 + math.cos(a) * 0.20, 0.36 + math.sin(a) * 0.20,
               0.40 + math.cos(a) * 0.30, 0.36 + math.sin(a) * 0.30, W_HAIR, GOLD)
    d.disc(0.40, 0.36, 0.165, GOLD_DEEP)
    d.arc(0.44, 0.62, 0.30, 180, 360, W_MAIN, GOLD)
    d.arc(0.70, 0.62, 0.20, 200, 350, W_MAIN, GOLD)
    d.line(0.14, 0.62, 0.90, 0.62, W_MAIN, GOLD)


def ic_phone(d):
    """Phone: the classic handset, tilted off-axis so it is not a rectangle."""
    d.stroke_path([(0.30, 0.20), (0.44, 0.36), (0.36, 0.48),
                   (0.52, 0.64), (0.64, 0.56), (0.80, 0.70),
                   (0.72, 0.82), (0.58, 0.84), (0.30, 0.62),
                   (0.16, 0.34), (0.18, 0.22)], W_MAIN, GOLD, joint="curve")


def ic_contacts(d):
    """Contacts: a head over shoulders, inside a ring.

    Visual review said this read heavier than its neighbours and closer to a
    medal than to a person. The ring drops from 0.075 to 0.055, and the figure
    inside grows - head 0.135 -> 0.155, shoulders 0.27 -> 0.32 - so the subject
    is the silhouette and the ring is the frame around it, not the other way
    round.
    """
    d.circle(0.5, 0.5, 0.44, W_FRAME_LIGHT, GOLD)
    d.disc(0.5, 0.37, 0.155, GOLD)
    d.arc(0.5, 0.96, 0.32, 180, 360, W_MAIN, GOLD)


def ic_messages(d):
    """Messages: a speech bubble with three dots."""
    d.rrect(0.10, 0.20, 0.90, 0.72, 0.14, W_MAIN, GOLD)
    d.stroke_path([(0.30, 0.72), (0.30, 0.90), (0.48, 0.72)], W_MAIN, GOLD)
    for x in (0.35, 0.50, 0.65):
        d.disc(x, 0.46, 0.055, GOLD)


def ic_playstore(d):
    """Play: an outlined play triangle, split into two facets.

    Drawn as strokes rather than a solid fill. The set is line work throughout,
    and a filled triangle was the one glyph whose optical weight read about
    twice as heavy as its neighbours in the contact sheet.
    """
    d.stroke_path([(0.28, 0.14), (0.84, 0.50), (0.28, 0.86), (0.28, 0.14)],
                  W_MAIN, GOLD)
    d.line(0.28, 0.50, 0.84, 0.50, W_HAIR, GOLD_DIM)


def ic_chrome(d):
    """Browser: a globe with meridians, not Chrome's colour wheel."""
    d.circle(0.5, 0.5, 0.40, W_MAIN, GOLD)
    d.line(0.10, 0.5, 0.90, 0.5, W_THIN, GOLD)
    for rx in (0.17, 0.34):
        d.d.ellipse([d.p(0.5 - rx), d.p(0.10), d.p(0.5 + rx), d.p(0.90)],
                    outline=GOLD, width=int(W_HAIR * d.k))
    d.arc(0.5, 0.5, 0.40, 250, 290, W_THIN, GOLD)


def ic_gmail(d):
    """Mail: an envelope, flap open."""
    d.rrect(0.10, 0.28, 0.90, 0.80, 0.06, W_MAIN, GOLD)
    d.stroke_path([(0.10, 0.31), (0.50, 0.60), (0.90, 0.31)], W_THIN, GOLD)
    d.line(0.10, 0.80, 0.38, 0.55, W_HAIR, GOLD_DIM)
    d.line(0.90, 0.80, 0.62, 0.55, W_HAIR, GOLD_DIM)


def ic_photos(d):
    """Photos: overlapping frames, a pinwheel of sheets."""
    d.rrect(0.10, 0.22, 0.66, 0.66, 0.08, W_THIN, GOLD_DIM)
    d.rrect(0.30, 0.38, 0.90, 0.84, 0.08, W_MAIN, GOLD)
    d.disc(0.46, 0.55, 0.075, GOLD_LIGHT)
    d.stroke_path([(0.36, 0.78), (0.52, 0.62), (0.66, 0.74), (0.82, 0.56)],
                  W_HAIR, GOLD)


def ic_calendar(d):
    """Calendar: a page with a header band, two hangers and a day grid.

    Visual review: frame and header stay, the day dots were the problem - the
    tile was the second brightest in the set and read as busy. The dots are
    smaller (0.046 -> 0.034) and two of the four are dimmed, so the grid is
    legible without competing with the glyphs around it.
    """
    d.rrect(0.12, 0.20, 0.88, 0.88, 0.08, W_MAIN, GOLD)
    d.line(0.12, 0.38, 0.88, 0.38, W_THIN, GOLD)
    d.line(0.32, 0.10, 0.32, 0.28, W_THIN, GOLD)
    d.line(0.68, 0.10, 0.68, 0.28, W_THIN, GOLD)
    d.disc(0.34, 0.58, 0.034, GOLD)
    d.disc(0.50, 0.58, 0.034, GOLD_DIM)
    d.disc(0.66, 0.58, 0.034, GOLD)
    d.disc(0.34, 0.74, 0.034, GOLD_DIM)


def ic_maps(d):
    """Maps: a folded map panel with a route and a pin."""
    d.stroke_path([(0.12, 0.24), (0.38, 0.34), (0.62, 0.24), (0.88, 0.34),
                   (0.88, 0.76), (0.62, 0.66), (0.38, 0.76), (0.12, 0.66), (0.12, 0.24)],
                  W_THIN, GOLD)
    d.line(0.38, 0.34, 0.38, 0.76, W_HAIR, GOLD_DIM)
    d.line(0.62, 0.24, 0.62, 0.66, W_HAIR, GOLD_DIM)
    d.arc(0.5, 0.42, 0.20, 150, 390, W_MAIN, GOLD_LIGHT)
    d.disc(0.5, 0.24, 0.055, GOLD)


def ic_youtube(d):
    """Video: a screen with a play mark, not the rounded red rectangle.

    Visual review: on the 64px rendition the play triangle was too small
    against the frame. The mark is grown about 20% (half-height 0.12 -> 0.145)
    and the frame eases off to W_FRAME_LIGHT so the eye lands on the play, not
    on the outline.
    """
    d.rrect(0.06, 0.24, 0.94, 0.76, 0.08, W_FRAME_LIGHT, GOLD)
    d.polygon([(0.40, 0.355), (0.68, 0.50), (0.40, 0.645)], GOLD, fill=GOLD_LIGHT)
    d.line(0.06, 0.24, 0.94, 0.24, W_HAIR, GOLD_BORDER)


def ic_music(d):
    """Music: a beamed pair of notes.

    Stems are W_MAIN rather than W_THIN: at 48dp a thin stem on a small note
    head is the first thing in the set to disappear, and this glyph measured
    the lowest edge energy of the eighteen.
    """
    d.line(0.36, 0.72, 0.36, 0.20, W_MAIN, GOLD)
    d.line(0.36, 0.20, 0.78, 0.28, W_MAIN, GOLD)
    d.line(0.78, 0.28, 0.78, 0.62, W_MAIN, GOLD)
    d.disc(0.28, 0.72, 0.115, GOLD)
    d.disc(0.70, 0.62, 0.115, GOLD)


def ic_blackgold_clock(d):
    """Our own clock: the flip-card look of the frozen widget.

    Two cards with a hinge seam, so the icon is the widget at 48dp. This one is
    the brand mark, and it is the only glyph allowed to be literal.
    """
    for x0, x1 in ((0.12, 0.47), (0.53, 0.88)):
        d.rrect(x0, 0.26, x1, 0.74, 0.05, W_THIN, GOLD)
        d.line(x0, 0.50, x1, 0.50, W_HAIR, GOLD_DIM)
    d.line(0.20, 0.38, 0.20, 0.46, W_MAIN, GOLD_LIGHT)
    d.line(0.39, 0.38, 0.39, 0.46, W_MAIN, GOLD_LIGHT)
    d.line(0.20, 0.56, 0.20, 0.64, W_MAIN, GOLD_LIGHT)
    d.line(0.39, 0.56, 0.39, 0.64, W_MAIN, GOLD_LIGHT)
    d.line(0.61, 0.38, 0.61, 0.46, W_MAIN, GOLD_LIGHT)
    d.line(0.80, 0.38, 0.80, 0.46, W_MAIN, GOLD_LIGHT)
    d.line(0.61, 0.56, 0.61, 0.64, W_MAIN, GOLD_LIGHT)
    d.line(0.80, 0.56, 0.80, 0.64, W_MAIN, GOLD_LIGHT)
    d.line(0.12, 0.20, 0.88, 0.20, W_HAIR, GOLD_BORDER)


def ic_files(d):
    """Files: a folder with a tab and a hint of contents.

    The dock's fifth app on the POCO is the Files/«очистить» launcher icon; the
    catalog had Phone/SMS/Chrome/Camera but no folder, so the dock set was
    incomplete. Same one-metal treatment as the rest: GOLD strokes on the dark
    base, a hairline for the content edge.
    """
    d.stroke_path([(0.20, 0.34), (0.20, 0.26), (0.44, 0.26), (0.52, 0.34)], W_THIN, GOLD)
    d.rrect(0.20, 0.34, 0.80, 0.78, 0.05, W_MAIN, GOLD)
    d.line(0.30, 0.50, 0.70, 0.50, W_HAIR, GOLD_DIM)


ICONS = {
    "ic_settings": ic_settings,
    "ic_camera": ic_camera,
    "ic_gallery": ic_gallery,
    "ic_notes": ic_notes,
    "ic_compass": ic_compass,
    "ic_weather": ic_weather,
    "ic_phone": ic_phone,
    "ic_files": ic_files,
    "ic_contacts": ic_contacts,
    "ic_messages": ic_messages,
    "ic_playstore": ic_playstore,
    "ic_chrome": ic_chrome,
    "ic_gmail": ic_gmail,
    "ic_photos": ic_photos,
    "ic_calendar": ic_calendar,
    "ic_maps": ic_maps,
    "ic_youtube": ic_youtube,
    "ic_music": ic_music,
    "ic_blackgold_clock": ic_blackgold_clock,
}


def normalise(glyph, target=0.56):
    """Fit a glyph to one optical size across the whole set.

    Each glyph was drawn in its own natural coordinate extents - the gear fills
    0.87 of the box, the video screen only 0.48 - which left bounding boxes
    between 60 and 105 px on a 192 px canvas. That is a 1.75x difference in
    optical weight, and a launcher grid makes it obvious: some icons read as
    large and some as small for no reason the viewer can name.

    Fixed by measuring the alpha bounding box and rescaling so every glyph fits
    the same target box, uniformly (never stretched - a wide symbol keeps its
    proportions and is sized by its long axis), then centring it. The generator
    measures this after rendering, so the set cannot drift apart again.

    target is 0.56, not 0.76: normalising to a larger box also multiplies the
    ink, and at 0.76 the glyph coverage went from 6-12% to 15-28% and the plate
    mean luminance from ~21 to as much as 51 - a launcher full of icons that
    light. Uniformity is worth having without spending the AMOLED black on it.
    """
    a = np.asarray(glyph, dtype=np.float32)[..., 3]
    ys, xs = np.nonzero(a > 8)
    if len(xs) == 0:
        return glyph

    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    crop = Image.fromarray(np.asarray(glyph, dtype=np.uint8), "RGBA").crop(
        (int(x0), int(y0), int(x1), int(y1))
    )
    side = int(S * target)
    scale = side / max(crop.width, crop.height)
    nw, nh = max(1, int(round(crop.width * scale))), max(1, int(round(crop.height * scale)))
    crop = crop.resize((nw, nh), Image.LANCZOS)

    out = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    out.paste(crop, ((S - nw) // 2, (S - nh) // 2))
    return out


def render(name):
    d = Draw()
    ICONS[name](d)
    return compose(canvas(), normalise(d.output()))


def check_readability(path, sizes=(48, 64, 96)):
    """Measure whether the glyph still reads once downscaled.

    A glyph can look right at 192 and turn to mush at 48, which is the size a
    launcher actually shows. The proxy is edge energy: downscale, then count how
    much of the icon is mid-tone transition rather than flat plate or flat
    highlight. An icon whose strokes have collapsed reports near zero.
    """
    src = np.asarray(Image.open(path).convert("L"), dtype=np.float32)
    out = {}
    for s in sizes:
        small = np.asarray(
            Image.open(path).convert("L").resize((s, s), Image.LANCZOS),
            dtype=np.float32,
        )
        gx = np.abs(np.diff(small, axis=1)).mean()
        gy = np.abs(np.diff(small, axis=0)).mean()
        out[s] = float((gx + gy) / 2.0)
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", default="")
    ap.add_argument("--sheet", action="store_true", help="write the review contact sheet")
    ap.add_argument("--check", action="store_true", help="report legibility and plate luminance")
    args = ap.parse_args()

    names = [n.strip() for n in args.only.split(",") if n.strip()] or list(ICONS)
    unknown = [n for n in names if n not in ICONS]
    if unknown:
        ap.error("unknown icon(s): " + ", ".join(unknown))

    os.makedirs(OUT, exist_ok=True)
    for n in names:
        img = render(n).resize((SIZE, SIZE), Image.LANCZOS)
        p = os.path.join(OUT, f"{n}.png")
        img.save(p, "PNG", optimize=True)
        if args.check:
            e = check_readability(p)
            L = float(np.asarray(img.convert("L"), dtype=np.float32).mean())
            print(f"  {n:22} plateL={L:5.1f}  edge@48={e[48]:5.2f} @64={e[64]:5.2f} @96={e[96]:5.2f}")
        else:
            print(f"  {n:22} -> {n}.png")

    if args.sheet:
        os.makedirs(os.path.dirname(SHEET), exist_ok=True)
        names = list(ICONS)
        cols, pad = 6, 14
        big = SIZE
        small = 64
        # Two rows per icon: full size for stroke and colour judgement, and a
        # 64px rendition for the size a launcher actually shows. Judging a
        # 48-96dp set from 192px artwork alone is how thin strokes survive
        # review and then fall apart on a home screen.
        cell_h = big + small + pad
        rows = (len(names) + cols - 1) // cols
        sheet = Image.new(
            "RGB",
            (cols * (big + pad) + pad, rows * (cell_h + pad) + pad),
            (26, 26, 26),
        )
        for i, n in enumerate(names):
            im = Image.open(os.path.join(OUT, f"{n}.png"))
            x = pad + (i % cols) * (big + pad)
            y = pad + (i // cols) * (cell_h + pad)
            sheet.paste(im, (x, y))
            sheet.paste(im.resize((small, small), Image.LANCZOS),
                        (x + (big - small) // 2, y + big + pad // 2))
        sheet.save(SHEET, "JPEG", quality=94)
        print(f"  contact sheet -> {SHEET}")

    print(f"done: {len(names)} icon(s)")


if __name__ == "__main__":
    main()
