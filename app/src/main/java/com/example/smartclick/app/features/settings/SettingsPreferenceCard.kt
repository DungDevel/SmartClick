package com.example.smartclick.app.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens

@Composable
internal fun SettingsPreferenceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = SmartClickThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surf, RoundedCornerShape(16.dp))
            .border(1.dp, colors.bord, RoundedCornerShape(16.dp))
            .padding(16.dp),
        content = content
    )
}
