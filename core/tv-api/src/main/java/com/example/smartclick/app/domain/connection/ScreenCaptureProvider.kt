package com.example.smartclick.app.domain.connection

enum class ScreenCaptureSupport { SUPPORTED, NEEDS_SETUP, UNSUPPORTED }

enum class ScreenCaptureFailure { UNSUPPORTED, NOT_CONNECTED, NEEDS_SETUP, TIMEOUT, ERROR }

sealed class ScreenCaptureResult {
    data class Success(val bytes: ByteArray, val mimeType: String) : ScreenCaptureResult()
    data class Failure(val reason: ScreenCaptureFailure) : ScreenCaptureResult()
}

interface ScreenCaptureProvider {
    fun support(): ScreenCaptureSupport
    suspend fun capture(): ScreenCaptureResult
}

object UnsupportedScreenCaptureProvider : ScreenCaptureProvider {
    override fun support() = ScreenCaptureSupport.UNSUPPORTED
    override suspend fun capture() = ScreenCaptureResult.Failure(ScreenCaptureFailure.UNSUPPORTED)
}
