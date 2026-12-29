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
import com.example.smartclick.app.ads.AdUnitIds
import com.example.smartclick.app.ads.NativeAdCard
import com.example.smartclick.app.features.channels.YourTvAppsSection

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
    var adbTarget by remember { mutableStateOf("") }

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
            Card(colors = CardDefaults.cardColors(containerColor = colors.surf), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.adb_test_target_title), fontWeight = FontWeight.Bold, color = colors.tx1)
                    OutlinedTextField(value = adbTarget, onValueChange = { adbTarget = it }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.adb_test_target_hint)) }, singleLine = true)
                    Button(onClick = { viewModel.testAdbTarget(adbTarget) }, enabled = adbTarget.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.adb_test_target_run)) }
                    Text(uiState.adbTestResult.ifBlank { stringResource(R.string.adb_test_target_idle) }, color = colors.tx2)
                }
            }
            if (viewModel.fakeScreenshotEnabled) {
                var blackScreenshot by remember { mutableStateOf(viewModel.fakeScreenshotBlack) }
                Card(colors = CardDefaults.cardColors(containerColor = colors.surf), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.fake_tv_debug_title), fontWeight = FontWeight.Bold, color = colors.tx1)
                        Text(if (uiState.fakeTvConnected) stringResource(R.string.fake_tv_debug_connected) else stringResource(R.string.fake_tv_debug_disconnected), color = colors.tx2)
                        Button(
                            onClick = { if (uiState.fakeTvConnected) viewModel.disconnectFakeTv() else viewModel.connectFakeTv() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(if (uiState.fakeTvConnected) R.string.fake_tv_debug_disconnect else R.string.fake_tv_debug_connect))
                        }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = colors.surf), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Use black fake screenshot", color = colors.tx1, modifier = Modifier.weight(1f))
                        Switch(checked = blackScreenshot, onCheckedChange = {
                            blackScreenshot = it
                            viewModel.setFakeScreenshotBlack(it)
                        })
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = colors.surf), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Simulate fake TV cast failure", color = colors.tx1, modifier = Modifier.weight(1f))
                        var failCasts by remember { mutableStateOf(viewModel.fakeTvFailCasts) }
                        Switch(checked = failCasts, onCheckedChange = {
                            failCasts = it
                            viewModel.fakeTvFailCasts = it
                        })
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = colors.surf), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Short fake videos (5 s)", color = colors.tx1, modifier = Modifier.weight(1f))
                        val flag = com.example.smartclick.app.tvconnection.FakeTvDebugFlags.videoDurationMs
                        var shortVideos by remember { mutableStateOf(flag.get() == 5_000L) }
                        Switch(checked = shortVideos, onCheckedChange = {
                            shortVideos = it
                            flag.set(if (it) 5_000L else 0L)
                        })
                    }
                }
            }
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
                    StatusRow(stringResource(R.string.ads_test_native_apps_ready), if (uiState.nativeAppsReady) stringResource(R.string.ads_test_status_loaded) else stringResource(R.string.ads_test_status_none), if (uiState.nativeAppsReady) colors.green else colors.tx3)
                    StatusRow(stringResource(R.string.ads_test_native_cast_ready), if (uiState.nativeCastReady) stringResource(R.string.ads_test_status_loaded) else stringResource(R.string.ads_test_status_none), if (uiState.nativeCastReady) colors.green else colors.tx3)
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
                onClick = { viewModel.reloadNativeAds(context) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surfEl, contentColor = colors.tx1)
            ) {
                Text(stringResource(R.string.ads_test_btn_reload_native))
            }

            // Native Preview Card
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.surf),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.bord, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.ads_test_native_preview_section), fontWeight = FontWeight.Bold, color = colors.tx1, fontSize = 15.sp)
                    HorizontalDivider(color = colors.bord)

                    // Channels Preview subsection
                    Text(stringResource(R.string.ads_test_channels_preview_title), fontWeight = FontWeight.SemiBold, color = colors.tx1, fontSize = 13.sp)
                    Text(stringResource(R.string.ads_test_app_count_label), color = colors.tx2, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 3, 6, 9, 10, 20).forEach { count ->
                            val selected = uiState.previewAppCount == count
                            Button(
                                onClick = { viewModel.setPreviewAppCount(count) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (selected) colors.acc else colors.surfEl)
                            ) {
                                Text("$count", color = if (selected) Color.White else colors.tx1, fontSize = 11.sp)
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .background(colors.bg, RoundedCornerShape(12.dp))
                            .border(1.dp, colors.bord, RoundedCornerShape(12.dp))
                            .verticalScroll(rememberScrollState())
                    ) {
                        YourTvAppsSection(
                            appsState = viewModel.getPreviewAppsState(),
                            isPremium = uiState.isPremium,
                            lastPairedAt = uiState.lastPairedAt,
                            onLaunchApp = {},
                            onRetry = {}
                        )
                    }

                    HorizontalDivider(color = colors.bord)

                    // Cast Preview subsection
                    Text(stringResource(R.string.ads_test_cast_preview_title), fontWeight = FontWeight.SemiBold, color = colors.tx1, fontSize = 13.sp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .background(colors.bg, RoundedCornerShape(12.dp))
                            .border(1.dp, colors.bord, RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(stringResource(R.string.ads_test_cast_preview_desc), color = colors.tx2, fontSize = 11.sp)
                            NativeAdCard(
                                unitId = AdUnitIds.NATIVE_CAST,
                                isPremium = uiState.isPremium,
                                lastPairedAt = uiState.lastPairedAt
                            )
                        }
                    }
                }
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
