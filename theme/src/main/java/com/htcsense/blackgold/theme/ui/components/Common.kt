package com.htcsense.blackgold.theme.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.theme.ui.AmoledBlack
import com.htcsense.blackgold.theme.ui.Danger
import com.htcsense.blackgold.theme.ui.Gold
import com.htcsense.blackgold.theme.ui.GoldDim
import com.htcsense.blackgold.theme.ui.SurfaceLevel2
import com.htcsense.blackgold.theme.ui.TextMuted
import com.htcsense.blackgold.theme.ui.TextPrimary

/**
 * Tracked-out section label, the one typographic echo of the frozen widget.
 *
 * `labelSmall` carries the letter spacing; if a future edit moves the weight or
 * the size, it belongs here and nowhere else.
 */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = GoldDim,
        modifier = modifier,
    )
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier,
    )
}

/**
 * A panel with the gold hairline the product uses everywhere.
 *
 * One card style for the whole app: the wallpaper thumbnails, the icon status
 * and the preset cards are all the same object, which is what keeps eight
 * different screens looking like one.
 */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    accent: Color = Gold,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceLevel2)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(16.dp),
    ) {
        Box(
            Modifier
                .width(26.dp)
                .height(2.dp)
                .background(accent),
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/**
 * Result banner for "applied" / "could not apply".
 *
 * Errors are named, not generic: the three failure reasons in [ApplyResult]
 * have three different fixes, and "something went wrong" tells the user none of
 * them.
 */
@Composable
fun StatusBanner(
    text: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = if (isError) Danger else Gold
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(accent),
        )
        Spacer(Modifier.width(12.dp))
        Text(text, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
    }
}

/** A small pill used for roles and status words. */
@Composable
fun Tag(
    text: String,
    accent: Color = Gold,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = accent,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    )
}

/**
 * One numbered instruction: a gold disc, a bold title and the body beneath.
 *
 * Shared by the icon-pack how-to and the apply-theme guide so both read as the
 * same sequence instead of two hand-built copies.
 */
@Composable
fun NumberedStep(
    number: Int,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Gold),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                color = AmoledBlack,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }
    }
}

/** Horizontal label/value row, used by the About and status screens. */
@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = TextMuted, fontSize = 13.sp)
        Spacer(Modifier.width(16.dp))
        Text(
            value,
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}