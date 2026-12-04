package com.example.smartclick.app.features.channels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.model.TvDevice
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import com.example.smartclick.app.domain.usecase.GetInstalledAppsUseCase
import com.example.smartclick.app.domain.usecase.InstalledChannelsState
import com.example.smartclick.app.domain.usecase.LaunchAppOnTvUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChannelsUiState(
    val isConnected: Boolean = false,
    val appsState: InstalledChannelsState = InstalledChannelsState.NoActiveDevice,
    val activeTvName: String? = null,
    val launchSucceeded: Boolean? = null
)

@HiltViewModel
class ChannelsViewModel @Inject constructor(
    private val activeTvSession: IActiveTvSession,
    private val getInstalledApps: GetInstalledAppsUseCase,
    private val launchAppOnTvUseCase: LaunchAppOnTvUseCase,
    private val subscriptionRepository: ISubscriptionRepository,
    private val settingsRepository: ISettingsRepository
) : ViewModel() {
    private val _appsState = MutableStateFlow<InstalledChannelsState>(InstalledChannelsState.NoActiveDevice)
    private val _launchSucceeded = MutableStateFlow<Boolean?>(null)
    private var appsJob: Job? = null

    val activeDevice: StateFlow<TvDevice?> = activeTvSession.currentController
        .map { it?.device }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), activeTvSession.currentController.value?.device)

    val isPremium = subscriptionRepository.isPremium
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val lastPairedAt = settingsRepository.settings
        .map { it.lastPairedAt }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val uiState: StateFlow<ChannelsUiState> = kotlinx.coroutines.flow.combine(
        activeTvSession.currentController,
        activeTvSession.connectionState,
        _appsState,
        _launchSucceeded
    ) { controller, connectionState, appsState, launchSucceeded ->
        ChannelsUiState(
            isConnected = controller != null && connectionState is TvConnectionState.Connected,
            appsState = appsState,
            activeTvName = controller?.device?.name,
            launchSucceeded = launchSucceeded
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChannelsUiState(
        isConnected = activeTvSession.currentController.value != null &&
            activeTvSession.connectionState.value is TvConnectionState.Connected,
        appsState = _appsState.value
    ))

    init {
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(activeTvSession.currentController, activeTvSession.connectionState) { controller, state ->
                controller to state
            }.collect { (controller, state) ->
                if (controller != null && state is TvConnectionState.Connected) refreshApps()
                else {
                    appsJob?.cancel()
                    _appsState.value = InstalledChannelsState.NoActiveDevice
                }
            }
        }
    }

    fun launchApp(appId: String) {
        viewModelScope.launch {
            _launchSucceeded.value = null
            _launchSucceeded.value = launchAppOnTvUseCase(appId).isSuccess
        }
    }

    fun retryApps() = refreshApps()

    private fun refreshApps() {
        appsJob?.cancel()
        if (activeTvSession.currentController.value == null) {
            _appsState.value = InstalledChannelsState.NoActiveDevice
            return
        }
        appsJob = viewModelScope.launch { _appsState.value = getInstalledApps() }
    }
}
