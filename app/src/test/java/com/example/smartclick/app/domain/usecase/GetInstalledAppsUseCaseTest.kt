package com.example.smartclick.app.domain.usecase

import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.connection.ITvController
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.model.TvApp
import com.example.smartclick.app.domain.model.TvCapability
import com.example.smartclick.app.domain.model.TvDevice
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GetInstalledAppsUseCaseTest {
    private fun session(controller: ITvController?): IActiveTvSession = mockk {
        every { currentController } returns MutableStateFlow(controller)
    }

    private fun controller(capabilities: Set<TvCapability> = setOf(TvCapability.INSTALLED_APPS)): ITvController {
        val controller = mockk<ITvController>()
        val device = TvDevice("tv", "TV", "192.168.1.10", "00:00:00:00:00:00")
        every { controller.device } returns device
        every { controller.capabilities } returns capabilities
        every { controller.connectionState } returns MutableStateFlow(TvConnectionState.Connected(device))
        return controller
    }

    @Test fun `no active controller reports no device`() = runTest {
        assertEquals(InstalledChannelsState.NoActiveDevice, GetInstalledAppsUseCase(session(null))())
    }

    @Test fun `connected controller without listing capability is unsupported`() = runTest {
        assertEquals(InstalledChannelsState.NotSupported, GetInstalledAppsUseCase(session(controller(emptySet())))())
    }

    @Test fun `supported controller returns real installed apps`() = runTest {
        val controller = controller()
        coEvery { controller.getApps() } returns Result.success(listOf(TvApp("app.id", "Real app")))
        val result = GetInstalledAppsUseCase(session(controller))()
        assertEquals(listOf("Real app"), (result as InstalledChannelsState.Success).apps.map { it.appName })
        assertEquals("app.id", result.apps.single().appId)
    }

    @Test fun `unsupported controller method is reported honestly`() = runTest {
        val controller = controller()
        coEvery { controller.getApps() } returns Result.failure(UnsupportedOperationException())
        assertEquals(InstalledChannelsState.NotSupported, GetInstalledAppsUseCase(session(controller))())
    }

    @Test fun `disconnected active controller reports lost connection`() = runTest {
        val controller = controller()
        every { controller.connectionState } returns MutableStateFlow(TvConnectionState.Idle)
        val result = GetInstalledAppsUseCase(session(controller))()
        assertEquals(ErrorReason.LOST_CONNECTION, (result as InstalledChannelsState.Error).reason)
    }
}
