package com.htcsense.blackgold.theme.preview

/**
 * Which of the frozen widget's three digit sets belongs to a wallpaper.
 *
 * The clock ships Classic, AMOLED and Luxury digits; there is no Tech set, and
 * inventing one here would put a fourth look on screen that the widget cannot
 * actually show. Tech therefore takes the AMOLED digits, and the Theme Preview
 * says so in the preset's own description instead of hiding the substitution.
 *
 * Two screens need this answer - the wallpaper detail paints the widget over the
 * chosen wallpaper, and the home screen mock paints it for a preset - so it lives
 * in one place rather than in both.
 */
fun clockLookFor(wallpaperKey: String?): ClockLook = when (wallpaperKey) {
    "minimal" -> ClockLook.CLASSIC
    "carbon" -> ClockLook.AMOLED
    "tech" -> ClockLook.AMOLED
    else -> ClockLook.LUXURY
}
