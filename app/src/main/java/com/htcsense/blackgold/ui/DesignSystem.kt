package com.htcsense.blackgold.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.WidgetTheme
import com.htcsense.blackgold.design.MaterialSpec
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The Design System Pass primitives, in Compose.
 *
 * Shape and hierarchy live in these modifiers and are shared by every theme;
 * [MaterialSpec] supplies paint only. That is how the approved rule - "themes
 * differ in material, light and metal, never in layout" - is enforced by
 * construction instead of by discipline.
 *
 * Only the hero surface is allowed a hairline edge and a glow. That restriction
 * is the whole point: when every block carries the same gold outline, nothing on
 * the screen reads as more important than anything else.
 */
@Immutable
data class Material(
    val background: Color,
    val vignette: Color,
    val panel: Color,
    val panelLift: Color,
    val panelSunk: Color,
    val divider: Color,
    val heroMetal: Brush,
    val controlMetal: Brush,
    val onControl: Color,
    val hairline: Brush,
    val glow: Color,
    val glowRadius: Dp,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textCaption: Color,
    val accent: Color,
) {
    companion object {
        fun of(spec: MaterialSpec) = Material(
            background = Color(spec.background),
            vignette = Color(spec.vignette),
            panel = Color(spec.panel),
            panelLift = Color(spec.panelLift),
            panelSunk = Color(spec.panelSunk),
            divider = Color(spec.divider),
            heroMetal = Brush.verticalGradient(spec.heroMetal.map { Color(it) }),
            controlMetal = Brush.verticalGradient(spec.controlMetal.map { Color(it) }),
            onControl = Color(spec.onControl),
            hairline = Brush.verticalGradient(spec.hairline.map { Color(it) }),
            glow = Color(spec.glow),
            glowRadius = spec.glowRadiusDp.dp,
            textPrimary = Color(spec.textPrimary),
            textSecondary = Color(spec.textSecondary),
            textMuted = Color(spec.textMuted),
            textCaption = Color(spec.textCaption),
            accent = Color(spec.accent),
        )
    }
}

fun materialFor(theme: WidgetTheme, night: Boolean): Material =
    Material.of(MaterialSpec.of(theme, night))

/**
 * Five ranks, one screen. The gap between hero and caption is wide on purpose:
 * the previous Home gave a section label and its value nearly the same weight.
 */
object Ds {
    val hero = TextStyle(
        fontSize = 64.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.5).sp,
        lineHeight = 60.sp,
    )
    val title = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
    )
    val value = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val secondary = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
    )
    val caption = TextStyle(
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.6.sp,
    )
    /** The wordmark: tracked caps in the theme's own metal. */
    val wordmark = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 3.4.sp,
    )

    val radiusHero = RoundedCornerShape(22.dp)
    val radiusPrimary = RoundedCornerShape(22.dp)
    val radiusSecondary = RoundedCornerShape(18.dp)
    val radiusTile = RoundedCornerShape(16.dp)
    val radiusSunk = RoundedCornerShape(14.dp)
}

/**
 * The only surface allowed a metal edge and a glow. One per screen.
 *
 * The coloured shadow is the light the theme casts: strong and warm for Luxury,
 * medium and cool for Platinum, barely there for Carbon. It is a shadow, not a
 * scrim over the content, so night cannot be faked by dimming the whole screen.
 */
fun Modifier.dsHero(m: Material, shape: Shape = Ds.radiusHero): Modifier = this
    .shadow(m.glowRadius, shape, clip = false, ambientColor = m.glow, spotColor = m.glow)
    .background(Brush.verticalGradient(listOf(m.panelLift, m.panel)), shape)
    .border(BorderStroke(1.dp, m.hairline), shape)

/** Elevated matte panel: shadow and a lit top edge, no outline. */
fun Modifier.dsPrimary(
    m: Material,
    shape: Shape = Ds.radiusPrimary,
): Modifier = this
    .shadow(
        12.dp, shape, clip = false,
        ambientColor = Color.Black.copy(alpha = 0.55f),
        spotColor = Color.Black.copy(alpha = 0.75f),
    )
    .background(Brush.verticalGradient(listOf(m.panelLift, m.panel)), shape)
    .drawBehind {
        drawLine(
            color = Color.White.copy(alpha = 0.06f),
            start = Offset(size.width * 0.06f, 0.5f),
            end = Offset(size.width * 0.94f, 0.5f),
            strokeWidth = 1f,
        )
    }

/** Flat matte panel: separated from its neighbour by lightness, not by a stroke. */
fun Modifier.dsSecondary(m: Material, shape: Shape = Ds.radiusSecondary): Modifier =
    this.background(m.panel, shape)

/** The lowest layer: insets, strips and rows that sit inside a panel. */
fun Modifier.dsSunk(m: Material, shape: Shape = Ds.radiusSunk): Modifier =
    this.background(m.panelSunk, shape)

/** Buttons, switches and chips. Deliberately dimmer than the hero metal. */
fun Modifier.dsControl(m: Material, shape: Shape = Ds.radiusTile): Modifier =
    this.background(m.controlMetal, shape)

/**
 * The theme's own toggle.
 *
 * Material3's Switch was left tinted by `colorScheme.primary`, which is the
 * bright accent: on Carbon that made every switch look platinum, the exact
 * failure the review called out. The track here uses the control metal, so a
 * Carbon switch is dark gunmetal with a light knob, and only Luxury and
 * Platinum get a bright one.
 */
@Composable
fun DsSwitch(
    m: Material,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val track = if (checked) m.controlMetal else Brush.verticalGradient(listOf(m.panelSunk, m.panelSunk))
    val thumb = if (checked) m.onControl else m.textMuted
    Box(
        modifier = modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(CircleShape)
            .background(track)
            .border(1.dp, if (checked) Color.Transparent else m.divider, CircleShape)
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
    ) {
        Box(
            modifier = Modifier
                .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(3.dp)
                .size(20.dp)
                .shadow(2.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(thumb),
        )
    }
}

/**
 * The screen field: a deep base with one wide, off-centre light from the top.
 *
 * This is the layer that makes a theme read as lit rather than as coloured
 * rectangles. Its colour carries the theme's temperature - warm for Luxury, cool
 * for Platinum, barely there for Carbon - and at night it shrinks and dims on
 * its own, independently of every other token.
 */
fun Modifier.dsScreen(m: Material): Modifier = this
    .background(m.background)
    .drawBehind {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(m.vignette, Color.Transparent),
                center = Offset(size.width / 2f, size.height * 0.04f),
                radius = size.width * 1.5f,
            ),
        )
    }

/**
 * Draws the content smaller while laying it out at its real size. *
 * Needed for the Home clock preview. Shrinking the box instead clips it: the
 * preview is a faithful picture of the widget, and the widget sizes its digits
 * in fixed sp, so a narrower box keeps the same text in less room. Here the
 * child is measured exactly as it would be on the home screen and only the
 * drawing is scaled, so digits, seam, frame and weather strip survive intact
 * while the column gets the freed height back.
 *
 * Presentation only - nothing here reaches the widget or its resources.
 */
fun Modifier.dsPresentationScale(scale: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val width = (placeable.width * scale).roundToInt()
    val height = (placeable.height * scale).roundToInt()
    layout(width, height) {
        placeable.placeWithLayer(0, 0) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = scale
            scaleY = scale
        }
    }
}

/**
 * A text input in the system's lowest layer.
 *
 * Material3's `OutlinedTextField` draws its own frame in `colorScheme.primary`
 * and its own label float — the one control that still looked like a different
 * app inside the themed editor. This is the field the accepted city search
 * already uses: a sunk box, the theme's text colour, the accent caret.
 */
@Composable
fun DsTextField(
    m: Material,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .dsSunk(m)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = TextStyle(fontSize = 16.sp, color = m.textPrimary),
            cursorBrush = SolidColor(m.accent),
            decorationBox = { field ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = TextStyle(fontSize = 16.sp, color = m.textMuted),
                    )
                }
                field()
            },
        )
    }
}

/**
 * A quiet action: words in the theme's colour, no container.
 *
 * The system's `TextButton` brings its own ripple bounds and tint, which is how
 * "Cancel" and "Delete" ended up the only unthemed controls in the alarm editor.
 * This is the same shape the Home links already use.
 */
@Composable
fun DsTextButton(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = label,
        style = Ds.value,
        color = color,
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
    )
}

/**
 * Screen header for the secondary screens: back, title, settings gear.
 *
 * The gear is not decoration. Widget taps land on these screens directly, so
 * without it the only way back to Settings would be through the widget again.
 * On Settings itself there is nothing to open, so passing null leaves the slot
 * empty rather than keeping a control that does nothing.
 */
@Composable
fun DsTopBar(
    m: Material,
    title: String,
    onBack: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .dsSunk(m)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Text("‹", color = m.accent, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(
            text = title.uppercase(Locale.getDefault()),
            style = Ds.title.copy(letterSpacing = 2.4.sp, fontWeight = FontWeight.Bold),
            color = m.textPrimary,
            modifier = Modifier.weight(1f).padding(start = 12.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onOpenSettings != null) {
            Icon(
                painter = painterResource(id = R.drawable.ic_gear),
                contentDescription = stringResource(R.string.action_settings),
                tint = m.accent,
                modifier = Modifier.size(30.dp).clickable(onClick = onOpenSettings),
            )
        } else {
            Spacer(Modifier.size(30.dp))
        }
    }
}
