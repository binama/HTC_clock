#!/usr/bin/env python3
"""The seam between the card band and the weather strip, audit point 2.3.

Finds the lit divider row in three images - the mockup, the shipped preview
render, and a screenshot of the widget on the POCO X6 Pro - and prints the
profile along it.

The statistic that matters is the row MINIMUM across the body, not the mean and
not the share of gold pixels. The audit's "hairline 22-23 px under the top
frame, 75-78 % coverage, colour (186,154,103)" does score 75.6 % gold coverage
on exactly that row of the mockup, and it is not a line: it is the tops of the
four digits, and the coverage is the digits' width. A row drawn into the housing
stays bright everywhere across the body, including in the gap between the cards
and in the padding ring at the sides; a row of glyph tops goes dark in both.

    python3 tools/hairline_profile.py [device_screenshot.png]

Without an argument the device row is skipped.
"""
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MOCKUP = os.path.join(ROOT, "docs/review/typography/reference_mockup.png")
RENDER = os.path.join(ROOT, "app/src/main/res/drawable-nodpi/widget_preview.png")
SHOT = sys.argv[1] if len(sys.argv) > 1 else None

# name -> (outer box of the widget body, frame thickness). Boxes checked by eye;
# the mockup's is confirmed independently by its aspect, 1.544 against the 1.542
# the audit's summary table printed. The device box is `uiautomator` widget_root
# bounds - re-dump before trusting it, the launcher moves the widget between
# placements, and frame thickness is the gold border measured from those bounds.
#
# Both insets are the frame plus the antialiased housing column next to it: the
# mockup's seam starts at x=14, two rows in from the frame at 6..10, and the
# device's starts at x=94, one px in from the frame at 89..92. Those single dark
# pixels are the rounded inner corner of the body fill, not a broken seam, and
# the row MINIMUM the test uses would otherwise be decided by them.
BOXES = {
    "mockup": ((4, 6, 816, 532), 10),
    "preview": ((0, 0, 500, 391), 3),
    "device": ((89, 165, 1131, 982), 5),
}


def lum(a):
    return 0.299 * a[..., 0] + 0.587 * a[..., 1] + 0.114 * a[..., 2]


def seam_rows(L, box, frame, min_floor=30.0, med_floor=50.0):
    """Rows that never fall below `min_floor` anywhere inside the frame."""
    x0, y0, x1, y1 = box
    return [y for y in range(y0 + frame, y1 - frame)
            if L[y, x0 + frame:x1 - frame].min() >= min_floor
            and np.median(L[y, x0 + frame:x1 - frame]) >= med_floor]


def report(name, path, box, frame):
    w = np.asarray(Image.open(path).convert("RGB")).astype(float)
    L = lum(w)
    x0, y0, x1, y1 = box
    img_h, img_w = L.shape
    if img_w < x1 or img_h < y1:
        # A crop of the widget rather than the whole screen: the box origin
        # becomes the image origin.
        x1, y1 = x1 - x0, y1 - y0
        x0 = y0 = 0
    rows = seam_rows(L, (x0, y0, x1, y1), frame)
    print(f"=== {name} ===  body {x1 - x0}x{y1 - y0}  aspect {(x1 - x0) / (y1 - y0):.3f}")
    if not rows:
        print("  no row stays lit across the whole body")
        return
    c0 = float(np.mean(rows)) + 0.5
    xi0, xi1 = x0 + frame, x1 - frame
    print(f"  seam rows: {rows}   centre t={(c0 - y0) / (y1 - y0):.4f}")
    print(f"  lum across the seam: min {L[int(c0), xi0:xi1].min():.1f}"
          f"  median {np.median(L[int(c0), xi0:xi1]):.1f}"
          f"  max {L[int(c0), xi0:xi1].max():.1f}")
    rgb = w[int(c0), xi0:xi1]
    print(f"  median rgb on the seam ({rgb[..., 0].mean():.0f},"
          f"{rgb[..., 1].mean():.0f},{rgb[..., 2].mean():.0f})"
          f"  R-B {np.median(rgb[..., 0] - rgb[..., 2]):.0f}")
    print("  profile left -> right, 12 buckets:")
    step = (xi1 - xi0) / 12
    print("   ", " ".join(f"{np.median(L[int(c0), int(xi0 + i * step):int(xi0 + (i + 1) * step)]):4.0f}"
                          for i in range(12)))
    for off in (-2, -1, 1, 2):
        y = int(c0) + off
        print(f"  {off:+d} row: min {L[y, xi0:xi1].min():5.1f}"
              f"  median {np.median(L[y, xi0:xi1]):5.1f}")
    for label, a, b in (("starts", xi0 - 3, xi0 + 3), ("ends", xi1 - 3, xi1 + 3)):
        print(f"  {label} at x={xi0 if label == 'starts' else xi1}:"
              f" lum {[round(v, 1) for v in L[int(c0), a:b]]}")


if __name__ == "__main__":
    report("mockup", MOCKUP, *BOXES["mockup"])
    print()
    report("preview", RENDER, *BOXES["preview"])
    if SHOT:
        print()
        report("device", SHOT, *BOXES["device"])
