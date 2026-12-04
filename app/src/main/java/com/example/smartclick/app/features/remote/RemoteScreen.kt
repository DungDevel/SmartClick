package com.example.smartclick.app.features.remote

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.components.ReconnectBanner
import com.example.smartclick.app.core.ui.components.WifiBanner
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import com.example.smartclick.app.domain.connection.NetworkState
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.model.RemoteCommand
import com.example.smartclick.app.domain.model.TvCapability
import com.example.smartclick.app.features.remote.components.BottomActions
import com.example.smartclick.app.features.remote.components.VoiceSearchSheet
import com.example.smartclick.app.features.remote.components.DPadModeContent
import com.example.smartclick.app.features.remote.components.DPad
import com.example.smartclick.app.features.remote.components.KeyboardModal
import com.example.smartclick.app.features.remote.components.NumPad
import com.example.smartclick.app.features.remote.components.TouchPad
import com.example.smartclick.app.domain.usecase.SendCommandResult
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import com.example.smartclick.app.core.ui.theme.raisedSurface
import com.example.smartclick.app.core.ui.components.ProBadge
import com.example.smartclick.app.ads.InterstitialAdManager
import com.example.smartclick.app.ads.InterstitialPlacement
import com.example.smartclick.app.ads.findActivity
import com.example.smartclick.app.ads.AdUnitIds
import com.example.smartclick.app.ads.AdGuard
import androidx.compose.ui.viewinterop.AndroidView

// TẠM THỜI: true = bỏ qua yêu cầu Premium để test micro. Nhớ đặt lại false trước khi phát hành.
private const val VOICE_TEST_UNLOCK = false

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteScreen(
    onNavigateToDevices: () -> Unit = {},
    onOpenCapturedScreenshots: () -> Unit = {},
    onNavigateToPremium: () -> Unit = {},
    viewModel: RemoteViewModel = hiltViewModel()
) {
    val scrollState = rememberScrollState()
    val activeMode by viewModel.activeMode.collectAsState()
    val colors = SmartClickThemeTokens.colors

    val activeDevice by viewModel.activeDevice.collectAsState()
    val screenshotViewModel: ScreenshotViewModel = hiltViewModel()
    val screenshotState by screenshotViewModel.state.collectAsState()
    val screenshotSupport by screenshotViewModel.support.collectAsState()
    val screenshotSettings by screenshotViewModel.settingsRepository.settings.collectAsState(initial = com.example.smartclick.app.domain.model.AppSettings())
    val connectionState by viewModel.connectionState.collectAsState()
    val controlsEnabled = connectionState is TvConnectionState.Connected
    val isHapticEnabled by viewModel.isHapticEnabled.collectAsState()
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val networkState by viewModel.networkState.collectAsState()
    val capabilities by viewModel.capabilities.collectAsState()

    val isReconnecting = connectionState is TvConnectionState.Reconnecting
    val isWifiOff = networkState !is NetworkState.WifiConnected

    val context = androidx.compose.ui.platform.LocalContext.current
    val isLocked by viewModel.isLocked.collectAsState()

    var showPowerOffDialog by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var showScreenshotConfig by remember { mutableStateOf(false) }
    var showScreenshotSetup by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showScreenshotPreview by remember { mutableStateOf(false) }
    val isPremium by viewModel.isPremium.collectAsState()

    val screenshotSavePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) screenshotViewModel.saveToPhone() else screenshotViewModel.savePermissionDenied()
    }

    LaunchedEffect(screenshotState) {
        when (val state = screenshotState) {
            is ScreenshotState.Error -> {
                val message = when (state.reason) {
                    com.example.smartclick.app.domain.connection.ScreenCaptureFailure.NOT_CONNECTED -> context.getString(R.string.no_tv_connected)
                    com.example.smartclick.app.domain.connection.ScreenCaptureFailure.UNSUPPORTED -> context.getString(R.string.screenshot_unsupported)
                    com.example.smartclick.app.domain.connection.ScreenCaptureFailure.NEEDS_SETUP -> context.getString(R.string.screenshot_setup_required)
                    else -> context.getString(R.string.screenshot_error)
                }
                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                if (state.reason == com.example.smartclick.app.domain.connection.ScreenCaptureFailure.NEEDS_SETUP) showScreenshotSetup = true
            }
            is ScreenshotState.Captured -> {
                showScreenshotPreview = true
                if (screenshotSettings.screenshotAfterCapture == "AUTO_SAVE_PHONE") android.widget.Toast.makeText(context, context.getString(R.string.screenshot_saved), android.widget.Toast.LENGTH_SHORT).show()
                if (state.looksBlack) android.widget.Toast.makeText(context, context.getString(R.string.screenshot_black_warning), android.widget.Toast.LENGTH_LONG).show()
                if (screenshotSettings.screenshotFeedback) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    android.media.MediaActionSound().apply { load(android.media.MediaActionSound.SHUTTER_CLICK); play(android.media.MediaActionSound.SHUTTER_CLICK) }
                }
            }
            is ScreenshotState.Saving -> Unit
            is ScreenshotState.Saved -> {
                showScreenshotPreview = false
                android.widget.Toast.makeText(context, context.getString(R.string.screenshot_saved_phone), android.widget.Toast.LENGTH_SHORT).show()
            }
            is ScreenshotState.SaveFailed -> {
                showScreenshotPreview = true
                val message = if (state.permissionDenied) {
                    context.getString(R.string.screenshot_save_permission_denied)
                } else {
                    context.getString(R.string.screenshot_save_failed, state.detail ?: context.getString(R.string.screenshot_error))
                }
                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
            }
            ScreenshotState.Deleted -> {
                showScreenshotPreview = false
                android.widget.Toast.makeText(context, context.getString(R.string.screenshot_deleted), android.widget.Toast.LENGTH_SHORT).show()
            }
            else -> Unit
        }
    }

    if (showScreenshotPreview && screenshotViewModel.lastCapturedUri != null) {
        ModalBottomSheet(onDismissRequest = { screenshotViewModel.dismissPreview(); showScreenshotPreview = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.screenshot_preview), style = MaterialTheme.typography.titleMedium)
                val looksBlack = when (val state = screenshotState) {
                    is ScreenshotState.Captured -> state.looksBlack
                    is ScreenshotState.Saving -> state.looksBlack
                    is ScreenshotState.Saved -> state.looksBlack
                    is ScreenshotState.SaveFailed -> state.looksBlack
                    else -> false
                }
                if (looksBlack) {
                    Text(stringResource(R.string.screenshot_black_warning), color = MaterialTheme.colorScheme.error)
                }
                val saveFailed = screenshotState as? ScreenshotState.SaveFailed
                if (saveFailed != null && !saveFailed.permissionDenied) {
                    Text(
                        stringResource(R.string.screenshot_save_failed, saveFailed.detail ?: stringResource(R.string.screenshot_error)),
                        color = MaterialTheme.colorScheme.error
                    )
                }
                val imageUri = screenshotViewModel.lastCapturedUri
                if (imageUri != null) {
                    val bitmapState = remember(imageUri) { mutableStateOf<android.graphics.Bitmap?>(null) }
                    LaunchedEffect(imageUri) {
                        bitmapState.value = withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching {
                                if (imageUri.scheme == "file") android.graphics.BitmapFactory.decodeFile(imageUri.path)
                                else context.contentResolver.openInputStream(imageUri)?.use(android.graphics.BitmapFactory::decodeStream)
                            }.getOrNull()
                        }
                    }
                    bitmapState.value?.let { Image(it.asImageBitmap(), contentDescription = stringResource(R.string.screenshot_preview), modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) }
                }
                val screenshotAlreadySaved = imageUri?.scheme != "file"
                if (screenshotAlreadySaved) Text(stringResource(R.string.gallery_saved), color = MaterialTheme.colorScheme.primary)
                if (!screenshotAlreadySaved) Button(
                    onClick = {
                        if (android.os.Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                            screenshotSavePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        } else screenshotViewModel.saveToPhone()
                    },
                    enabled = screenshotState !is ScreenshotState.Saving,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.screenshot_save_phone)) }
                if (!screenshotAlreadySaved) OutlinedButton(onClick = { screenshotViewModel.delete() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.screenshot_delete)) }
                TextButton(onClick = { screenshotViewModel.dismissPreview(); showScreenshotPreview = false }) { Text(stringResource(R.string.gallery_back)) }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showScreenshotConfig) {
        AlertDialog(onDismissRequest = { showScreenshotConfig = false }, title = { Text(stringResource(R.string.screenshot_settings_title)) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { coroutineScope.launch { screenshotViewModel.settingsRepository.setScreenshotFormat(if (screenshotSettings.screenshotFormat == "PNG") "JPEG" else "PNG") } }) { Text(stringResource(R.string.screenshot_config_value, stringResource(R.string.screenshot_format), stringResource(if (screenshotSettings.screenshotFormat == "PNG") R.string.screenshot_format_png else R.string.screenshot_format_jpeg))) }
                if (screenshotSettings.screenshotFormat == "JPEG") TextButton(onClick = { coroutineScope.launch { screenshotViewModel.settingsRepository.setScreenshotJpegQuality(when (screenshotSettings.screenshotJpegQuality) { "LOW" -> "MEDIUM"; "MEDIUM" -> "HIGH"; else -> "LOW" }) } }) {
                    val qualityLabel = when (screenshotSettings.screenshotJpegQuality) {
                        "LOW" -> stringResource(R.string.screenshot_quality_low)
                        "MEDIUM" -> stringResource(R.string.screenshot_quality_medium)
                        "HIGH" -> stringResource(R.string.screenshot_quality_high)
                        else -> screenshotSettings.screenshotJpegQuality
                    }
                    Text(stringResource(R.string.screenshot_config_value, stringResource(R.string.screenshot_quality), qualityLabel))
                }
                TextButton(onClick = { coroutineScope.launch { screenshotViewModel.settingsRepository.setScreenshotAfterCapture(if (screenshotSettings.screenshotAfterCapture == "ASK") "AUTO_SAVE_PHONE" else "ASK") } }) { Text(stringResource(R.string.screenshot_config_value, stringResource(R.string.screenshot_after_capture), stringResource(if (screenshotSettings.screenshotAfterCapture == "ASK") R.string.screenshot_ask else R.string.screenshot_auto_save))) }
                TextButton(onClick = { coroutineScope.launch { screenshotViewModel.settingsRepository.setScreenshotFeedback(!screenshotSettings.screenshotFeedback) } }) { Text(stringResource(R.string.screenshot_config_value, stringResource(R.string.screenshot_feedback), stringResource(if (screenshotSettings.screenshotFeedback) R.string.screenshot_feedback_enabled else R.string.screenshot_feedback_disabled))) }
                Text(stringResource(R.string.screenshot_config_value, stringResource(R.string.screenshot_support), screenshotSupport?.name ?: stringResource(R.string.no_tv_connected)))
            }
        }, confirmButton = { TextButton(onClick = { showScreenshotConfig = false }) { Text(stringResource(R.string.yes)) } })
    }
    if (showScreenshotSetup) AlertDialog(onDismissRequest = { showScreenshotSetup = false }, title = { Text(stringResource(R.string.screenshot_setup_title)) }, text = {
        val setupText = if (activeDevice?.protocol == com.example.smartclick.app.domain.model.TvProtocol.FIRE_TV) R.string.firetv_adb_developer_options_instruction else R.string.androidtv_adb_developer_options_instruction
        Text(stringResource(setupText))
    }, confirmButton = { TextButton(onClick = { showScreenshotSetup = false }) { Text(stringResource(R.string.yes)) } })

    val lastPairedAt by viewModel.lastPairedAt.collectAsState()
    var clockTrigger by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lastPairedAt) {
        val diff = System.currentTimeMillis() - lastPairedAt
        if (diff >= 0 && diff < 60_000L) {
            delay(60_000L - diff)
            clockTrigger = System.currentTimeMillis()
        }
    }
    val shouldSuppress = remember(lastPairedAt, clockTrigger) {
        AdGuard.shouldSuppress(lastPairedAt)
    }

    val isTouchpadOrNumpad = activeMode == RemoteMode.TOUCHPAD || activeMode == RemoteMode.NUMPAD
    val showBanner = !isPremium && isTouchpadOrNumpad && !shouldSuppress

    val adView = remember {
        AdView(context).apply {
            setAdSize(AdSize.BANNER)
            adUnitId = AdUnitIds.BANNER
            val startTime = SystemClock.elapsedRealtime()
            Log.d("AdsDebug", "Remote Banner load started")
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    val duration = SystemClock.elapsedRealtime() - startTime
                    Log.d("AdsDebug", "Remote Banner loaded in ${duration}ms")
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    val duration = SystemClock.elapsedRealtime() - startTime
                    Log.d("AdsDebug", "Remote Banner failed to load after ${duration}ms: code=${error.code}, msg=${error.message}")
                }
            }
        }
    }

    var hasLoadedAd by remember { mutableStateOf(false) }

    LaunchedEffect(showBanner) {
        if (showBanner && !hasLoadedAd) {
            hasLoadedAd = true
            adView.loadAd(AdRequest.Builder().build())
        }
        if (showBanner) {
            adView.resume()
        } else {
            adView.pause()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            adView.destroy()
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.startListeningAfterPermission()
        } else {
            viewModel.cancelDictationSession()
            showVoiceSheet = false
            showPermissionDialog = true
        }
    }
    val screenshotStoragePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) screenshotViewModel.capture() else android.widget.Toast.makeText(context, context.getString(R.string.screenshot_save_permission_denied), android.widget.Toast.LENGTH_SHORT).show()
    }
    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text(stringResource(R.string.voice_permission_dialog_title)) },
            text = { Text(stringResource(R.string.voice_permission_dialog_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionDialog = false
                    val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = android.net.Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                }) {
                    Text(stringResource(R.string.open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    DisposableEffect(viewModel) {
        onDispose { viewModel.cancelVoiceSession() }
    }
    val currentOnNavigateToPremium by rememberUpdatedState(onNavigateToPremium)

    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                RemoteUiEvent.CommandNotSupported -> {
                    android.widget.Toast.makeText(context, context.getString(R.string.command_not_supported), android.widget.Toast.LENGTH_SHORT).show()
                }
                RemoteUiEvent.CommandNotConnected -> {
                    android.widget.Toast.makeText(context, context.getString(R.string.command_not_connected), android.widget.Toast.LENGTH_SHORT).show()
                }
                RemoteUiEvent.CommandFailed -> {
                    if (isHapticEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    android.widget.Toast.makeText(context, context.getString(R.string.command_failed), android.widget.Toast.LENGTH_SHORT).show()
                }
                RemoteUiEvent.WolSent -> {
                    android.widget.Toast.makeText(context, context.getString(R.string.wol_sent), android.widget.Toast.LENGTH_SHORT).show()
                }
                RemoteUiEvent.WakeOnLanUnavailable -> {
                    android.widget.Toast.makeText(context, context.getString(R.string.wol_unavailable), android.widget.Toast.LENGTH_SHORT).show()
                }
                RemoteUiEvent.WakeOnLanFailed -> {
                    android.widget.Toast.makeText(context, context.getString(R.string.wol_failed_retry), android.widget.Toast.LENGTH_LONG).show()
                }
                RemoteUiEvent.VoicePremiumRequired -> {
                    if (VOICE_TEST_UNLOCK) {
                        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) viewModel.startListening()
                        else recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        showVoiceSheet = false
                        currentOnNavigateToPremium()
                    }
                }
                RemoteUiEvent.RequestVoicePermission -> {
                    recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
                RemoteUiEvent.VoiceNotSupportedError -> {
                    showVoiceSheet = false
                    android.widget.Toast.makeText(context, context.getString(R.string.command_not_supported), android.widget.Toast.LENGTH_SHORT).show()
                }
                RemoteUiEvent.VoiceUnrecognizedError -> {
                    android.widget.Toast.makeText(context, context.getString(R.string.voice_unrecognized), android.widget.Toast.LENGTH_SHORT).show()
                }
                is RemoteUiEvent.VoiceError -> {
                    android.widget.Toast.makeText(context, (event as RemoteUiEvent.VoiceError).message, android.widget.Toast.LENGTH_SHORT).show()
                }
                RemoteUiEvent.RequestPowerOffConfirmation -> {
                    showPowerOffDialog = true
                }
            }
        }
    }

    fun dispatchCommand(command: RemoteCommand, withHaptic: Boolean = true) {
        if (isLocked) {
            android.widget.Toast.makeText(context, context.getString(R.string.remote_is_locked), android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        if (withHaptic && isHapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }

        if (command == RemoteCommand.PowerOff || (command == RemoteCommand.Power && controlsEnabled)) {
            showPowerOffDialog = true
            return
        }

        if (command == RemoteCommand.Power && !controlsEnabled) {
            viewModel.sendCommand(RemoteCommand.Power)
            return
        }

        if (!controlsEnabled) {
            android.widget.Toast.makeText(context, context.getString(R.string.no_tv_connected), android.widget.Toast.LENGTH_SHORT).show()
            return
        }

        viewModel.sendCommand(command)
    }

    val dispatchPointerMove by rememberUpdatedState<(RemoteCommand.PointerMove) -> Unit>({
        dispatchCommand(it, withHaptic = false)
    })
    val pointerMoveHaptic by rememberUpdatedState {
        if (isHapticEnabled && !isLocked) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    val pointerMoveDispatcher = remember(coroutineScope) {
        TouchpadPointerMoveDispatcher(
            scope = coroutineScope,
            send = { dispatchPointerMove(it) },
            haptic = { pointerMoveHaptic() }
        )
    }

    suspend fun dispatchHeldCommand(command: RemoteCommand): SendCommandResult {
        if (!isRepeatableHeldCommand(command)) return SendCommandResult.NOT_SUPPORTED
        if (isLocked || !controlsEnabled) return SendCommandResult.NOT_CONNECTED
        return viewModel.sendCommandForHold(command)
    }

    fun onHeldPressStart() {
        if (isHapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    if (showPowerOffDialog) {
        AlertDialog(
            onDismissRequest = { showPowerOffDialog = false },
            title = { Text(stringResource(R.string.power)) },
            text = { Text(stringResource(R.string.power_off_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    showPowerOffDialog = false
                    viewModel.confirmPowerOff()
                }) {
                    Text(stringResource(R.string.yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPowerOffDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Mute State: 0: Vol, 1: Mute, -1: Unknown
    val hasVolume = capabilities.contains(TvCapability.VOLUME)
    val muteState by viewModel.muteState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        // Header
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.tab_remote),
                color = colors.tx1,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 25.sp
            )

            if (isPremium) {
                Spacer(modifier = Modifier.width(8.dp))
                ProBadge()
            }

            Spacer(modifier = Modifier.weight(1f))

            // Devices Button
            Box(
                modifier = Modifier
                    .size(45.dp)
                    .raisedSurface(CircleShape, pressable = false)
                    .clickable { onNavigateToDevices() },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.smart_tv),
                    contentDescription = stringResource(R.string.select_device),
                    modifier = Modifier.size(22.dp),
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(colors.tx2)
                )
            }
        }

        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val statusColor = when (connectionState) {
                is TvConnectionState.Connected -> colors.green
                is TvConnectionState.Connecting, is TvConnectionState.Reconnecting -> colors.orange
                is TvConnectionState.Failed -> colors.acc
                else -> colors.tx2
            }
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(statusColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            val statusText = when (connectionState) {
                is TvConnectionState.Connected -> "${activeDevice?.name} · " + stringResource(R.string.connected)
                is TvConnectionState.Connecting, is TvConnectionState.Reconnecting -> "${activeDevice?.name} · " + stringResource(R.string.connecting)
                is TvConnectionState.Failed -> "${activeDevice?.name} · " + stringResource(R.string.failed)
                else -> stringResource(R.string.no_device)
            }
            Text(
                text = statusText,
                color = colors.tx2,
                fontSize = 15.sp
            )
        }

        val reconnectAttempt = (connectionState as? TvConnectionState.Reconnecting)?.attempt ?: 0
        ReconnectBanner(isVisible = isReconnecting, attempt = reconnectAttempt)

        // Thông báo mất Wi-Fi: chỉ hiện một dòng chữ nhỏ, không có khung nền
        if (isWifiOff && !isReconnecting) {
            val wifiHint = when (networkState) {
                is NetworkState.Disconnected -> stringResource(R.string.wifi_off_remote_message)
                is NetworkState.ConnectedNoWifi -> stringResource(R.string.no_wifi_network_message)
                else -> ""
            }
            if (wifiHint.isNotEmpty()) {
                Text(
                    text = wifiHint,
                    color = colors.tx2.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                )
            }
        }

        run {
            val contextForToast = androidx.compose.ui.platform.LocalContext.current
            val controlsAlpha = if (isLocked) 0.3f else 1f
            Column(modifier = Modifier.fillMaxSize()) {
                // Mode + action row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {

                    val infiniteTransition = rememberInfiniteTransition(label = "power_pulse")
                    val pulseAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.3f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(800, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "alpha_pulse"
                    )

                    val powerState = RemotePowerButton.stateFor(connectionState, activeDevice?.macAddress?.isNotEmpty() == true)
                    val powerAlpha = RemotePowerButton.alphaFor(powerState, isLocked, pulseAlpha)

                    val powerBg: Color
                    val powerBorder: Color
                    val powerIconTint: Color

                    when (powerState) {
                        RemotePowerButton.PowerVisualState.CONNECTED -> {
                            powerBg = colors.orange
                            powerBorder = Color.Transparent
                            powerIconTint = Color.White
                        }
                        RemotePowerButton.PowerVisualState.CONNECTING -> {
                            powerBg = colors.orange.copy(alpha = 0.3f)
                            powerBorder = Color.Transparent
                            powerIconTint = Color.White
                        }
                        RemotePowerButton.PowerVisualState.WAKEABLE -> {
                            powerBg = colors.surfEl
                            powerBorder = colors.orange.copy(alpha = 0.5f)
                            powerIconTint = colors.orange
                        }
                        RemotePowerButton.PowerVisualState.UNAVAILABLE -> {
                            powerBg = colors.surfEl
                            powerBorder = colors.bord
                            powerIconTint = colors.tx1
                        }
                        RemotePowerButton.PowerVisualState.FAILED -> {
                            powerBg = colors.acc
                            powerBorder = Color.Transparent
                            powerIconTint = Color.White
                        }
                    }

                    // Power (5-states visual representation)
                    var lastPowerTapTime by remember { mutableLongStateOf(0L) }
                    Box(
                        modifier = Modifier
                            .size(45.dp)
                            .then(
                                if (powerState == RemotePowerButton.PowerVisualState.CONNECTED ||
                                    powerState == RemotePowerButton.PowerVisualState.CONNECTING ||
                                    powerState == RemotePowerButton.PowerVisualState.FAILED
                                ) Modifier.background(powerBg, CircleShape)
                                else Modifier.raisedSurface(CircleShape, pressable = false)
                            )
                            .then(
                                if (powerState == RemotePowerButton.PowerVisualState.WAKEABLE)
                                    Modifier.border(1.dp, powerBorder, CircleShape)
                                else Modifier
                            )
                            .alpha(powerAlpha)
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = {
                                    val now = System.currentTimeMillis()
                                    if (now - lastPowerTapTime > 250L) {
                                        lastPowerTapTime = now
                                        dispatchCommand(RemoteCommand.Power)
                                    }
                                })
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.turn_off),
                            contentDescription = stringResource(R.string.power),
                            modifier = Modifier.size(20.dp),
                            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(powerIconTint)
                        )
                    }


                        val hasMuteOnOff = capabilities.contains(TvCapability.MUTE_ON_OFF)
                        val muteIcon = when (muteState) {
                            1 -> R.drawable.mute
                            else -> R.drawable.volume
                        }
                        val mAlpha = if (!controlsEnabled) 1f else if (muteState == -1 || !hasVolume) 0.4f else 1f

                        // Mute (3-states: Unknown, Muted, Unmuted)
                        Box(
                            modifier = Modifier
                                .alpha(controlsAlpha)
                                .size(45.dp)
                                .raisedSurface(CircleShape)
                                .alpha(mAlpha)
                                .clickable(enabled = hasVolume) {
                                    if (hasMuteOnOff) {
                                        if (muteState == -1 || muteState == 0) {
                                            dispatchCommand(RemoteCommand.MuteOn)
                                        } else {
                                            dispatchCommand(RemoteCommand.MuteOff)
                                        }
                                    } else {
                                        dispatchCommand(RemoteCommand.Mute)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = muteIcon),
                                contentDescription = stringResource(R.string.mute),
                                modifier = Modifier.size(20.dp),
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(colors.tx2)
                            )
                        }

                        // Mode Switcher
                        Row(
                            modifier = Modifier
                                .alpha(controlsAlpha)
                                .width(200.dp)
                                .height(45.dp)
                                .raisedSurface(
                                    shape = RoundedCornerShape(12.dp),
                                    pressable = false,
                                    fill = SolidColor(colors.surf),
                                    shadowTint = Color(0xFF102B4E).copy(alpha = 0.10f),
                                    innerShadow = false
                                )
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val modes = listOf(
                                RemoteMode.DPAD to R.drawable.lists,
                                RemoteMode.TOUCHPAD to R.drawable.top_left,
                                RemoteMode.NUMPAD to R.drawable.dial_pad
                            )

                            modes.forEach { (mode, iconRes) ->
                                val isSelected = activeMode == mode

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .then(
                                            if (isSelected) Modifier.raisedSurface(
                                                shape = RoundedCornerShape(8.dp),
                                                pressable = false,
                                                fill = Brush.verticalGradient(listOf(Color(0xFF365D89), Color(0xFF102B4E))),
                                                shadowTint = Color(0xFF1E3D68).copy(alpha = 0.18f),
                                                innerShadow = false
                                            ) else Modifier
                                        )
                                        .clickable {
                                            viewModel.setMode(mode)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = iconRes),
                                        contentDescription = mode.name,
                                        modifier = Modifier.size(20.dp),
                                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                                            if (isSelected) Color.White else colors.tx2
                                        )
                                    )
                                }
                            }
                        }

                        // Lock (không làm mờ, vì đây là nút duy nhất để mở khóa)
                        Box(
                            modifier = Modifier
                                .size(45.dp)
                                .then(
                                    if (isLocked) Modifier.background(colors.acc, CircleShape)
                                    else Modifier.raisedSurface(CircleShape, pressable = false)
                                )
                                .pointerInput(isLocked) {
                                    detectTapGestures(
                                        onPress = {
                                            if (isLocked) {
                                                viewModel.unlockScreen()
                                                if (isHapticEnabled) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                            }
                                            try {
                                                awaitRelease()
                                            } finally {
                                                if (isLocked) {
                                                    viewModel.cancelUnlockScreen()
                                                }
                                            }
                                        },
                                        onTap = {
                                            if (!isLocked) {
                                                viewModel.toggleScreenLock()
                                                if (isHapticEnabled) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                            } else {
                                                android.widget.Toast.makeText(contextForToast, contextForToast.getString(R.string.remote_is_locked), android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.lock),
                                contentDescription = stringResource(R.string.lock),
                                modifier = Modifier.size(20.dp),
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                                    if (isLocked) Color.White else colors.tx2
                                )
                            )
                        }
                    }
                    if (isLocked) {
                        Text(
                            text = stringResource(R.string.remote_is_locked),
                            color = colors.tx2,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 4.dp)
                        )
                    }

                    // Scrollable Body
                    Column(
                        modifier = Modifier
                            .alpha(controlsAlpha)
                            .weight(1f)
                            .verticalScroll(scrollState)
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                    ) {
                        var showKeyboard by remember { mutableStateOf(false) }
                        var dictatedText by remember { mutableStateOf("") }
                        val secondaryActions = RemoteSecondaryActions.forCapabilities(capabilities, viewModel.dictationAvailable)
                        val hasKeyboard = secondaryActions.keyboard
                        val canDictate = secondaryActions.dictation
                        when {
                            activeMode == RemoteMode.TOUCHPAD -> {
                                TouchPad(
                                    onMove = pointerMoveDispatcher::onMove,
                                    onDragEnd = pointerMoveDispatcher::onDragEnd,
                                    onTap = { dispatchCommand(RemoteCommand.PointerClick) },
                                    onLeftClick = { dispatchCommand(RemoteCommand.PointerClick) },
                                    onRightClick = { dispatchCommand(RemoteCommand.Back) },
                                    onKeyboardRequest = { showKeyboard = true }
                                )
                            }

                            activeMode == RemoteMode.NUMPAD -> {
                                val isDigitsSupported = capabilities.contains(TvCapability.DIGITS)
                                NumPad(
                                    modifier = Modifier.alpha(if (isDigitsSupported || !controlsEnabled) 1f else 0.4f),
                                    canDelete = capabilities.contains(TvCapability.BACKSPACE) || !controlsEnabled,
                                    onDigit = { digit ->
                                        digit.toIntOrNull()?.let {
                                            dispatchCommand(RemoteCommand.Numpad(it))
                                        }
                                    },
                                    onExit = { viewModel.setMode(RemoteMode.DPAD) },
                                    onDelete = { dispatchCommand(RemoteCommand.Backspace) }
                                )
                            }

                            else -> DPadModeContent(
                                dispatchCommand = { cmd -> dispatchCommand(cmd) },
                                capabilities = capabilities,
                                connected = controlsEnabled,
                                navigationEnabled = !isLocked,
                                onHoldCommand = ::dispatchHeldCommand,
                                onPressStart = ::onHeldPressStart,
                                controlsEnabled = !isLocked,
                                showKeyboard = hasKeyboard,
                                showDictation = canDictate,
                                onKeyboard = { showKeyboard = true },
                                onDictate = {
                                    showKeyboard = true
                                    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    viewModel.prepareDictation(hasPerm)
                                }
                            )
                        }

                        if (showKeyboard && TvCapability.KEYBOARD_TEXT in capabilities) {
                            KeyboardModal(
                                onDismissRequest = {
                                    showKeyboard = false
                                    viewModel.cancelDictationSession()
                                },
                                onSendText = { command -> dispatchCommand(command) },
                                dictatedText = dictatedText,
                                onDictate = {
                                    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    viewModel.prepareDictation(hasPerm)
                                }
                            )
                        }

                        LaunchedEffect(viewModel) { viewModel.dictationResults.collect { dictatedText = it } }

                        Spacer(modifier = Modifier.height(16.dp))

                        val speechState by viewModel.speechState.collectAsState()
                        val voiceOutcome by viewModel.voiceOutcome.collectAsState()

                        val startVoice: () -> Unit = {
                            if (isHapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            viewModel.prepareVoiceListening(hasRecordAudioPermission = hasPerm)
                        }

                        BottomActions(
                            speechState = speechState,
                            onStartVoice = {
                                showVoiceSheet = true
                                startVoice()
                            },
                            onStopVoice = {},
                            onDeleteScreenshot = onOpenCapturedScreenshots,
                            onTakeScreenshot = {
                                if (android.os.Build.VERSION.SDK_INT < 29 && screenshotSettings.screenshotAfterCapture == "AUTO_SAVE_PHONE" && ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                                    screenshotStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                } else screenshotViewModel.capture()
                            },
                            onScreenshotConfig = { showScreenshotConfig = true }
                        )

                        if (showVoiceSheet) {
                            VoiceSearchSheet(
                                state = speechState,
                                outcome = voiceOutcome,
                                onCancel = {
                                    viewModel.cancelVoiceSession()
                                    showVoiceSheet = false
                                },
                                onFinished = {
                                    showVoiceSheet = false
                                    context.findActivity()?.let { activity ->
                                        InterstitialAdManager.recordSuccessfulVoiceSession()
                                        InterstitialAdManager.showIfEligible(
                                            activity = activity,
                                            placement = InterstitialPlacement.VOICE_RESULT,
                                            isPremium = isPremium,
                                            lastPairedAt = lastPairedAt
                                        )
                                    }
                                },
                                onRetry = { startVoice() }
                            )
                        }
                    }

                    if (showBanner) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AndroidView(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .height(50.dp),
                                factory = { adView }
                            )
                        }
                    }
                }
            }
    }
}
