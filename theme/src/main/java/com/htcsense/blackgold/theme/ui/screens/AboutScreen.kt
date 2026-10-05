package com.htcsense.blackgold.theme.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htcsense.blackgold.theme.R
import com.htcsense.blackgold.theme.catalog.ICON_GLYPHS
import com.htcsense.blackgold.theme.catalog.PRESETS
import com.htcsense.blackgold.theme.catalog.WALLPAPERS
import com.htcsense.blackgold.theme.ui.AmoledBlack
import com.htcsense.blackgold.theme.ui.Gold
import com.htcsense.blackgold.theme.ui.GoldDim
import com.htcsense.blackgold.theme.ui.GoldLight
import com.htcsense.blackgold.theme.ui.SurfaceLevel2
import com.htcsense.blackgold.theme.ui.TextMuted
import com.htcsense.blackgold.theme.ui.TextPrimary
import com.htcsense.blackgold.theme.ui.ThemeAppState
import com.htcsense.blackgold.theme.ui.LocaleSupport
import com.htcsense.blackgold.theme.ui.components.InfoRow
import com.htcsense.blackgold.theme.ui.components.Panel
import com.htcsense.blackgold.theme.ui.components.SectionLabel

/**
 * What this app is, what it contains, and what it will not do.
 *
 * The limitations are listed because they are real and the user will hit them:
 * the wallpapers have never been on a screen, the icon pack needs a launcher the
 * stock HyperOS does not provide, and the widget is a separate frozen app. An
 * About screen that only lists the good parts is marketing, and this product has
 * already been burned once by a screen implying something worked.
 */
@Composable
fun AboutScreen(
    state: ThemeAppState,
    onLanguageChanged: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
    ) {
        Text(
            text = stringResource(R.string.about_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.about_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )

        Spacer(Modifier.height(18.dp))
        Panel {
            InfoRow(stringResource(R.string.about_row_wallpapers), WALLPAPERS.size.toString())
            InfoRow(stringResource(R.string.about_row_icons), ICON_GLYPHS.size.toString())
            InfoRow(stringResource(R.string.about_row_presets), PRESETS.size.toString())
            InfoRow(
                stringResource(R.string.about_row_selected),
                state.selectedKey ?: stringResource(R.string.confirm_unknown),
            )
            InfoRow(
                stringResource(R.string.about_row_applied),
                state.appliedKey ?: stringResource(R.string.confirm_unknown),
            )
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel(stringResource(R.string.about_language))
        Spacer(Modifier.height(8.dp))
        LanguagePicker(
            current = state.language,
            onSelect = onLanguageChanged,
        )

        Spacer(Modifier.height(22.dp))
        SectionLabel(stringResource(R.string.about_limits))
        Spacer(Modifier.height(8.dp))
        LimitRow(R.string.about_limit_wallpaper)
        LimitRow(R.string.about_limit_icons)
        LimitRow(R.string.about_limit_widget)
        LimitRow(R.string.about_limit_fallback)

        Spacer(Modifier.height(22.dp))
        Panel(accent = GoldDim) {
            Text(
                text = stringResource(R.string.about_frozen_title),
                color = GoldLight,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.about_frozen_body),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }
    }
}

/**
 * RU / EN / system.
 *
 * "System" is the first option and the default, because a user who never
 * touched the switch should get the phone's language rather than the build's.
 */
@Composable
private fun LanguagePicker(current: String, onSelect: (String) -> Unit) {
    val options = listOf(
        LocaleSupport.SYSTEM to R.string.lang_system,
        LocaleSupport.RUSSIAN to R.string.lang_ru,
        LocaleSupport.ENGLISH to R.string.lang_en,
    )
    Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        options.forEach { (tag, labelRes) ->
            val selected = current == tag
            Text(
                text = stringResource(labelRes),
                color = if (selected) AmoledBlack else GoldDim,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) Gold else SurfaceLevel2)
                    .border(1.dp, GoldDim, RoundedCornerShape(10.dp))
                    .clickable { onSelect(tag) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.about_language_body),
        style = MaterialTheme.typography.bodySmall,
        color = TextMuted,
    )
}

@Composable
private fun LimitRow(textRes: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Text(
            text = "—",
            color = Gold,
            fontSize = 13.sp,
            modifier = Modifier.width(18.dp),
        )
        Text(
            text = stringResource(textRes),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            modifier = Modifier.weight(1f),
        )
    }
}