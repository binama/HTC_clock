"""Import the HTC Weather Assets archive as Android drawables."""

import argparse
import io
import math
from pathlib import Path
from zipfile import ZipFile

from PIL import Image, ImageChops, ImageEnhance

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
PACKAGE = ROOT / "app/src/main/java/com/htcsense/blackgold/weather"
THEMES = (("Luxury_Gold", "gold"), ("Platinum_Silver", "silver"), ("Carbon_Dark", "carbon"))
STATES = (
    "clear_day", "clear_night", "partly_cloudy_day", "partly_cloudy_night",
    "cloudy", "overcast", "fog", "rain", "heavy_rain", "sleet", "snow",
    "thunderstorm", "sunrise", "sunset", "wind",
)
QUIET_STATES = {"cloudy", "overcast", "fog"}
MIDTONE_LIFT = [round(255 * (value / 255) ** 0.74) for value in range(256)]


def brighter_art(image, exposure=1.0):
    colors = ImageEnhance.Color(image.convert("RGB")).enhance(1.28)
    colors = colors.point(MIDTONE_LIFT * 3)
    if exposure != 1.0:
        colors = ImageEnhance.Brightness(colors).enhance(exposure)
    colors.putalpha(image.getchannel("A"))
    return colors


def make_motion_visible(frames, durations, alpha, side_margin=0):
    left, top, right, bottom = alpha.point(lambda value: 255 if value >= 5 else 0).getbbox()
    width, height = alpha.size
    distance_x = min(13, max(0, left - side_margin), max(0, width - right - side_margin))
    distance_y = min(5, top, height - bottom)
    elapsed = 0
    loop_duration = sum(durations)
    result = []
    for frame, duration in zip(frames, durations):
        wave = math.sin(math.tau * elapsed / loop_duration)
        shifted = Image.new("RGBA", frame.size)
        shifted.paste(
            brighter_art(frame, 1.0 + wave * 0.09),
            (round(distance_x * wave), round(distance_y * wave)),
        )
        result.append(shifted)
        elapsed += duration
    return result


def soften_fog_edges(icon, frames, alpha):
    # The source artwork has straight vertical seams inside its transparent canvas.
    # Use the same envelope for the still and every frame, before adding motion.
    left, _, right, _ = alpha.point(lambda value: 255 if value >= 5 else 0).getbbox()
    fade = max(1, (right - left) * 0.14)
    mask_row = []
    for x in range(alpha.width):
        position = max(0, min(1, min(x - left, right - 1 - x) / fade))
        mask_row.append(round(255 * position * position * (3 - 2 * position)))
    mask = Image.new("L", (alpha.width, 1))
    mask.putdata(mask_row)

    def apply(frame):
        envelope = mask.resize(frame.size, Image.Resampling.BILINEAR)
        frame.putalpha(ImageChops.multiply(frame.getchannel("A"), envelope))
        return frame

    return apply(icon), [apply(frame) for frame in frames]


def import_images(icon, source, state, still_output, motion_output):
    if source.size != (2 * icon.width, 2 * icon.height):
        raise ValueError(f"Weather icon and animation canvases do not match: {still_output.name}")

    frames, durations = [], []
    alpha = icon.getchannel("A").resize(source.size, Image.Resampling.NEAREST)
    for index in range(source.n_frames):
        source.seek(index)
        frame = source.convert("RGBA")
        frames.append(frame)
        alpha = ImageChops.lighter(alpha, frame.getchannel("A"))
        durations.append(source.info.get("duration", 125))

    if state == "fog":
        icon, frames = soften_fog_edges(icon, frames, alpha)
        alpha = icon.getchannel("A").resize(source.size, Image.Resampling.NEAREST)
        for frame in frames:
            alpha = ImageChops.lighter(alpha, frame.getchannel("A"))

    if state in QUIET_STATES:
        frames = make_motion_visible(frames, durations, alpha, side_margin=8 if state == "fog" else 0)
        for frame in frames:
            alpha = ImageChops.lighter(alpha, frame.getchannel("A"))
    else:
        frames = [brighter_art(frame) for frame in frames]

    # Keep a fixed crop for the whole loop. Extra room preserves soft edges and
    # the outermost precipitation without making the icon jump between frames.
    cutoff = 1 if state == "fog" else 5
    padding = 12 if state == "fog" else 6
    left, top, right, bottom = alpha.point(lambda value: 255 if value >= cutoff else 0).getbbox()
    box = (
        max(0, (left - padding) // 2 * 2),
        max(0, (top - padding) // 2 * 2),
        min(source.width, (right + padding + 1) // 2 * 2),
        min(source.height, (bottom + padding + 1) // 2 * 2),
    )
    brighter_art(icon).crop(tuple(edge // 2 for edge in box)).save(still_output, optimize=True)
    width, height = box[2] - box[0], box[3] - box[1]
    size = (round(192 * width / max(width, height)), round(192 * height / max(width, height)))
    frames = [frame.crop(box).resize(size, Image.Resampling.LANCZOS) for frame in frames]
    frames[0].save(
        motion_output, save_all=True, append_images=frames[1:], duration=durations,
        loop=0, format="WEBP", quality=76, method=4, minimize_size=True,
    )


def import_archive(archive):
    for directory in ("drawable-nodpi", "drawable-v28", "raw"):
        (RES / directory).mkdir(exist_ok=True)
    aliases = []
    for folder, suffix in THEMES:
        for state in STATES:
            prefix = f"HTC_Weather_Assets/{folder}"
            name = f"wx_{suffix}_{state}"
            icon_data = io.BytesIO(archive.read(f"{prefix}/weather_icons_png/{state}.png"))
            encoded = io.BytesIO(archive.read(f"{prefix}/animations_webp/{state}.webp"))
            with Image.open(icon_data) as icon, Image.open(encoded) as source:
                import_images(
                    icon.convert("RGBA"), source, state,
                    RES / "drawable-nodpi" / f"{name}.png",
                    RES / "raw" / f"{name}_loop.webp",
                )
            (RES / "drawable-v28" / f"{name}_motion.xml").write_text(
                '<?xml version="1.0" encoding="utf-8"?>\n'
                '<animated-image xmlns:android="http://schemas.android.com/apk/res/android"\n'
                f'    android:src="@raw/{name}_loop"\n'
                '    android:autoStart="true"\n'
                '    android:repeatCount="infinite" />\n',
            )
            aliases.append(f'    <item name="{name}_motion" type="drawable">@drawable/{name}</item>')
    (RES / "values" / "weather_art_fallbacks.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
        + "\n".join(aliases) + "\n</resources>\n",
    )


def write_mapping():
    entries = []
    for state in STATES:
        # Cool blues for clouds and precipitation, vivid warm colors for the horizon.
        suffix = "gold" if state in ("sunrise", "sunset") else "silver"
        asset = f"R.drawable.wx_{suffix}_{state}"
        entries.append(f"    {state.upper()}({asset}, {asset}_motion),")
    (PACKAGE / "WeatherArtwork.kt").write_text(
        """package com.htcsense.blackgold.weather

import androidx.annotation.DrawableRes
import com.htcsense.blackgold.R

// Resource table generated by tools/import_weather_art.py.
enum class WeatherArtwork(
    @param:DrawableRes private val still: Int,
    @param:DrawableRes private val motion: Int,
) {
"""
        + "\n".join(entries) + """

    ;

    @DrawableRes
    fun drawable(animate: Boolean = false): Int = if (animate) motion else still
}
""",
    )


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    args = parser.parse_args()
    with ZipFile(args.archive) as archive:
        import_archive(archive)
    write_mapping()
