package com.example.smartclick.app.features.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.res.stringResource
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens

@Composable
fun DebugAdsTestRow(onNavigate: (String) -> Unit) {
    if (!SHOW_ADS_TEST_ROW) return
    val colors = SmartClickThemeTokens.colors
    HorizontalDivider(color = colors.bord, modifier = Modifier.padding(start = 64.dp))
    SettingsRowItem(
        icon = rememberVectorPainter(Icons.Rounded.Settings),
        label = stringResource(R.string.ads_test_debug_title),
        sub = "Kiểm thử App Open & Interstitial (Debug)",
        onClick = { onNavigate("ads_test") }
    )
}

@Composable
fun DebugAdsTestNavGraph(onBack: () -> Unit) {
    AdsTestScreen(onBack = onBack)
}

// Set to true to show the Ads Debug row in Settings (debug builds only)
private const val SHOW_ADS_TEST_ROW = false
