package com.example.smartclick.app.domain.repository

import com.example.smartclick.app.domain.model.AppSettings
import com.example.smartclick.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface ISettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setHapticEnabled(enabled: Boolean)
    suspend fun setLanguageTag(tag: String?)
    suspend fun setOnboardingCompleted(done: Boolean)
    suspend fun setRemoteMode(mode: String)
    suspend fun setLastPairedAt(timestamp: Long)
    suspend fun setLastScanningAppOpenDate(dateStr: String)
    suspend fun setLastExitAt(timestamp: Long)
    suspend fun setScreenshotFormat(format: String)
    suspend fun setScreenshotJpegQuality(quality: String)
    suspend fun setScreenshotAfterCapture(mode: String)
    suspend fun setScreenshotFeedback(enabled: Boolean)
    suspend fun setSlideshowImageSeconds(seconds: Int)
    suspend fun setMuteState(deviceId: String, state: Int)
    suspend fun getMuteState(deviceId: String): Int?
}
