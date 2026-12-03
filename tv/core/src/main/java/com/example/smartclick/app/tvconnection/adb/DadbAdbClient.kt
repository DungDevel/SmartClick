package com.example.smartclick.app.tvconnection.adb

import com.example.smartclick.app.domain.connection.AdbClient
import com.example.smartclick.app.domain.connection.AdbClientException
import com.example.smartclick.app.domain.connection.AdbKeyMaterial
import com.example.smartclick.app.domain.connection.SdkVersionProvider
import com.example.smartclick.app.tvconnection.utils.NetworkSecurityUtils
import dadb.AdbAuthException
import dadb.AdbKeyPair
import dadb.AdbTimeoutException
import dadb.Dadb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okio.Buffer
import okio.BufferedSource
import java.io.ByteArrayOutputStream
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DadbAdbClient @Inject constructor(
    private val sdkVersionProvider: SdkVersionProvider,
    private val credentialFactory: AdbCredentialFactory
) : AdbClient {
    override suspend fun capturePng(host: String, port: Int, keyMaterial: AdbKeyMaterial): ByteArray {
        if (sdkVersionProvider.sdkInt < MIN_SUPPORTED_SDK) throw AdbClientException.UnsupportedSdk()
        require(NetworkSecurityUtils.isPrivateLanAddress(host)) { "ADB host must be on a private LAN" }
        require(port in 1..65535) { "Invalid ADB port" }

        return try {
            withTimeout(REQUEST_TIMEOUT_MS) {
                withContext(Dispatchers.IO) {
                    val keyPair = AdbKeyPair(
                        credentialFactory.createPrivateKey(keyMaterial.privateKeyPkcs8),
                        keyMaterial.publicKeyAuthBytes
                    )
                    Dadb.create(
                        host,
                        port,
                        keyPair,
                        CONNECT_TIMEOUT_MS,
                        SOCKET_TIMEOUT_MS
                    ).use { dadb ->
                        dadb.open(SCREENSHOT_DESTINATION).use { stream ->
                            readBoundedPng(stream.source)
                        }
                    }
                }
            }
        } catch (timeout: TimeoutCancellationException) {
            throw AdbClientException.Timeout(timeout)
        } catch (timeout: SocketTimeoutException) {
            throw AdbClientException.Timeout(timeout)
        } catch (unauthorized: AdbAuthException) {
            throw AdbClientException.Unauthorized(unauthorized)
        } catch (timeout: AdbTimeoutException) {
            throw AdbClientException.Timeout(timeout)
        }
    }

    private fun readBoundedPng(source: BufferedSource): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = Buffer()
        var totalBytes = 0L
        while (true) {
            val allowance = (MAX_SCREENSHOT_BYTES + 1L - totalBytes).coerceAtMost(READ_CHUNK_BYTES)
            if (allowance <= 0L) throw IllegalArgumentException("ADB screenshot exceeds 25 MB")
            val read = source.read(buffer, allowance)
            if (read == -1L) break
            totalBytes += read
            if (totalBytes > MAX_SCREENSHOT_BYTES) throw IllegalArgumentException("ADB screenshot exceeds 25 MB")
            output.write(buffer.readByteArray(read))
        }
        return output.toByteArray().also {
            require(PngValidator.isValidPng(it)) { "ADB returned invalid PNG data" }
        }
    }

    companion object {
        const val MIN_SUPPORTED_SDK = 26
        const val SCREENSHOT_DESTINATION = "exec:screencap -p"
        const val MAX_SCREENSHOT_BYTES = 25 * 1024 * 1024
        private const val CONNECT_TIMEOUT_MS = 3_000
        private const val SOCKET_TIMEOUT_MS = 8_000
        private const val REQUEST_TIMEOUT_MS = 12_000L
        private const val READ_CHUNK_BYTES = 8_192L
    }
}

internal object PngValidator {
    private val SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)

    fun isValidPng(bytes: ByteArray): Boolean {
        if (bytes.size < SIGNATURE.size + 12) return false
        if (!SIGNATURE.indices.all { bytes[it] == SIGNATURE[it] }) return false
        var offset = SIGNATURE.size
        while (offset + 12 <= bytes.size) {
            val length = ((bytes[offset].toLong() and 0xff) shl 24) or
                ((bytes[offset + 1].toLong() and 0xff) shl 16) or
                ((bytes[offset + 2].toLong() and 0xff) shl 8) or
                (bytes[offset + 3].toLong() and 0xff)
            val end = offset + 12L + length
            if (end > bytes.size) return false
            val isIend = bytes[offset + 4] == 'I'.code.toByte() &&
                bytes[offset + 5] == 'E'.code.toByte() &&
                bytes[offset + 6] == 'N'.code.toByte() &&
                bytes[offset + 7] == 'D'.code.toByte()
            if (isIend) return length == 0L && end == bytes.size.toLong()
            offset = end.toInt()
        }
        return false
    }
}
