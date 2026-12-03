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

data class TvImage(val id: String, val remoteName: String, val sizeBytes: Long, val modifiedAt: Long)

fun isSafeTvImageName(name: String): Boolean =
    name.isNotBlank() && '/' !in name && '\\' !in name && ".." !in name &&
        name.substringAfterLast('.', "").lowercase() in setOf("png", "jpg", "jpeg")

/**
 * TV image access is restricted to Pictures/Screenshots and .png/.jpg/.jpeg files.
 * Implementations must reject user supplied paths, names containing '/' or '..',
 * and must never resolve arbitrary remote paths.
 */
interface TvImageStore {
    fun support(): ScreenCaptureSupport
    suspend fun listImages(): Result<List<TvImage>>
    suspend fun pull(image: TvImage, maxEdgePx: Int? = null): Result<ByteArray>
    suspend fun delete(image: TvImage): Result<Unit>
}

object UnsupportedTvImageStore : TvImageStore {
    override fun support() = ScreenCaptureSupport.UNSUPPORTED
    override suspend fun listImages() = Result.failure<List<TvImage>>(UnsupportedOperationException("UNSUPPORTED"))
    override suspend fun pull(image: TvImage, maxEdgePx: Int?) = Result.failure<ByteArray>(UnsupportedOperationException("UNSUPPORTED"))
    override suspend fun delete(image: TvImage) = Result.failure<Unit>(UnsupportedOperationException("UNSUPPORTED"))
}
