package com.example.smartclick.app.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import com.example.smartclick.app.ads.findActivity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdsTestScreen(
    onBack: () -> Unit,
    viewModel: AdsTestViewModel = hiltViewModel()
) {
    val colors = SmartClickThemeTokens.colors
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val activity = context.findActivity()
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ads_test_screen_title), color = colors.tx1, fontSize = 16.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.tx1)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surf)
            )
        },
        containerColor = colors.bg
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Status Card
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.surf),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.bord, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.ads_test_current_status), fontWeight = FontWeight.Bold, color = colors.tx1, fontSize = 15.sp)
                    HorizontalDivider(color = colors.bord)
                    StatusRow(stringResource(R.string.ads_test_is_premium), uiState.isPremium.toString(), if (uiState.isPremium) colors.green else colors.tx2)
                    StatusRow(stringResource(R.string.ads_test_app_open_ready), if (uiState.appOpenReady) stringResource(R.string.ads_test_status_loaded) else stringResource(R.string.ads_test_status_none), if (uiState.appOpenReady) colors.green else colors.tx3)
                    StatusRow(stringResource(R.string.ads_test_interstitial_ready), if (uiState.interstitialReady) stringResource(R.string.ads_test_status_loaded) else stringResource(R.string.ads_test_status_none), if (uiState.interstitialReady) colors.green else colors.tx3)
                    StatusRow(stringResource(R.string.ads_test_voice_count), "${uiState.voiceCount}/5 (Pending: ${uiState.voicePendingAd})", colors.tx2)
                    StatusRow(stringResource(R.string.ads_test_last_paired), uiState.lastPairedAt.toString(), colors.tx2)
                    StatusRow(stringResource(R.string.ads_test_last_scanning), uiState.lastScanningAppOpenDate.ifEmpty { stringResource(R.string.ads_test_not_available) }, colors.tx2)
                    StatusRow(stringResource(R.string.ads_test_last_exit), uiState.lastExitAt.toString(), colors.tx2)
                }
            }

            // Skip Limits Toggle
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.surf),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.bord, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.ads_test_skip_limits), fontWeight = FontWeight.Bold, color = colors.tx1, fontSize = 14.sp)
                        Text(stringResource(R.string.ads_test_skip_desc), color = colors.tx2, fontSize = 11.sp)
                    }
                    Switch(
                        checked = uiState.skipLimits,
                        onCheckedChange = { viewModel.toggleSkipLimits(it) }
                    )
                }
            }

            // Last Action Result
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.surfEl),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.bord, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.ads_test_result_title), fontWeight = FontWeight.SemiBold, color = colors.tx1, fontSize = 12.sp)
                    Text(uiState.lastActionResult, color = colors.tx2, fontSize = 13.sp)
                }
            }

            // Action Buttons
            Text(stringResource(R.string.ads_test_actions_title), fontWeight = FontWeight.Bold, color = colors.tx1, fontSize = 15.sp)

            Button(
                onClick = { activity?.let { viewModel.testAppOpenScanningFound(it) } },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
            ) {
                Text(stringResource(R.string.ads_test_btn_scanning_found), color = Color.White)
            }

            Button(
                onClick = { viewModel.testAppOpenScanningNotFound() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surfEl, contentColor = colors.tx1)
            ) {
                Text(stringResource(R.string.ads_test_btn_scanning_not_found))
            }

            Button(
                onClick = { activity?.let { viewModel.testInterstitialCastStop(it) } },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
            ) {
                Text(stringResource(R.string.ads_test_btn_cast_stop))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.recordVoiceSession() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.surfEl, contentColor = colors.tx1)
                ) {
                    Text(stringResource(R.string.ads_test_btn_voice_session), fontSize = 12.sp)
                }
                Button(
                    onClick = { activity?.let { viewModel.testInterstitialVoiceResult(it) } },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
                ) {
                    Text(stringResource(R.string.ads_test_btn_voice_result), fontSize = 12.sp)
                }
            }

            Button(
                onClick = { activity?.let { viewModel.testInterstitialDisconnect(it) } },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
            ) {
                Text(stringResource(R.string.ads_test_btn_disconnect))
            }

            Button(
                onClick = { activity?.let { viewModel.testAppOpenColdStart(it) } },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
            ) {
                Text(stringResource(R.string.ads_test_btn_cold_start))
            }

            Button(
                onClick = { viewModel.reloadAds(context) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surfEl, contentColor = colors.tx1)
            ) {
                Text(stringResource(R.string.ads_test_btn_reload_ads))
            }

            Button(
                onClick = { viewModel.simulateExit15s() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surfEl, contentColor = colors.tx1)
            ) {
                Text(stringResource(R.string.ads_test_btn_sim_exit_15s))
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Reset Button
            Button(
                onClick = { viewModel.resetAdsState() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.8f))
            ) {
                Text(stringResource(R.string.ads_test_btn_reset), color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun StatusRow(label: String, value: String, valueColor: Color) {
    val colors = SmartClickThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = colors.tx2, fontSize = 13.sp)
        Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
