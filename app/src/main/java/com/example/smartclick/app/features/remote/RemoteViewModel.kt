package com.example.smartclick.app.features.remote

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartclick.app.domain.model.RemoteCommand
import com.example.smartclick.app.domain.model.TvDevice
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.usecase.SendCommandUseCase
import com.example.smartclick.app.domain.usecase.SendCommandResult
import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.connection.NetworkState
import com.example.smartclick.app.domain.connection.IWifiNetworkProvider
import com.example.smartclick.app.domain.model.SubscriptionPlan
import com.example.smartclick.app.domain.policy.FeatureGate
import com.example.smartclick.app.domain.policy.PremiumFeature
import com.example.smartclick.app.domain.usecase.ProcessVoiceCommandUseCase
import com.example.smartclick.app.domain.usecase.VoiceCommandResult
import com.example.smartclick.app.domain.voice.IntentParser
import com.example.smartclick.app.domain.voice.SpeechState
import com.example.smartclick.app.domain.voice.SpeechToTextEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

import com.example.smartclick.app.domain.repository.ISubscriptionRepository

sealed class RemoteUiEvent {
    object CommandNotSupported : RemoteUiEvent()
    object CommandNotConnected : RemoteUiEvent()
    object CommandFailed : RemoteUiEvent()
    object WolSent : RemoteUiEvent()
    object WakeOnLanUnavailable : RemoteUiEvent()
    object WakeOnLanFailed : RemoteUiEvent()
    object VoiceNotSupportedError : RemoteUiEvent()
    object VoiceUnrecognizedError : RemoteUiEvent()
    data class VoiceError(val message: String) : RemoteUiEvent()
    object VoicePremiumRequired : RemoteUiEvent()
    object RequestVoicePermission : RemoteUiEvent()
    object RequestPowerOffConfirmation : RemoteUiEvent()
}

@HiltViewModel
class RemoteViewModel @Inject constructor(
    private val sendCommandUseCase: SendCommandUseCase,
    private val activeTvSession: IActiveTvSession,
    private val settingsRepository: ISettingsRepository,
    private val wifiNetworkProvider: IWifiNetworkProvider,
    private val speechToTextEngine: SpeechToTextEngine,
    private val intentParser: IntentParser,
    private val processVoiceCommandUseCase: ProcessVoiceCommandUseCase,
    private val featureGate: FeatureGate,
    private val subscriptionRepository: ISubscriptionRepository,
    private val reconnectWatcher: com.example.smartclick.app.domain.connection.ReconnectWatcher,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val isPremium: StateFlow<Boolean> = subscriptionRepository.isPremium
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val lastPairedAt: StateFlow<Long> = settingsRepository.settings
        .map { it.lastPairedAt }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    private val _uiEvents = MutableSharedFlow<RemoteUiEvent>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST
    )
    val uiEvents = _uiEvents.asSharedFlow()

    private var lastToastTime = 0L
    private var lastToastEvent: RemoteUiEvent? = null
    private var dictationSession = false
    private val _dictationResults = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val dictationResults = _dictationResults.asSharedFlow()
    val dictationAvailable: Boolean get() = speechToTextEngine.isAvailable

    private fun emitThrottledEvent(event: RemoteUiEvent) {
        val now = System.currentTimeMillis()
        if (event != lastToastEvent || now - lastToastTime > 2000L) {
            lastToastTime = now
            lastToastEvent = event
            _uiEvents.tryEmit(event)
        }
    }

    val activeMode: StateFlow<RemoteMode> = settingsRepository.settings
        .map { settings ->
            try {
                RemoteMode.valueOf(settings.remoteMode)
            } catch (e: Exception) {
                RemoteMode.DPAD
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = RemoteMode.DPAD
        )

    fun setMode(mode: RemoteMode) {
        viewModelScope.launch {
            settingsRepository.setRemoteMode(mode.name)
        }
    }

    private val _isLocked = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val muteStatesByDevice = MutableStateFlow<Map<String, Int>>(emptyMap())
    val muteState: StateFlow<Int> = combine(
        activeTvSession.currentController,
        muteStatesByDevice
    ) { controller, states ->
        states[controller?.device?.id ?: NO_ACTIVE_DEVICE_KEY] ?: MUTE_STATE_UNKNOWN
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MUTE_STATE_UNKNOWN
    )

    private fun currentMuteStateKey(): String =
        activeTvSession.currentController.value?.device?.id ?: NO_ACTIVE_DEVICE_KEY

    private var unlockJob: kotlinx.coroutines.Job? = null

    fun toggleScreenLock() {
        if (!_isLocked.value) {
            _isLocked.value = true
        }
    }

    fun unlockScreen() {
        unlockJob?.cancel()
        unlockJob = viewModelScope.launch {
            kotlinx.coroutines.delay(UNLOCK_HOLD_DELAY_MS)
            _isLocked.value = false
        }
    }

    fun cancelUnlockScreen() {
        unlockJob?.cancel()
        unlockJob = null
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val connectionState: StateFlow<TvConnectionState> = activeTvSession.connectionState

    val activeDevice: StateFlow<TvDevice?> = activeTvSession.currentController
        .map { it?.device }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val capabilities: StateFlow<Set<com.example.smartclick.app.domain.model.TvCapability>> = activeTvSession.currentController
        .map { it?.capabilities ?: emptySet() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    val isHapticEnabled: StateFlow<Boolean> = settingsRepository.settings
        .map { it.hapticEnabled }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = true
        )

    val speechState: StateFlow<SpeechState> = speechToTextEngine.state
    // Kết quả xử lý lệnh giọng nói, để bảng Voice Search biết thành công hay thất bại
    private val _voiceOutcome = MutableStateFlow<VoiceCommandResult?>(null)
    val voiceOutcome: StateFlow<VoiceCommandResult?> = _voiceOutcome.asStateFlow()

    init {
        viewModelScope.launch {
            // Load all saved mute states from repository
            val activeId = activeTvSession.currentController.value?.device?.id
            if (activeId != null) {
                val savedState = settingsRepository.getMuteState(activeId)
                if (savedState != null) {
                    muteStatesByDevice.value = muteStatesByDevice.value + (activeId to savedState)
                }
            }

            var lastConnectedDeviceId: String? = null
            connectionState.collect { state ->
                if (state is TvConnectionState.Connected) {
                    val connectedDeviceId = state.device.id

                    // Load mute state for the newly connected device
                    viewModelScope.launch {
                        val savedState = settingsRepository.getMuteState(connectedDeviceId)
                        if (savedState != null) {
                            muteStatesByDevice.value = muteStatesByDevice.value + (connectedDeviceId to savedState)
                        }
                    }

                    lastConnectedDeviceId?.takeIf { it != connectedDeviceId }?.let { previousId ->
                        muteStatesByDevice.value = muteStatesByDevice.value - previousId
                    }
                    lastConnectedDeviceId = connectedDeviceId
                } else {
                    lastConnectedDeviceId?.let { disconnectedDeviceId ->
                        muteStatesByDevice.value = muteStatesByDevice.value - disconnectedDeviceId
                    }
                    lastConnectedDeviceId = null
                }
            }
        }
        viewModelScope.launch {
            speechToTextEngine.state.collect { state ->
                when (state) {
                    is SpeechState.Result -> if (dictationSession) {
                        dictationSession = false
                        _dictationResults.tryEmit(state.text)
                    } else processVoiceResult(state.text)
                    is SpeechState.Error -> {
                        dictationSession = false
                        _uiEvents.tryEmit(RemoteUiEvent.VoiceError(state.message))
                    }
                    else -> {}
                }
            }
        }
    }


    fun startListening() {
        viewModelScope.launch {
            startListeningIfAllowed()
        }
    }

    fun startListeningAfterPermission() {
        if (dictationSession) {
            speechToTextEngine.startListening()
        } else {
            startListening()
        }
    }

    fun prepareVoiceListening(hasRecordAudioPermission: Boolean) {
        _voiceOutcome.value = null
        viewModelScope.launch {
            if (!isVoiceAllowed()) {
                _uiEvents.tryEmit(RemoteUiEvent.VoicePremiumRequired)
            } else if (hasRecordAudioPermission) {
                speechToTextEngine.startListening()
            } else {
                _uiEvents.tryEmit(RemoteUiEvent.RequestVoicePermission)
            }
        }
    }

    fun prepareDictation(hasRecordAudioPermission: Boolean) {
        if (!dictationAvailable) return
        dictationSession = true
        viewModelScope.launch {
            if (hasRecordAudioPermission) {
                speechToTextEngine.startListening()
            } else {
                _uiEvents.emit(RemoteUiEvent.RequestVoicePermission)
            }
        }
    }

    private suspend fun startListeningIfAllowed() {
        if (isVoiceAllowed()) speechToTextEngine.startListening()
        else _uiEvents.tryEmit(RemoteUiEvent.VoicePremiumRequired)
    }

    private suspend fun isVoiceAllowed(): Boolean {
        val userPlan = subscriptionRepository.currentPlan.first()
        return featureGate.isFeatureAllowed(PremiumFeature.VOICE, userPlan)
    }

    fun stopListening() {
        speechToTextEngine.stopListening()
    }

    fun cancelVoiceSession() {
        dictationSession = false
        speechToTextEngine.destroy()
    }

    fun cancelDictationSession() {
        dictationSession = false
        speechToTextEngine.destroy()
    }

    override fun onCleared() {
        speechToTextEngine.destroy()
        super.onCleared()
    }

    private suspend fun processVoiceResult(text: String) {
        val intent = intentParser.parse(text)
        if (intent is com.example.smartclick.app.domain.model.voice.VoiceIntent.TurnOff) {
            _uiEvents.tryEmit(RemoteUiEvent.RequestPowerOffConfirmation)
            _voiceOutcome.value = VoiceCommandResult.SUCCESS
            return
        }
        val result = processVoiceCommandUseCase(intent)
        _voiceOutcome.value = result
        when (result) {
            VoiceCommandResult.NOT_CONNECTED -> _uiEvents.tryEmit(RemoteUiEvent.CommandNotConnected)
            VoiceCommandResult.NOT_SUPPORTED -> _uiEvents.tryEmit(RemoteUiEvent.CommandNotSupported)
            VoiceCommandResult.FAILED -> _uiEvents.tryEmit(RemoteUiEvent.CommandFailed)
            VoiceCommandResult.UNRECOGNIZED -> _uiEvents.tryEmit(RemoteUiEvent.VoiceUnrecognizedError)
            VoiceCommandResult.SUCCESS -> { /* Handled successfully */ }
        }
    }

    /** Current WiFi state — UI can show a banner when WiFi drops. */
    val networkState: StateFlow<NetworkState> = wifiNetworkProvider.networkState
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = wifiNetworkProvider.getCurrentState()
        )

    fun sendCommand(command: RemoteCommand) {
        viewModelScope.launch {
            if (command == RemoteCommand.Power && connectionState.value !is TvConnectionState.Connected) {
                val mac = activeTvSession.currentController.value?.device?.macAddress
                if (mac.isNullOrBlank() || runCatching {
                        com.example.smartclick.app.domain.connection.WakeOnLan.getMacBytes(mac)
                    }.isFailure
                ) {
                    emitThrottledEvent(RemoteUiEvent.WakeOnLanUnavailable)
                    return@launch
                }
                run {
                    val success = com.example.smartclick.app.domain.connection.WakeOnLan.wake(mac)
                    if (success) {
                        emitThrottledEvent(RemoteUiEvent.WolSent)
                    } else {
                        emitThrottledEvent(RemoteUiEvent.WakeOnLanFailed)
                    }
                }
                return@launch
            }

            sendCommandForHold(command)
        }
    }

    suspend fun sendCommandForHold(command: RemoteCommand): SendCommandResult {
        val deviceId = currentMuteStateKey()
        val muteStateBeforeCommand = muteStatesByDevice.value[deviceId] ?: MUTE_STATE_UNKNOWN
        val result = sendCommandUseCase(command)
        if (result == SendCommandResult.SUCCESS) {
            when (command) {
                RemoteCommand.MuteOn -> {
                    setMuteState(deviceId, MUTE_STATE_MUTED)
                    settingsRepository.setMuteState(deviceId, MUTE_STATE_MUTED)
                }
                RemoteCommand.MuteOff -> {
                    setMuteState(deviceId, MUTE_STATE_UNMUTED)
                    settingsRepository.setMuteState(deviceId, MUTE_STATE_UNMUTED)
                }
                RemoteCommand.Mute -> {
                    val newState = if (muteStateBeforeCommand == MUTE_STATE_MUTED) MUTE_STATE_UNMUTED else MUTE_STATE_MUTED
                    setMuteState(deviceId, newState)
                    settingsRepository.setMuteState(deviceId, newState)
                }
                else -> {}
            }
        }
        when (result) {
            SendCommandResult.NOT_SUPPORTED -> emitThrottledEvent(RemoteUiEvent.CommandNotSupported)
            SendCommandResult.NOT_CONNECTED -> emitThrottledEvent(RemoteUiEvent.CommandNotConnected)
            SendCommandResult.FAILED -> emitThrottledEvent(RemoteUiEvent.CommandFailed)
            else -> {}
        }
        return result
    }

    private fun setMuteState(deviceId: String, state: Int) {
        muteStatesByDevice.value = muteStatesByDevice.value + (deviceId to state)
    }

    fun confirmPowerOff() {
        val capabilities = activeTvSession.currentController.value?.capabilities ?: emptySet()
        val isConnected = connectionState.value is TvConnectionState.Connected
        val command = when {
            capabilities.contains(com.example.smartclick.app.domain.model.TvCapability.POWER_OFF) -> RemoteCommand.PowerOff
            capabilities.contains(com.example.smartclick.app.domain.model.TvCapability.POWER_TOGGLE) && isConnected -> RemoteCommand.Power
            else -> RemoteCommand.PowerOff
        }

        val deviceId = activeTvSession.currentController.value?.device?.id
        if (deviceId != null) {
            reconnectWatcher.setIntentionalPowerOff(deviceId, true)
        }

        sendCommand(command)
    }

    private companion object {
        const val UNLOCK_HOLD_DELAY_MS = 1000L
        const val NO_ACTIVE_DEVICE_KEY = ""
        const val MUTE_STATE_UNKNOWN = -1
        const val MUTE_STATE_UNMUTED = 0
        const val MUTE_STATE_MUTED = 1
    }
}
