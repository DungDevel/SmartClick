package com.example.smartclick.app.domain.connection

/** Optional build-variant override for screenshot capture. Release uses the no-op implementation. */
interface DebugScreenCaptureOverride {
    fun providerOrNull(): ScreenCaptureProvider?
    val enabled: Boolean
    val blackImage: Boolean
    fun setBlackImage(enabled: Boolean)
}
