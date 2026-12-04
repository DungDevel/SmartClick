package com.example.smartclick.app.features.channels

import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.connection.ITvController
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.model.AppSettings
import com.example.smartclick.app.domain.model.TvDevice
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import com.example.smartclick.app.domain.usecase.GetInstalledAppsUseCase
import com.example.smartclick.app.domain.usecase.InstalledChannelsState
import com.example.smartclick.app.domain.usecase.LaunchAppOnTvUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChannelsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val controllerFlow = MutableStateFlow<ITvController?>(null)
    private val connectionFlow = MutableStateFlow<TvConnectionState>(TvConnectionState.Idle)
    private val session = mockk<IActiveTvSession>()
    private val appsUseCase = mockk<GetInstalledAppsUseCase>()
    private lateinit var viewModel: ChannelsViewModel

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { session.currentController } returns controllerFlow
        every { session.connectionState } returns connectionFlow
        val subscription = mockk<ISubscriptionRepository>()
        every { subscription.isPremium } returns flowOf(false)
        val settings = mockk<ISettingsRepository>()
        every { settings.settings } returns flowOf(AppSettings())
        viewModel = ChannelsViewModel(session, appsUseCase, mockk<LaunchAppOnTvUseCase>(), subscription, settings)
    }

    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun `no connection displays no device state`() = runTest(dispatcher) {
        val collecting = backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isConnected)
        assertEquals(InstalledChannelsState.NoActiveDevice, viewModel.uiState.value.appsState)
        collecting.cancel()
    }

    @Test fun `connected controller without support displays unsupported state`() = runTest(dispatcher) {
        val tv = mockk<ITvController>()
        every { tv.device } returns device()
        coEvery { appsUseCase() } returns InstalledChannelsState.NotSupported
        val collecting = backgroundScope.launch { viewModel.uiState.collect() }
        controllerFlow.value = tv
        connectionFlow.value = TvConnectionState.Connected(device())
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isConnected)
        assertEquals(InstalledChannelsState.NotSupported, viewModel.uiState.value.appsState)
        collecting.cancel()
    }

    @Test fun `connected controller displays apps returned by controller`() = runTest(dispatcher) {
        val tv = mockk<ITvController>()
        every { tv.device } returns device()
        val state = InstalledChannelsState.Success(listOf(com.example.smartclick.app.domain.model.AppLaunchConfig("real.id", "Real app")))
        coEvery { appsUseCase() } returns state
        val collecting = backgroundScope.launch { viewModel.uiState.collect() }
        controllerFlow.value = tv
        connectionFlow.value = TvConnectionState.Connected(device())
        advanceUntilIdle()
        assertEquals(state, viewModel.uiState.value.appsState)
        collecting.cancel()
    }

    @Test fun `connection changes update state without recreating view model`() = runTest(dispatcher) {
        val tv = mockk<ITvController>()
        every { tv.device } returns device()
        coEvery { appsUseCase() } returns InstalledChannelsState.NotSupported
        val collecting = backgroundScope.launch { viewModel.uiState.collect() }
        controllerFlow.value = tv
        connectionFlow.value = TvConnectionState.Connected(device())
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isConnected)
        controllerFlow.value = null
        connectionFlow.value = TvConnectionState.Idle
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isConnected)
        assertEquals(InstalledChannelsState.NoActiveDevice, viewModel.uiState.value.appsState)
        collecting.cancel()
    }

    private fun device() = TvDevice("tv", "TV", "192.168.1.10", "00:00:00:00:00:00")
}
