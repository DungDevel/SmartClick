package com.example.smartclick.app.features.channels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartclick.app.domain.model.AppLaunchConfig
import com.example.smartclick.app.domain.model.ChannelCategory
import com.example.smartclick.app.domain.model.TvChannel
import com.example.smartclick.app.domain.model.TvDevice
import com.example.smartclick.app.domain.repository.IChannelRegistryRepository
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import com.example.smartclick.app.domain.usecase.InstalledChannelsState
import com.example.smartclick.app.domain.usecase.LaunchAppOnTvUseCase
import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.connection.TvConnectionState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChannelsUiState(
    val selectedTab: ChannelCategory = ChannelCategory.POPULAR,
    val appsState: InstalledChannelsState = InstalledChannelsState.Loading,
    val channels: List<TvChannel> = emptyList(),
    val activeTvName: String? = null,
    val launchSucceeded: Boolean? = null
)

@HiltViewModel
class ChannelsViewModel @Inject constructor(
    private val channelRepository: IChannelRegistryRepository,
    private val activeTvSession: IActiveTvSession,
    private val launchAppOnTvUseCase: LaunchAppOnTvUseCase,
    private val subscriptionRepository: ISubscriptionRepository,
    private val settingsRepository: ISettingsRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(ChannelCategory.POPULAR)
    private val _appsState = MutableStateFlow<InstalledChannelsState>(InstalledChannelsState.Loading)
    private val _launchSucceeded = MutableStateFlow<Boolean?>(null)
    private var appsJob: Job? = null

    init {
        viewModelScope.launch {
            activeTvSession.currentController.drop(1).collect { refreshApps() }
        }
        refreshApps()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val connectionState: StateFlow<TvConnectionState> = activeTvSession.connectionState
    val activeDevice: StateFlow<TvDevice?> = activeTvSession.currentController
        .map { it?.device }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val isPremium: StateFlow<Boolean> = subscriptionRepository.isPremium
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val lastPairedAt: StateFlow<Long> = settingsRepository.settings
        .map { it.lastPairedAt }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ChannelsUiState> = combine(
        _selectedTab,
        _selectedTab.flatMapLatest { tab -> channelRepository.getTvChannels(tab) },
        activeDevice,
        _appsState,
        _launchSucceeded
    ) { tab, channels, device, appsState, launchSucceeded ->
        ChannelsUiState(
            selectedTab = tab,
            appsState = appsState,
            channels = channels,
            activeTvName = device?.name,
            launchSucceeded = launchSucceeded
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChannelsUiState()
    )

    fun onTabSelected(tab: ChannelCategory) {
        _selectedTab.value = tab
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
        appsJob = viewModelScope.launch {
            channelRepository.getSupportedChannels().collect { state ->
                _appsState.value = state
            }
        }
    }

    fun tuneChannel(channelId: String) {
        // TODO(P8): Map to ITvConnectionManager tuneChannel command
    }
}
