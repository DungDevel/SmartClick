package com.example.smartclick.app.features.channels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.smartclick.R
import com.example.smartclick.app.ads.AdBanner
import com.example.smartclick.app.ads.NativeAdCard
import com.example.smartclick.app.core.ui.components.ProBadge
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import com.example.smartclick.app.domain.usecase.ErrorReason
import com.example.smartclick.app.domain.usecase.InstalledChannelsState
import kotlinx.coroutines.delay

fun shouldShowNativeAfterRow(rowIndex: Int, totalRows: Int, appCount: Int): Boolean {
    val rowNum = rowIndex + 1
    val isMultipleOf3 = rowNum % 3 == 0 && rowNum / 3 <= 3
    val isLastRow = rowIndex == totalRows - 1
    val showExtraCard = appCount > 0 && appCount < 9
    return isMultipleOf3 || (isLastRow && showExtraCard)
}

@Composable
fun ChannelsScreen(
    onNavigateToDevices: () -> Unit = {},
    viewModel: ChannelsViewModel = hiltViewModel()
) {
    val colors = SmartClickThemeTokens.colors
    val uiState by viewModel.uiState.collectAsState()
    val isPremium by viewModel.isPremium.collectAsState()
    val lastPairedAt by viewModel.lastPairedAt.collectAsState()
    val scrollState = rememberScrollState()
    var clockTrigger by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lastPairedAt) {
        val diff = System.currentTimeMillis() - lastPairedAt
        if (diff >= 0 && diff < 60_000L) {
            delay(60_000L - diff)
            clockTrigger = System.currentTimeMillis()
        }
    }
    val shouldSuppressAds = remember(lastPairedAt, clockTrigger) {
        com.example.smartclick.app.ads.AdGuard.shouldSuppress(lastPairedAt)
    }

    Column(Modifier.fillMaxSize().background(colors.bg)) {
        Column(
            Modifier.fillMaxWidth().background(colors.surf).statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.tab_apps), color = colors.tx1, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                if (isPremium) {
                    Spacer(Modifier.width(8.dp))
                    ProBadge()
                }
            }
            Text(stringResource(R.string.apps_desc), color = colors.tx2, fontSize = 12.sp)
        }
        HorizontalDivider(color = colors.bord)

        if (!uiState.isConnected) {
            NoConnectedTvContent(onConnect = onNavigateToDevices, modifier = Modifier.weight(1f))
        } else {
            Column(Modifier.weight(1f).verticalScroll(scrollState).padding(bottom = 8.dp)) {
                when (val apps = uiState.appsState) {
                    InstalledChannelsState.Loading -> Text(
                        stringResource(R.string.channels_apps_loading),
                        color = colors.tx2,
                        modifier = Modifier.padding(16.dp)
                    )
                    is InstalledChannelsState.Success -> {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                            Text(stringResource(R.string.your_tv_apps), color = colors.tx1, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(Modifier.height(14.dp))
                            val rows = apps.apps.chunked(3)
                            rows.forEachIndexed { rowIndex, rowApps ->
                                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    rowApps.forEach { app ->
                                        Column(
                                            Modifier.weight(1f).shadow(6.dp, RoundedCornerShape(18.dp))
                                                .background(colors.surf, RoundedCornerShape(18.dp))
                                                .border(1.dp, colors.bord, RoundedCornerShape(18.dp))
                                                .clickable { viewModel.launchApp(app.appId) }
                                                .padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                                                    .background(colors.surfEl),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(app.appName.take(2).uppercase(), color = colors.tx1, fontWeight = FontWeight.Bold)
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            Text(app.appName, color = colors.tx1, fontSize = 12.sp, textAlign = TextAlign.Center)
                                        }
                                    }
                                    repeat(3 - rowApps.size) { Spacer(Modifier.weight(1f)) }
                                }
                                if (shouldShowNativeAfterRow(rowIndex, rows.size, apps.apps.size)) {
                                    NativeAdCard(
                                        unitId = com.example.smartclick.app.ads.AdUnitIds.NATIVE_APPS,
                                        isPremium = isPremium,
                                        isCasting = false,
                                        lastPairedAt = lastPairedAt
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                            uiState.launchSucceeded?.let { succeeded ->
                                Text(
                                    stringResource(if (succeeded) R.string.channels_app_launch_success else R.string.channels_app_launch_failed),
                                    color = colors.tx2
                                )
                            }
                        }
                    }
                    InstalledChannelsState.Empty -> AppsMessage(R.string.channels_apps_empty)
                    InstalledChannelsState.NoActiveDevice -> NoConnectedTvContent(onConnect = onNavigateToDevices)
                    InstalledChannelsState.NotSupported -> AppsMessage(R.string.apps_not_supported)
                    is InstalledChannelsState.Error -> Column(Modifier.padding(16.dp)) {
                        val message = when (apps.reason) {
                            ErrorReason.LOST_CONNECTION -> R.string.channels_apps_error_connection
                            ErrorReason.TIMEOUT -> R.string.channels_apps_error_timeout
                            ErrorReason.PARSE -> R.string.channels_apps_error_parse
                            ErrorReason.UNKNOWN -> R.string.channels_apps_error_unknown
                        }
                        Text(stringResource(message), color = colors.tx2)
                        Button(onClick = viewModel::retryApps) {
                            Text(stringResource(R.string.channels_apps_retry))
                        }
                    }
                }
            }
        }
        if (!isPremium && !shouldSuppressAds &&
            (!uiState.isConnected || uiState.appsState !is InstalledChannelsState.Loading)
        ) {
            AdBanner()
            // MainApp leaves 6dp above the tab surface; this makes the visible gap 8dp.
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun YourTvAppsSection(
    appsState: InstalledChannelsState,
    isPremium: Boolean,
    lastPairedAt: Long,
    launchSucceeded: Boolean? = null,
    onLaunchApp: (String) -> Unit,
    onRetry: () -> Unit
) {
    val colors = SmartClickThemeTokens.colors
    Column(Modifier.padding(16.dp)) {
        Text(stringResource(R.string.your_tv_apps), color = colors.tx1, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        when (appsState) {
            InstalledChannelsState.Loading -> AppsMessage(R.string.channels_apps_loading)
            is InstalledChannelsState.Success -> {
                val rows = appsState.apps.chunked(3)
                rows.forEachIndexed { rowIndex, rowApps ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowApps.forEach { app ->
                            Text(
                                text = app.appName,
                                color = colors.tx1,
                                modifier = Modifier.weight(1f).clickable { onLaunchApp(app.packageName ?: app.appId) }.padding(12.dp)
                            )
                        }
                        repeat(3 - rowApps.size) { Spacer(Modifier.weight(1f)) }
                    }
                    if (shouldShowNativeAfterRow(rowIndex, rows.size, appsState.apps.size)) {
                        NativeAdCard(
                            unitId = com.example.smartclick.app.ads.AdUnitIds.NATIVE_APPS,
                            isPremium = isPremium,
                            isCasting = false,
                            lastPairedAt = lastPairedAt
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
            InstalledChannelsState.Empty -> AppsMessage(R.string.channels_apps_empty)
            InstalledChannelsState.NoActiveDevice -> NoConnectedTvContent(onConnect = onRetry)
            InstalledChannelsState.NotSupported -> AppsMessage(R.string.apps_not_supported)
            is InstalledChannelsState.Error -> AppsMessage(R.string.channels_apps_error_unknown)
        }
        launchSucceeded?.let {
            Text(stringResource(if (it) R.string.channels_app_launch_success else R.string.channels_app_launch_failed), color = colors.tx2)
        }
    }
}

@Composable
private fun AppsMessage(messageRes: Int) {
    val colors = SmartClickThemeTokens.colors
    Text(stringResource(messageRes), color = colors.tx2, modifier = Modifier.padding(16.dp))
}

@Composable
private fun NoConnectedTvContent(onConnect: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SmartClickThemeTokens.colors
    val connectLabel = stringResource(R.string.apps_connect_tv)
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(R.drawable.smart_tv),
            contentDescription = stringResource(R.string.apps_tv_icon_description),
            modifier = Modifier.size(70.dp)
        )
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.apps_no_tv_title), color = colors.tx1, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.apps_no_tv_description), color = colors.tx2, fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onConnect,
            colors = ButtonDefaults.buttonColors(containerColor = colors.acc),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).semantics { contentDescription = connectLabel }
        ) {
            Text(connectLabel, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
