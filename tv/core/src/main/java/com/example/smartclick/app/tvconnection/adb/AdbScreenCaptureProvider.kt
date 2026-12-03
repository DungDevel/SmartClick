package com.example.smartclick.app.tvconnection.adb

import com.example.smartclick.app.domain.connection.AdbClient
import com.example.smartclick.app.domain.connection.AdbClientException
import com.example.smartclick.app.domain.connection.AdbKeyMaterial
import com.example.smartclick.app.domain.connection.ScreenCaptureFailure
import com.example.smartclick.app.domain.connection.ScreenCaptureProvider
import com.example.smartclick.app.domain.connection.ScreenCaptureResult
import com.example.smartclick.app.domain.connection.ScreenCaptureSupport
import com.example.smartclick.app.domain.connection.SdkVersionProvider
import com.example.smartclick.app.domain.model.TvDevice
import com.example.smartclick.app.tvconnection.utils.NetworkSecurityUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.net.SocketTimeoutException

class AdbScreenCaptureProvider(
    private val device: TvDevice,
    private val keyMaterial: AdbKeyMaterial?,
    private val adbClient: AdbClient,
    private val sdkVersionProvider: SdkVersionProvider
) : ScreenCaptureProvider {
    override fun support(): ScreenCaptureSupport = when {
        sdkVersionProvider.sdkInt < DadbAdbClient.MIN_SUPPORTED_SDK -> ScreenCaptureSupport.UNSUPPORTED
        !NetworkSecurityUtils.isPrivateLanAddress(device.ipAddress) -> ScreenCaptureSupport.UNSUPPORTED
        keyMaterial == null -> ScreenCaptureSupport.NEEDS_SETUP
        else -> ScreenCaptureSupport.SUPPORTED
    }

    override suspend fun capture(): ScreenCaptureResult {
        if (sdkVersionProvider.sdkInt < DadbAdbClient.MIN_SUPPORTED_SDK) {
            return ScreenCaptureResult.Failure(ScreenCaptureFailure.UNSUPPORTED)
        }
        if (!NetworkSecurityUtils.isPrivateLanAddress(device.ipAddress)) {
            return ScreenCaptureResult.Failure(ScreenCaptureFailure.UNSUPPORTED)
        }
        val keyMaterial = keyMaterial ?: return ScreenCaptureResult.Failure(ScreenCaptureFailure.NEEDS_SETUP)
        return try {
            val bytes = withTimeout(PROVIDER_TIMEOUT_MS) {
                withContext(Dispatchers.IO) { adbClient.capturePng(device.ipAddress, ADB_PORT, keyMaterial) }
            }
            ScreenCaptureResult.Success(bytes, "image/png")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: AdbClientException.Timeout) {
            ScreenCaptureResult.Failure(ScreenCaptureFailure.TIMEOUT)
        } catch (_: SocketTimeoutException) {
            ScreenCaptureResult.Failure(ScreenCaptureFailure.TIMEOUT)
        } catch (_: TimeoutCancellationException) {
            ScreenCaptureResult.Failure(ScreenCaptureFailure.TIMEOUT)
        } catch (_: AdbClientException.Unauthorized) {
            ScreenCaptureResult.Failure(ScreenCaptureFailure.NEEDS_SETUP)
        } catch (_: Exception) {
            ScreenCaptureResult.Failure(ScreenCaptureFailure.ERROR)
        }
    }

    companion object {
        const val ADB_PORT = 5555
        const val MIN_SUPPORTED_SDK = 26
        private const val PROVIDER_TIMEOUT_MS = 13_000L
    }
}
