#!/usr/bin/env python3
"""Housing black depth, audit point 2.8, measured with one instrument.

The housing is the field the gold frame surrounds: the padding ring, the band
between the cards and the weather strip, and the weather-strip background. It is
the largest single area of the widget and the only one that used to be a flat
#FF000000.

Three things make this measurement easy to get wrong, and all three were wrong
here once:

  - sampling the wallpaper behind the phone instead of the housing. On the full
    mockup the widget sits on a gold aurora; a box placed below the widget
    returns mean 30.8 with 1.2 % black pixels and looks exactly like the "warm
    graphite" the audit asks for. Everything below is taken from the straightened
    crop, inside the frame.
  - letting the neighbours into the box. A flip card face is itself dark and warm
    (#1D1B16 -> #100F0D), the weather icon is a glowing gold disc, and the strip
    text is gold and ivory. A full-width average across the strip of the device
    screenshot returns lum 13 with R-B 15 - that is the icon's halo, not the
    housing. So every box below was picked by looking at the image first, and R-B
    is printed next to the luminance so a contaminated box gives itself away: the
    housing is warm by 4..8, not by 15.
  - filtering the box before summarising it. A luminance window (drop everything
    above 45 so glyph edges cannot lift the median) was tried first and had to
    go: on the two clean images it moves the answer by at most one level, while
    on the before shot it threw away the 94 % of the box that was the finding and
    reported the surviving text edges as if they were the housing - lum 24.7,
    brighter than the mockup. The statistic is now the plain per-channel median,
    with the share of exact #000000 printed beside it.

    python3 tools/housing_black.py            # table + chart
    python3 tools/housing_black.py --no-chart
"""
import argparse
import os

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MOCKUP = os.path.join(ROOT, "docs/review/typography/reference_mockup.png")
RENDER = os.path.join(ROOT, "app/src/main/res/drawable-nodpi/widget_preview.png")
SHOT = os.path.join(ROOT, "docs/review/flip/widget_with_flippers.png")
OUT = os.path.join(ROOT, "docs/review/luxury/point8_housing_profile.png")

# widget_bg_p100 body stops, as declared in res/values/colors.xml
STOPS = [(0.0, (0x0F, 0x0D, 0x09)), (0.5, (0x08, 0x07, 0x05)), (1.0, (0x12, 0x0F, 0x0A))]

# label -> (x0, y0, x1, y1), each one checked by eye on the image it names
BOXES = {
    "mockup": [
        ("top ring",          (20, 18, 805, 27)),
        ("band under cards",  (20, 366, 805, 378)),
        ("strip left",        (20, 470, 300, 512)),
        ("strip right",       (760, 400, 805, 505)),
        ("strip bottom",      (20, 505, 805, 516)),
        ("side ring",         (16, 40, 32, 340)),
    ],
    "preview": [
        ("top ring",          (14, 8, 486, 14)),
        ("band under cards",  (14, 236, 486, 244)),
        ("strip left",        (14, 300, 150, 340)),
        ("strip right",       (470, 260, 486, 330)),
        ("strip bottom",      (14, 350, 486, 358)),
        ("side ring",         (8, 40, 20, 230)),
    ],
    "before (device)": [
        ("top ring",          (40, 12, 1000, 28)),
        ("band under cards",  (40, 470, 1000, 486)),
        ("strip left",        (40, 630, 300, 720)),
        ("strip bottom",      (40, 745, 300, 800)),
        ("side ring",         (8, 60, 26, 460)),
    ],
}


def lum(rgb):
    return 0.299 * rgb[..., 0] + 0.587 * rgb[..., 1] + 0.114 * rgb[..., 2]


def ramp(t):
    """Luminance of the declared three-stop bowl at height fraction t."""
    t = min(max(t, 0.0), 1.0)
    for i in range(len(STOPS) - 1):
        t0, c0 = STOPS[i]
        t1, c1 = STOPS[i + 1]
        if t <= t1:
            u = 0.0 if t1 == t0 else (t - t0) / (t1 - t0)
            return float(lum(np.array(c0) * (1 - u) + np.array(c1) * u))
    return float(lum(np.array(STOPS[-1][1])))


def measure(path, boxes):
    """Per-box median housing luminance, warm offset and pure-black share."""
    a = np.asarray(Image.open(path).convert("RGB")).astype(np.float64)
    h = a.shape[0]
    rows = []
    for label, (x0, y0, x1, y1) in boxes:
        sub = a[y0:y1, x0:x1].reshape(-1, 3)
        l = lum(sub)
        m = np.median(sub, 0)
        rows.append((label, (y0 + y1) / 2 / h, float(lum(m[None, :])[0]),
                     float(m[0] - m[2]), float((l == 0).mean() * 100), len(sub)))
    return rows


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-chart", action="store_true")
    args = ap.parse_args()

    print("declared bowl: " + " -> ".join(f"t={t:.1f} lum {ramp(t):.1f}" for t, _ in STOPS))
    results = {}
    for name, path in (("mockup", MOCKUP), ("preview", RENDER), ("before (device)", SHOT)):
        rows = measure(path, BOXES[name])
        results[name] = rows
        print(f"\n{name}   ({os.path.basename(path)})")
        for label, t, l, rb, zero, n in rows:
            print(f"  {label:16s} t {t:.2f}  lum {l:5.1f}  R-B {rb:4.1f}  "
                  f"#000 {zero:5.1f}%  box {n:6d}  ramp {ramp(t):5.1f}")

    if args.no_chart:
        return

    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt

    fig, ax = plt.subplots(figsize=(9.4, 4.8), dpi=140)
    t = np.linspace(0, 1, 201)
    ax.plot(t, [ramp(v) for v in t], "-", lw=2, color="#c9a253",
            label="widget_bg_p100 body, declared stops")
    for name, style, col in (("mockup", "o", "#2e7d32"),
                             ("preview", "x", "#1565c0"),
                             ("before (device)", "|", "#9e9e9e")):
        rows = results[name]
        ax.plot([r[1] for r in rows], [r[2] for r in rows], style, ms=7, ls="none",
                color=col, label=f"{name}: measured")
    ax.set_xlabel("fraction of widget height (top -> bottom)")
    ax.set_ylabel("housing luminance (0.299R+0.587G+0.114B)")
    ax.set_title("Point 2.8 - the housing is warm graphite, not a void")
    ax.set_ylim(-1, 22)
    ax.grid(alpha=0.25)
    ax.legend(fontsize=8, loc="upper center", ncol=4)
    fig.tight_layout()
    fig.savefig(OUT)
    print(f"\nchart -> {os.path.relpath(OUT, ROOT)}")


if __name__ == "__main__":
    main()
