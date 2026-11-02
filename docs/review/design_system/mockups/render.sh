#!/usr/bin/env bash
# Render the Design System Pass mockups to PNG.
# Review artifact only — nothing here touches the app or theme modules.
#
# Two passes per image on purpose: measure the real content bottom, render with
# slack (Chromium clips the in-flow nav bar when the viewport equals the content
# height exactly), then crop to the measured bottom. No dead space in the output.
set -eu
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT="${1:-$HERE/../proposed}"
DN="${2:-$HERE/../daynight}"
SCALE=2
mkdir -p "$OUT" "$DN"

CHROME="$(command -v chromium || command -v google-chrome)"
URL="file://$HERE/mockup.html"

render_one() {  # screen theme night outdir prefix
  local screen="$1" theme="$2" night="$3" dir="$4" prefix="$5"
  local qs="?screen=$screen&theme=$theme&night=$night"
  local bottom
  bottom="$("$CHROME" --headless=new --disable-gpu --no-sandbox --virtual-time-budget=1500 \
      --dump-dom "$URL$qs&measure=1" 2>/dev/null | grep -oE 'PROBE_H=[0-9]+' | head -1 | cut -d= -f2)"
  [ -n "$bottom" ] || { echo "measure failed for $screen/$theme/$night" >&2; exit 1; }
  local tall=$((bottom + 240)) raw
  raw="$dir/.$prefix.png"
  "$CHROME" --headless=new --disable-gpu --no-sandbox --hide-scrollbars \
    --force-device-scale-factor=$SCALE --window-size="420,$tall" \
    --screenshot="$raw" "$URL$qs" >/dev/null 2>&1
  python3 - "$raw" "$dir/$prefix.png" "$bottom" "$SCALE" <<'PY'
import sys
from PIL import Image
src, dst, bottom, scale = sys.argv[1], sys.argv[2], int(sys.argv[3]), int(sys.argv[4])
im = Image.open(src).convert('RGB')
im.crop((0, 0, im.width, min(im.height, bottom * scale))).save(dst)
PY
  rm -f "$raw"
  echo "  $prefix.png ($bottom px)"
}

echo "== proposed (day) =="
for screen in home alarm calendar settings; do
  for theme in luxury platinum carbon; do
    render_one "$screen" "$theme" 0 "$OUT" "proposed_${screen}_${theme}"
  done
done

echo "== day / night (Home and Alarm) =="
for screen in home alarm; do
  for theme in luxury platinum carbon; do
    render_one "$screen" "$theme" 0 "$DN" "${screen}_${theme}_day"
    render_one "$screen" "$theme" 1 "$DN" "${screen}_${theme}_night"
  done
done
echo "out: $OUT  |  daynight: $DN"
