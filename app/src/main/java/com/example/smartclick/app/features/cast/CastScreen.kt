package com.example.smartclick.app.features.cast
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.core.ui.components.NoActiveDeviceState
import com.example.smartclick.app.core.ui.components.ReconnectBanner

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.example.smartclick.R
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import com.example.smartclick.app.ads.InterstitialAdManager
import com.example.smartclick.app.ads.InterstitialPlacement
import com.example.smartclick.app.ads.findActivity

@Composable
fun CastScreen(
    onNavigateToDevices: () -> Unit = {},
    onNavigateToPremium: () -> Unit = {},

    viewModel: CastViewModel = hiltViewModel()
) {
    val colors = SmartClickThemeTokens.colors
    val scrollState = rememberScrollState()

    val uiState by viewModel.uiState.collectAsState()
    val connectionState by viewModel.connectionState.collectAsState()
    val isPremium by viewModel.isPremium.collectAsState()
    val lastPairedAt by viewModel.lastPairedAt.collectAsState()
    val context = LocalContext.current
    val showCastStopAd = {
        context.findActivity()?.let { activity ->
            InterstitialAdManager.showIfEligible(
                activity = activity,
                placement = InterstitialPlacement.CAST_STOP,
                isPremium = isPremium,
                lastPairedAt = lastPairedAt
            )
        }
        Unit
    }
    var errorAction by remember { mutableStateOf<CastErrorAction?>(null) }
    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(30)
    ) { uris -> if (uris.isNotEmpty()) viewModel.onMediaPickedList(uris) }

    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                viewModel.pausePlaylist()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopCasting()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            val message = when (event) {
                CastUiEvent.OpenPicker -> null
                CastUiEvent.PremiumRequired -> null
                CastUiEvent.NoActiveDevice -> null
                CastUiEvent.NotConnected -> context.getString(R.string.cast_not_connected)
                CastUiEvent.NoVisualCapability -> context.getString(R.string.cast_no_visual_capability)
                CastUiEvent.CapabilityMissing -> context.getString(R.string.cast_capability_missing)
                CastUiEvent.UnsupportedFormat -> context.getString(R.string.cast_unsupported_format)
                CastUiEvent.MediaUnavailable -> context.getString(R.string.cast_media_unavailable)
                CastUiEvent.PlaylistNotSupported -> context.getString(R.string.cast_playlist_not_supported)
                is CastUiEvent.CastFailed -> {
                    errorAction = event.presentation.action
                    context.getString(event.presentation.message.stringRes())
                }
            }
            when (event) {
                CastUiEvent.OpenPicker -> pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                CastUiEvent.PremiumRequired -> onNavigateToPremium()
                CastUiEvent.NoActiveDevice -> onNavigateToDevices()
                is CastUiEvent.CastFailed -> message?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() }
                else -> message?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() }
            }
        }
    }

    // Pulsing animation for the casting indicator
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surf)
                .statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.cast_title),
                color = colors.tx1,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                modifier = Modifier.padding(bottom = 2.dp)
            )
            Text(
                text = stringResource(R.string.cast_desc),
                color = colors.tx2,
                fontSize = 12.sp
            )
            Button(onClick = viewModel::requestMediaPicker) {
                Text(stringResource(R.string.cast_pick_media))
            }
            if (uiState.mediaItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = viewModel::startPlaylist,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
                    ) {
                        Text(
                            stringResource(
                                R.string.cast_slideshow_count,
                                uiState.selectedMediaIds.size.let { if (it > 0) it else uiState.mediaItems.size }
                            )
                        )
                    }
                    if (uiState.isCasting || uiState.playlist.status != com.example.smartclick.app.domain.model.PlaylistStatus.IDLE) {
                        Button(
                            onClick = {
                                viewModel.stopPlaylist()
                                showCastStopAd()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.red)
                        ) {
                            Text("⏹ " + stringResource(R.string.stop))
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = colors.bord)

        val isReconnecting = connectionState is TvConnectionState.Reconnecting
        val reconnectAttempt = (connectionState as? TvConnectionState.Reconnecting)?.attempt ?: 0

        ReconnectBanner(isVisible = isReconnecting, attempt = reconnectAttempt)

        if (uiState.activeTvName == null && !isReconnecting) {
            NoActiveDeviceState(onNavigateToDevices = onNavigateToDevices)
        } else {
            // Casting Banner & Playback Controls
            if (uiState.isCasting || uiState.requestState == CastRequestState.ERROR || uiState.playbackState != com.example.smartclick.app.domain.cast.CastPlaybackState.IDLE) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.acDim)
                        .border(1.dp, colors.acc.copy(alpha = 0.26f))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .scale(pulseScale)
                                .background(
                                    when (uiState.playbackState) {
                                        com.example.smartclick.app.domain.cast.CastPlaybackState.PLAYING -> colors.green
                                        com.example.smartclick.app.domain.cast.CastPlaybackState.PAUSED -> Color(0xFFFF9800)
                                        com.example.smartclick.app.domain.cast.CastPlaybackState.ERROR -> colors.red
                                        else -> colors.acc
                                    },
                                    CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.casting_to_tv, uiState.activeTvName ?: "TV") + " • " + stringResource(
                                when {
                                    uiState.playbackState == com.example.smartclick.app.domain.cast.CastPlaybackState.PLAYING -> R.string.cast_state_playing
                                    uiState.requestState == CastRequestState.PREPARING -> R.string.cast_state_preparing
                                    uiState.requestState == CastRequestState.SENT -> R.string.cast_state_sent
                                    uiState.requestState == CastRequestState.ERROR -> R.string.cast_state_error
                                    else -> R.string.cast_state_idle
                                }
                            ),
                            color = colors.tx1,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(R.string.stop),
                            color = colors.red,
                            fontSize = 12.sp,
                            modifier = Modifier.clickable {
                                viewModel.stopCasting()
                                showCastStopAd()
                            }
                        )
                    }

                    // Transport Controls Row
                    if (errorAction != null && errorAction != CastErrorAction.NONE) {
                        Button(onClick = {
                            when (errorAction) {
                                CastErrorAction.RETRY -> viewModel.startCasting()
                                CastErrorAction.REPAIR_DEVICE -> onNavigateToDevices()
                                CastErrorAction.CHOOSE_MEDIA -> viewModel.requestMediaPicker()
                                else -> Unit
                            }
                            errorAction = null
                        }) {
                            Text(stringResource(when (errorAction) {
                                CastErrorAction.RETRY -> R.string.cast_action_retry
                                CastErrorAction.REPAIR_DEVICE -> R.string.cast_action_repair
                                CastErrorAction.CHOOSE_MEDIA -> R.string.cast_action_choose
                                else -> R.string.cast_action_retry
                            }))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.playbackState == com.example.smartclick.app.domain.cast.CastPlaybackState.PLAYING) {
                            Button(
                                onClick = { viewModel.pause() },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
                            ) {
                                Text("⏸ " + stringResource(R.string.cast_pause), color = Color.White, fontSize = 12.sp)
                            }
                        } else {
                            Button(
                                onClick = { viewModel.play() },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
                            ) {
                                Text("▶ " + stringResource(R.string.cast_play), color = Color.White, fontSize = 12.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = {
                                viewModel.stop()
                                showCastStopAd()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.red)
                        ) {
                            Text("⏹ " + stringResource(R.string.cast_stop), color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Scrollable Media Grid
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(12.dp)
            ) {
                val chunkedMedia = uiState.mediaItems.chunked(3)
                chunkedMedia.forEach { rowMedia ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowMedia.forEach { media ->
                            val isSelected = uiState.selectedMediaIds.contains(media.id)

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surf)
                                    .then(
                                        if (isSelected) Modifier.border(2.5.dp, colors.acc, RoundedCornerShape(12.dp))
                                        else Modifier
                                    )
                                    .clickable {
                                        viewModel.toggleSelection(media.id)
                                    }
                            ) {
                                Text(
                                    text = media.title,
                                    color = colors.tx1,
                                    modifier = Modifier.align(Alignment.Center).padding(8.dp),
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (media.mimeType.startsWith("video")) {
                                    // Video badge
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(5.dp)
                                            .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text("▶", color = Color.White, fontSize = 8.sp)
                                    }
                                }

                                if (isSelected) {
                                    // Selected Overlay
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(colors.acc.copy(alpha = 0.3f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .background(colors.acc, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        if (rowMedia.size < 3) {
                            repeat(3 - rowMedia.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Bottom Target Action & Pinned Native Ad
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surf)
            ) {
                HorizontalDivider(color = colors.bord)
                if (uiState.selectedMediaIds.isNotEmpty() && !uiState.isCasting) {
                    Box(
                        Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp)
                    ) {
                        val count = uiState.selectedMediaIds.size
                        Button(
                            onClick = { viewModel.startCasting() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.acc,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = "📺 " + pluralStringResource(R.plurals.cast_items, count, count),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                ) {
                    com.example.smartclick.app.ads.NativeAdCard(
                        unitId = com.example.smartclick.app.ads.AdUnitIds.NATIVE_CAST,
                        isPremium = isPremium,
                        isCasting = uiState.isCasting,
                        lastPairedAt = lastPairedAt,
                        isCompact = true
                    )
                }
            }
        }
    }
}
