package com.example.smartclick.app.features.cast

import com.example.smartclick.app.domain.model.PlaylistStatus
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.core.ui.components.NoActiveDeviceState
import com.example.smartclick.app.core.ui.components.ReconnectBanner

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import android.net.Uri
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
    val uiState by viewModel.uiState.collectAsState()
    val connectionState by viewModel.connectionState.collectAsState()
    val isPremium by viewModel.isPremium.collectAsState()
    val lastPairedAt by viewModel.lastPairedAt.collectAsState()
    val context = LocalContext.current
    val currentHasRequested = rememberUpdatedState(uiState.hasRequestedPermission)

    val sessionActive = remember(uiState.isCasting, uiState.requestState, uiState.playlist.status, uiState.playbackState) {
        CastSelectionLogic.isSessionActive(
            uiState.isCasting,
            uiState.requestState,
            uiState.playlist.status,
            uiState.playbackState
        )
    }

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

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(30)
    ) { uris -> if (uris.isNotEmpty()) viewModel.onMediaPickedList(uris) }

    val requiredPermissions = CastPermissionHelper.getRequiredPermissions(android.os.Build.VERSION.SDK_INT)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        viewModel.setHasRequestedPermission(true)
        val grantResults = requiredPermissions.associateWith { results[it] == true }
        val rationaleResults = requiredPermissions.associateWith { perm ->
            context.findActivity()?.let { act ->
                androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(act, perm)
            } ?: false
        }
        val state = CastPermissionHelper.evaluate(android.os.Build.VERSION.SDK_INT, grantResults, rationaleResults, true)
        viewModel.updatePermissionState(state)
        if (state == MediaPermissionState.FULL || state == MediaPermissionState.PARTIAL) {
            viewModel.loadDeviceMedia(context)
        }
    }

    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val grantResults = requiredPermissions.associateWith { perm ->
                    androidx.core.content.ContextCompat.checkSelfPermission(
                        context, perm
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                }
                val rationaleResults = requiredPermissions.associateWith { perm ->
                    context.findActivity()?.let { act ->
                        androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(act, perm)
                    } ?: false
                }
                val state = CastPermissionHelper.evaluate(android.os.Build.VERSION.SDK_INT, grantResults, rationaleResults, currentHasRequested.value)
                viewModel.updatePermissionState(state)
                if (state == MediaPermissionState.FULL || state == MediaPermissionState.PARTIAL) {
                    viewModel.loadDeviceMedia(context)
                }
            } else if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                viewModel.pausePlaylist()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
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
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (uiState.errorAction != null && uiState.errorAction != CastErrorAction.NONE) {
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            when (uiState.errorAction) {
                                                CastErrorAction.RETRY -> viewModel.retry()
                                                CastErrorAction.REPAIR_DEVICE -> onNavigateToDevices()
                                                CastErrorAction.CHOOSE_MEDIA -> viewModel.requestMediaPicker()
                                                else -> Unit
                                            }
                                        }
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(
                                            when (uiState.errorAction) {
                                                CastErrorAction.RETRY -> R.string.cast_action_retry
                                                CastErrorAction.REPAIR_DEVICE -> R.string.cast_action_repair
                                                CastErrorAction.CHOOSE_MEDIA -> R.string.cast_action_choose
                                                else -> R.string.cast_action_retry
                                            }
                                        ),
                                        color = colors.acc,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        viewModel.stopCasting()
                                        showCastStopAd()
                                    }
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.stop),
                                    color = colors.red,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    val isError = uiState.requestState == CastRequestState.ERROR || uiState.playlist.status == PlaylistStatus.ERROR || uiState.playbackState == com.example.smartclick.app.domain.cast.CastPlaybackState.ERROR
                    val currentMime = uiState.playlist.currentItem?.mimeType ?: uiState.mediaItems.firstOrNull { it.id == uiState.castingMediaId }?.mimeType
                    val totalItems = if (uiState.playlist.items.isNotEmpty()) uiState.playlist.items.size else 1
                    val currentIndex = uiState.playlist.currentIndex
                    val controls = CastControlsLogic.computeControls(
                        mimeType = currentMime,
                        totalItems = totalItems,
                        currentIndex = currentIndex,
                        playbackState = uiState.playbackState,
                        playlistStatus = uiState.playlist.status,
                        userPaused = uiState.userPaused,
                        isError = isError
                    )

                    if (controls.showPlayPause || controls.showNext) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (controls.showPlayPause) {
                                Button(
                                    onClick = {
                                        if (controls.isPlaying) viewModel.pause() else viewModel.play()
                                    },
                                    modifier = Modifier.height(36.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
                                ) {
                                    Text(
                                        text = if (controls.isPlaying) "⏸ " + stringResource(R.string.cast_pause) else "▶ " + stringResource(R.string.cast_play),
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            if (controls.showPlayPause && controls.showNext) {
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            if (controls.showNext) {
                                Button(
                                    onClick = { viewModel.nextPlaylist() },
                                    enabled = controls.nextEnabled,
                                    modifier = Modifier.height(36.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
                                ) {
                                    Text(
                                        text = stringResource(R.string.cast_next),
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Main Content Area: Permission states or Media Grid
            when (uiState.permissionState) {
                MediaPermissionState.DENIED -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.cast_permission_explanation),
                            color = colors.tx2,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                        Button(
                            onClick = { permissionLauncher.launch(requiredPermissions.toTypedArray()) },
                            enabled = !sessionActive,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
                        ) {
                            Text(stringResource(R.string.cast_permission_grant))
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = viewModel::requestMediaPicker,
                            enabled = !sessionActive,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.surf)
                        ) {
                            Text(stringResource(R.string.cast_permission_picker_fallback), color = colors.tx1)
                        }
                    }
                }
                MediaPermissionState.DENIED_PERMANENT -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.cast_permission_denied_desc),
                            color = colors.tx2,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                        Button(
                            onClick = {
                                val intent = android.content.Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
                        ) {
                            Text(stringResource(R.string.cast_permission_settings))
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = viewModel::requestMediaPicker,
                            enabled = !sessionActive,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.surf)
                        ) {
                            Text(stringResource(R.string.cast_permission_picker_fallback), color = colors.tx1)
                        }
                    }
                }
                MediaPermissionState.PARTIAL, MediaPermissionState.FULL -> {
                    LaunchedEffect(Unit) {
                        viewModel.loadDeviceMedia(context)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (uiState.permissionState == MediaPermissionState.PARTIAL) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surf)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.cast_permission_partial_desc),
                                    color = colors.tx2,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { permissionLauncher.launch(requiredPermissions.toTypedArray()) },
                                    enabled = !sessionActive,
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.acc)
                                ) {
                                    Text(stringResource(R.string.cast_permission_select_more), fontSize = 11.sp)
                                }
                            }
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.mediaItems, key = { it.id }) { media ->
                                val isSelected = uiState.selectedMediaIds.contains(media.id)
                                val thumbnail = remember(media.url) {
                                    mutableStateOf<android.graphics.Bitmap?>(null)
                                }
                                LaunchedEffect(media.url) {
                                    thumbnail.value = MediaThumbnailLoader.loadThumbnail(context, media.url, media.mimeType)
                                }

                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.surf)
                                        .alpha(if (sessionActive && media.id != uiState.castingMediaId) 0.5f else 1f)
                                        .then(
                                            if (isSelected) Modifier.border(2.5.dp, colors.acc, RoundedCornerShape(12.dp))
                                            else Modifier
                                        )
                                        .clickable(enabled = !sessionActive) {
                                            viewModel.toggleSelection(media.id)
                                        }
                                ) {
                                    if (thumbnail.value != null) {
                                        Image(
                                            bitmap = thumbnail.value!!.asImageBitmap(),
                                            contentDescription = stringResource(R.string.cast_thumbnail_description),
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = media.title,
                                            color = colors.tx1,
                                            modifier = Modifier.align(Alignment.Center).padding(8.dp),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp
                                        )
                                    }

                                    if (media.mimeType.startsWith("video")) {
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

                                        val formattedDuration = remember(media.durationMs) {
                                            CastSelectionLogic.formatDuration(media.durationMs)
                                        }
                                        if (formattedDuration != null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(5.dp)
                                                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = formattedDuration,
                                                    color = Color.White,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }

                                    val isCastingItem = media.id == uiState.castingMediaId
                                    if (isCastingItem) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.55f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Image(
                                                painter = painterResource(R.drawable.casting),
                                                contentDescription = stringResource(R.string.cast_state_playing),
                                                modifier = Modifier.size(40.dp)
                                            )
                                        }
                                    } else if (isSelected) {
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
                        }
                    }
                }
            }

            // Bottom Target Action & Pinned Native Ad (No background, no HorizontalDivider)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (CastSelectionLogic.canStartSlideshow(uiState.selectedMediaIds) && !sessionActive) {
                        Button(
                            onClick = viewModel::startPlaylist,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.acc),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.cast_slideshow_count,
                                    uiState.selectedMediaIds.size
                                ),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                    if (uiState.selectedMediaIds.isNotEmpty() && !sessionActive) {
                        val count = uiState.selectedMediaIds.size
                        Button(
                            onClick = {
                                if (count == 1) viewModel.startCasting()
                                else viewModel.startMultiItemCast()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.acc,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = pluralStringResource(R.plurals.cast_items, count, count),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    com.example.smartclick.app.ads.NativeAdCard(
                        unitId = com.example.smartclick.app.ads.AdUnitIds.NATIVE_CAST,
                        isPremium = isPremium,
                        lastPairedAt = lastPairedAt,
                        isCompact = true
                    )
                }
            }
        }
    }
}
