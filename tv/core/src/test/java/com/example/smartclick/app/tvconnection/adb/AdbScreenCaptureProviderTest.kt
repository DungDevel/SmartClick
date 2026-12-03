package com.example.smartclick.app.tvconnection.adb

import com.example.smartclick.app.domain.connection.AdbClient
import com.example.smartclick.app.domain.connection.AdbKeyMaterial
import com.example.smartclick.app.domain.connection.AdbClientException
import com.example.smartclick.app.domain.connection.ScreenCaptureFailure
import com.example.smartclick.app.domain.connection.ScreenCaptureResult
import com.example.smartclick.app.domain.connection.ScreenCaptureSupport
import com.example.smartclick.app.domain.connection.SdkVersionProvider
import com.example.smartclick.app.domain.model.TvDevice
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdbScreenCaptureProviderTest {
    @Test fun api24And25AreUnsupportedWithoutCallingDadb() = runBlocking {
        listOf(24, 25).forEach { sdk ->
            val client = FakeAdbClient()
            val provider = provider(sdk, client)
            assertEquals(ScreenCaptureSupport.UNSUPPORTED, provider.support())
            assertEquals(ScreenCaptureResult.Failure(ScreenCaptureFailure.UNSUPPORTED), provider.capture())
            assertFalse(client.called)
        }
    }

    @Test fun sdk26CaptureReturnsPng() = runBlocking {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0, 0x49, 0x45, 0x4e, 0x44, 0, 0, 0, 0)
        val client = FakeAdbClient(png)
        val result = provider(26, client).capture()
        assertTrue((result as ScreenCaptureResult.Success).bytes.contentEquals(png))
        assertEquals("image/png", result.mimeType)
    }

    @Test fun timeoutIsMapped() = runBlocking {
        val client = object : AdbClient {
            override suspend fun capturePng(host: String, port: Int, keyMaterial: AdbKeyMaterial): ByteArray =
                throw AdbClientException.Timeout()
        }
        assertEquals(ScreenCaptureResult.Failure(ScreenCaptureFailure.TIMEOUT), provider(26, client).capture())
    }

    @Test fun publicHostIsRejectedWithoutCallingAdb() = runBlocking {
        val client = FakeAdbClient()
        val provider = AdbScreenCaptureProvider(
            TvDevice("tv", "TV", "8.8.8.8", "", isPaired = true),
            AdbKeyMaterial(byteArrayOf(1), byteArrayOf(2)),
            client,
            object : SdkVersionProvider { override val sdkInt = 26 }
        )

        assertEquals(ScreenCaptureSupport.UNSUPPORTED, provider.support())
        assertEquals(ScreenCaptureResult.Failure(ScreenCaptureFailure.UNSUPPORTED), provider.capture())
        assertFalse(client.called)
    }

    @Test fun missingKeyNeedsSetupWithoutCallingAdb() = runBlocking {
        val client = FakeAdbClient()
        val provider = AdbScreenCaptureProvider(
            TvDevice("tv", "TV", "192.168.1.20", "", isPaired = true),
            null,
            client,
            object : SdkVersionProvider { override val sdkInt = 26 }
        )

        assertEquals(ScreenCaptureSupport.NEEDS_SETUP, provider.support())
        assertEquals(ScreenCaptureResult.Failure(ScreenCaptureFailure.NEEDS_SETUP), provider.capture())
        assertFalse(client.called)
    }

    private fun provider(sdk: Int, client: AdbClient) = AdbScreenCaptureProvider(
        TvDevice("tv", "TV", "192.168.1.20", "", isPaired = true),
        AdbKeyMaterial(byteArrayOf(1), byteArrayOf(2)),
        client,
        object : SdkVersionProvider { override val sdkInt = sdk }
    )

    private class FakeAdbClient(private val result: ByteArray = byteArrayOf()) : AdbClient {
        var called = false
        override suspend fun capturePng(host: String, port: Int, keyMaterial: AdbKeyMaterial): ByteArray {
            called = true
            return result
        }
    }
}
