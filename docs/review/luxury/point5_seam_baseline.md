# Point 5 — seam (analysis / preview only)

Status: **analysis only**. Nothing in the product was changed for Point 5; the
current implementation was measured as built and compared against the mockup.
The preview sheet is `point5_seam_compare.png`.

## What the seam is made of right now

`app/src/main/res/drawable/flip_card.xml`, layer 1 — a 3 dp band centred
vertically in the card:

- dark band `card_seam` `#060504` (2 dp of the 3 dp item);
- highlight `card_seam_highlight` `#8A6A34` inside the same item at
  `top=2dp, bottom=1dp` — a 0-height range in XML terms, but Android still
  paints the 1 px boundary row. Verified live: it renders.
- hinge barrels: two 5x18 dp `flip_pivot` ovals, 2 dp from each card edge,
  centred on the seam (layout lines 84–97).

Measured on the real 12:00 capture (no new device access needed):

```
card face  [23,22,17]  (#171611 — centerColor of the spec gradient)
y 414..418  [6,5,4]    card_seam, 5 px
y 419       [137,106,52] card_seam_highlight, exactly 1 px (#8A6A34)
y 420..421  [6,5,4]    card_seam
y 422       face again — abrupt, no shadow on either side
```

So the live band is 9 px = **3.0 dp** (8 px dark + 1 px gold), the gold line is
1 px = **0.33 dp**, brightness 137 (0.54 of the mockup line).

## What the mockup shows

The mockup seam sits at y=351..356 over a ~295 px card face, i.e. the band is
~9 mock px; scaled to our 446 px slot that is **~4.5 dp**, versus our 3.0 dp.

- band: ~9 px → ~4.5 dp at our scale (ours: 3.0 dp);
- gold line: 1–2 mock px with peak brightness ~234 (ours: 137, `#8A6A34`);
- soft shadow: ~2 px fade above and ~2 px fade below the band (ours: none —
  the face meets the band abruptly);
- **broad valley**: the mockup card face dims from ~35 to ~13 (to ~37 % of its
  top brightness) over roughly ±60 mock px around the seam and recovers
  symmetrically below. Our card carries only the spec vertical gradient
  `#1D1B16 → #171611 → #100F0D` with no local valley; the live profile confirms
  the XML exactly (28 at the top, 17 at the bottom, flat near the seam).
- hinge barrels: **absent** in the mockup — its gold line runs to the card edge.
  Ours are a deliberate frozen-design element (marked as accepted in the Point
  4 review history); kept as-is.
- the seam cuts through the glyphs in both — same split-flap mechanics, and in
  ours the gold line stays visible inside the digit counters (e.g. inside `0`
  at 12:00), which matches the mockup's look of a physical flap split.

## Candidate work items (nothing applied yet)

1. broader face valley around the seam — the largest visual delta;
2. soft shadow above and below the band (the local, sharper component);
3. brighter and/or 2 px gold line (mockup peak 234 vs our 137);
4. band +1…1.5 dp (~3.0 → ~4.5 dp at the mockup scale).

These are all changes inside `flip_card.xml` layers (plus, if ever wanted, the
gradient stops); no layout, no slot geometry, no digit assets — so the frozen
Points 2–4 stay untouched, and every variant is reproducible with the same
preview-first workflow used for points 2–4.

## Not done

- no product change, no build, no install for Point 5;
- no new device measurements: the live profile comes from the 12:00 capture
  already on file.
