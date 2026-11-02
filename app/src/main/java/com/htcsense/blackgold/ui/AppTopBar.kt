package com.htcsense.blackgold.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The header shared by the in-app screens the widget opens (details, calendar,
 * alarm). It carries a back affordance and, crucially, a settings gear — the
 * entry point the widget lost once every tap started deep-linking into a screen
 * instead of the app home.
 */
@Composable
fun AppTopBar(
    title: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("‹", color = c.accent, fontSize = 24.sp)
            }
            Spacer(Modifier.width(4.dp))
            Text(
                title,
                color = c.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
            )
        }
        Text(
            "⚙",
            modifier = Modifier
                .clickable(onClick = onOpenSettings)
                .padding(8.dp),
            color = c.accent,
            fontSize = 22.sp,
        )
    }
}
