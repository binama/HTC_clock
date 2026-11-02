package com.htcsense.blackgold.design

/**
 * The six material sets of the Design System Pass: three themes, two states.
 *
 * Ported value-for-value from the approved mockups, where the same numbers live
 * as CSS custom properties. Keeping night as its own literals rather than
 * deriving it from day by a factor is deliberate: night is a relighting, and one
 * multiplier would reproduce exactly the flat dim the review rejected.
 */

// ---- Luxury Gold ----

internal val GoldDay = MaterialSpec(
    background = 0xFF040302.toInt(),
    vignette = 0x3396641C,
    panel = 0xFF15120A.toInt(),
    panelLift = 0xFF1C1810.toInt(),
    panelSunk = 0xFF0D0B06.toInt(),
    divider = 0x1AECCD8C,
    heroMetal = intArrayOf(
        0xFFFFF1C4.toInt(), 0xFFE9BD6C.toInt(), 0xFFA8792C.toInt(),
        0xFFF4D791.toInt(), 0xFFC99A44.toInt(),
    ),
    controlMetal = intArrayOf(0xFFF7E3B4.toInt(), 0xFFC69A4B.toInt()),
    onControl = 0xFF1A1405.toInt(),
    hairline = intArrayOf(0xFFF6DDA0.toInt(), 0xFF8D6A2A.toInt(), 0xFFD9B25F.toInt()),
    glow = 0x4DECB65C,
    glowRadiusDp = 46f,
    textPrimary = 0xFFF8F2E6.toInt(),
    textSecondary = 0xFFCFC2A6.toInt(),
    textMuted = 0xFF8D8371.toInt(),
    textCaption = 0xFF6D6553.toInt(),
    accent = 0xFFEEC981.toInt(),
)

internal val GoldNight = MaterialSpec(
    background = 0xFF000000.toInt(),
    vignette = 0x1F68420E,
    panel = 0xFF0B0A06.toInt(),
    panelLift = 0xFF0F0D08.toInt(),
    panelSunk = 0xFF040403.toInt(),
    divider = 0x17D6AA54,
    // The gold deepens instead of greying out: it keeps most of its brightness.
    heroMetal = intArrayOf(
        0xFFF7DD96.toInt(), 0xFFD3A04E.toInt(), 0xFF7D5717.toInt(),
        0xFFE3C074.toInt(), 0xFF956C22.toInt(),
    ),
    controlMetal = intArrayOf(0xFFC9A45E.toInt(), 0xFF7D5C22.toInt()),
    onControl = 0xFF1A1405.toInt(),
    hairline = intArrayOf(0xFFD9AE5C.toInt(), 0xFF5D4315.toInt(), 0xFFA67F36.toInt()),
    glow = 0x21CE963C,
    glowRadiusDp = 30f,
    textPrimary = 0xFFE2D6BD.toInt(),
    textSecondary = 0xFF9B8F74.toInt(),
    textMuted = 0xFF5F5847.toInt(),
    textCaption = 0xFF463F2F.toInt(),
    accent = 0xFFD9B264.toInt(),
)

// ---- Platinum Silver ----

internal val SilverDay = MaterialSpec(
    background = 0xFF04070C.toInt(),
    vignette = 0x425C98DE,
    panel = 0xFF1A2230.toInt(),
    panelLift = 0xFF232D3D.toInt(),
    panelSunk = 0xFF0D141D.toInt(),
    divider = 0x29C6DEF8,
    heroMetal = intArrayOf(
        0xFFFFFFFF.toInt(), 0xFFEAF3FD.toInt(), 0xFF93A9C0.toInt(),
        0xFFFFFFFF.toInt(), 0xFFBACFE4.toInt(),
    ),
    controlMetal = intArrayOf(0xFFF8FCFF.toInt(), 0xFFB8CDE4.toInt()),
    onControl = 0xFF0A1017.toInt(),
    hairline = intArrayOf(0xFFFFFFFF.toInt(), 0xFF7C8DA0.toInt(), 0xFFDCEAF8.toInt()),
    glow = 0x428CC4FA,
    glowRadiusDp = 44f,
    textPrimary = 0xFFF8FBFF.toInt(),
    textSecondary = 0xFFCAD8E8.toInt(),
    textMuted = 0xFF8798AB.toInt(),
    textCaption = 0xFF66788D.toInt(),
    accent = 0xFFEAF3FF.toInt(),
)

internal val SilverNight = MaterialSpec(
    background = 0xFF000000.toInt(),
    vignette = 0x233E6EB0,
    panel = 0xFF0A0F16.toInt(),
    panelLift = 0xFF0E141D.toInt(),
    panelSunk = 0xFF04070C.toInt(),
    divider = 0x1CAAC8EB,
    heroMetal = intArrayOf(
        0xFFF2F9FF.toInt(), 0xFFC2D6EA.toInt(), 0xFF5F748C.toInt(),
        0xFFE8F2FD.toInt(), 0xFF7F95AD.toInt(),
    ),
    controlMetal = intArrayOf(0xFFC2D5E9.toInt(), 0xFF677D95.toInt()),
    onControl = 0xFF0A1017.toInt(),
    hairline = intArrayOf(0xFFD5E6F8.toInt(), 0xFF4C5C70.toInt(), 0xFF93A9C2.toInt()),
    glow = 0x1F70A0D6,
    glowRadiusDp = 30f,
    textPrimary = 0xFFDCE7F3.toInt(),
    textSecondary = 0xFF8FA2B8.toInt(),
    textMuted = 0xFF5B6C80.toInt(),
    textCaption = 0xFF3F4C5C.toInt(),
    accent = 0xFFC3D7EE.toInt(),
)

// ---- Carbon Dark ----

internal val GraphiteDay = MaterialSpec(
    background = 0xFF000000.toInt(),
    vignette = 0x0AFFFFFF,
    panel = 0xFF0D0F11.toInt(),
    panelLift = 0xFF111416.toInt(),
    panelSunk = 0xFF040505.toInt(),
    divider = 0x0FB4BEC8,
    heroMetal = intArrayOf(
        0xFFD5DBE1.toInt(), 0xFF8D969E.toInt(), 0xFF41474D.toInt(),
        0xFFB4BCC4.toInt(), 0xFF5A6167.toInt(),
    ),
    // Dark gunmetal: a Carbon button or switch must never read platinum.
    controlMetal = intArrayOf(0xFF5C636A.toInt(), 0xFF2F3438.toInt()),
    onControl = 0xFFE4E9EE.toInt(),
    hairline = intArrayOf(0xFF6F767D.toInt(), 0xFF262B30.toInt(), 0xFF4A5158.toInt()),
    glow = 0x12B4C0CD,
    glowRadiusDp = 22f,
    textPrimary = 0xFFD3D8DD.toInt(),
    textSecondary = 0xFF8F979F.toInt(),
    textMuted = 0xFF5C6268.toInt(),
    textCaption = 0xFF454A50.toInt(),
    accent = 0xFF8B939B.toInt(),
)

internal val GraphiteNight = MaterialSpec(
    background = 0xFF000000.toInt(),
    vignette = 0x05FFFFFF,
    panel = 0xFF060708.toInt(),
    panelLift = 0xFF080A0B.toInt(),
    panelSunk = 0xFF010102.toInt(),
    divider = 0x0BA0AAB4,
    heroMetal = intArrayOf(
        0xFFB3BAC1.toInt(), 0xFF6E767E.toInt(), 0xFF2E3337.toInt(),
        0xFF98A1A9.toInt(), 0xFF3D4348.toInt(),
    ),
    controlMetal = intArrayOf(0xFF3F454B.toInt(), 0xFF22262A.toInt()),
    onControl = 0xFFD5DBE1.toInt(),
    hairline = intArrayOf(0xFF4E555C.toInt(), 0xFF171A1D.toInt(), 0xFF33383D.toInt()),
    glow = 0x09A0ACB9,
    glowRadiusDp = 16f,
    textPrimary = 0xFFB9C0C7.toInt(),
    textSecondary = 0xFF6F767D.toInt(),
    textMuted = 0xFF464B51.toInt(),
    textCaption = 0xFF313539.toInt(),
    accent = 0xFF6D757D.toInt(),
)
