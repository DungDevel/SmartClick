package com.example.smartclick.app.tvconnection

import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.model.TvDevice
import com.example.smartclick.app.domain.model.TvProtocol
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeTvControllerTest {
    @Test
    fun `connect immediately reports connected fake device`() = runTest {
        val controller = FakeTvController()
        val device = TvDevice(
            id = "smartclick-fake-tv-debug",
            name = "Fake TV (debug)",
            ipAddress = "127.0.0.1",
            macAddress = "00:00:00:00:00:00",
            protocol = TvProtocol.UNKNOWN
        )

        assertTrue(controller.connect(device).isSuccess)
        assertEquals(device, controller.device)
        assertEquals(TvConnectionState.Connected(device), controller.connectionState.value)
    }
}
