package com.example.smartclick.app.domain.connection

import java.io.IOException

/** ADB credentials passed in memory. Implementations must not persist these values. */
class AdbKeyMaterial(
    val privateKeyPkcs8: ByteArray,
    val publicKeyAuthBytes: ByteArray
)

interface AdbClient {
    suspend fun capturePng(host: String, port: Int, keyMaterial: AdbKeyMaterial): ByteArray
}

interface SdkVersionProvider {
    val sdkInt: Int
}

sealed class AdbClientException(message: String, cause: Throwable? = null) : IOException(message, cause) {
    class Timeout(cause: Throwable? = null) : AdbClientException("ADB request timed out", cause)
    class Unauthorized(cause: Throwable? = null) : AdbClientException("ADB authorization was not granted", cause)
    class UnsupportedSdk : AdbClientException("ADB screenshot capture requires Android 8.0 or later")
}
