package com.example.smartclick.app.tvconnection

import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.model.TvDevice
import com.example.smartclick.app.domain.model.TvProtocol
import com.example.smartclick.app.domain.model.TvCapability
import com.example.smartclick.app.domain.connection.DriverRegistry
import com.example.smartclick.app.tvconnection.FakeDriver
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    @Test
    fun `getApps returns 30 apps with Netflix and YouTube first and unique ids`() = runTest {
        val controller = FakeTvController()
        val result = controller.getApps()
        assertTrue(result.isSuccess)
        val apps = result.getOrNull() ?: emptyList()
        assertEquals(30, apps.size)
        assertEquals("12", apps[0].id)
        assertEquals("Netflix", apps[0].name)
        assertEquals("837", apps[1].id)
        assertEquals("YouTube", apps[1].name)
        val uniqueIds = apps.map { it.id }.toSet()
        assertEquals(30, uniqueIds.size)
    }

    @Test
    fun `controller supports casting capabilities and castMedia succeeds`() = runTest {
        val controller = FakeTvController()
        assertTrue(controller.capabilities.contains(TvCapability.CAST_IMAGE))
        assertTrue(controller.capabilities.contains(TvCapability.CAST_VIDEO))
        assertTrue(controller.capabilities.contains(TvCapability.CAST_PLAYLIST))
        assertTrue(controller.capabilities.contains(TvCapability.CAST_PLAYBACK))

        val result = controller.castMedia("content://media/external/images/media/1", "image/jpeg", com.example.smartclick.app.domain.model.CastMediaType.PHOTO, "Test Image")
        assertTrue(result.isSuccess)
        assertEquals(com.example.smartclick.app.domain.cast.CastPlaybackState.PLAYING, controller.castPlaybackState.value)
    }

    @Test
    fun `video cast transitions to COMPLETED after duration`() = runTest {
        val controller = FakeTvController().apply {
            scope = backgroundScope
        }
        assertTrue(controller.capabilities.contains(TvCapability.CAST_PLAYBACK))

        val result = controller.castMedia("content://media/external/video/media/1", "video/mp4", com.example.smartclick.app.domain.model.CastMediaType.VIDEO, "Test Video")
        assertTrue(result.isSuccess)
        assertEquals(com.example.smartclick.app.domain.cast.CastPlaybackState.PLAYING, controller.castPlaybackState.value)

        advanceTimeBy(FakeTvController.FAKE_VIDEO_DURATION_MS)
        runCurrent()

        assertEquals(com.example.smartclick.app.domain.cast.CastPlaybackState.COMPLETED, controller.castPlaybackState.value)
    }

    @Test
    fun `video cast respects custom video duration`() = runTest {
        val controller = FakeTvController().apply {
            scope = backgroundScope
        }
        FakeTvDebugFlags.videoDurationMs.set(2000L)
        try {
            val result = controller.castMedia("content://media/external/video/media/1", "video/mp4", com.example.smartclick.app.domain.model.CastMediaType.VIDEO, "Test Video")
            assertTrue(result.isSuccess)
            assertEquals(com.example.smartclick.app.domain.cast.CastPlaybackState.PLAYING, controller.castPlaybackState.value)

            advanceTimeBy(1999L)
            runCurrent()
            assertEquals(com.example.smartclick.app.domain.cast.CastPlaybackState.PLAYING, controller.castPlaybackState.value)

            advanceTimeBy(1L)
            runCurrent()
            assertEquals(com.example.smartclick.app.domain.cast.CastPlaybackState.COMPLETED, controller.castPlaybackState.value)
        } finally {
            FakeTvDebugFlags.videoDurationMs.set(0L)
        }
    }

    @Test
    fun `photo cast does not transition to COMPLETED`() = runTest {
        val controller = FakeTvController()
        val result = controller.castMedia("content://media/external/images/media/1", "image/jpeg", com.example.smartclick.app.domain.model.CastMediaType.PHOTO, "Test Image")
        assertTrue(result.isSuccess)
        assertEquals(com.example.smartclick.app.domain.cast.CastPlaybackState.PLAYING, controller.castPlaybackState.value)

        advanceTimeBy(FakeTvController.FAKE_VIDEO_DURATION_MS)
        runCurrent()

        assertEquals(com.example.smartclick.app.domain.cast.CastPlaybackState.PLAYING, controller.castPlaybackState.value)
    }

    @Test
    fun `fake tv device includes cast capabilities`() = runTest {
        val controller = FakeTvController()
        val device = TvDevice(
            id = "smartclick-fake-tv-debug",
            name = "Fake TV (debug)",
            ipAddress = "127.0.0.1",
            macAddress = "00:00:00:00:00:00",
            protocol = TvProtocol.UNKNOWN,
            capabilities = controller.capabilities
        )
        assertTrue(device.capabilities.contains(TvCapability.CAST_IMAGE))
        assertTrue(device.capabilities.contains(TvCapability.CAST_VIDEO))
    }

    @Test
    fun `driverRegistry returns FakeDriver for UNKNOWN protocol in debug`() = runTest {
        val fakeDriver = FakeDriver()
        val registry = DriverRegistry(setOf(fakeDriver))
        val driver = registry.getDriver(TvProtocol.UNKNOWN)
        assertNotNull(driver)
        assertEquals(TvProtocol.UNKNOWN, driver?.protocol)
        assertTrue(driver is FakeDriver)
    }

    @Test
    fun `castMedia fails when FakeTvDebugFlags failCasts is enabled`() = runTest {
        val controller = FakeTvController()
        FakeTvDebugFlags.failCasts.set(true)
        try {
            val result = controller.castMedia("content://media/external/images/media/1", "image/jpeg", com.example.smartclick.app.domain.model.CastMediaType.PHOTO, "Test Image")
            assertTrue(result.isFailure)
        } finally {
            FakeTvDebugFlags.failCasts.set(false)
        }
    }
}
