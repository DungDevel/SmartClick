package com.example.smartclick.app.data.fake

import com.example.smartclick.app.domain.model.AppSettings
import com.example.smartclick.app.domain.model.ThemeMode
import com.example.smartclick.app.domain.repository.ISettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSettingsRepository(
    initialSettings: AppSettings = AppSettings()
) : ISettingsRepository {
    private val _settings = MutableStateFlow(initialSettings)
    override val settings: Flow<AppSettings> get() = _settings

    val muteMap = mutableMapOf<String, Int>()

    override suspend fun setThemeMode(mode: ThemeMode) {
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    override suspend fun setHapticEnabled(enabled: Boolean) {
        _settings.value = _settings.value.copy(hapticEnabled = enabled)
    }

    override suspend fun setLanguageTag(tag: String?) {
        _settings.value = _settings.value.copy(languageTag = tag)
    }

    override suspend fun setOnboardingCompleted(done: Boolean) {
        _settings.value = _settings.value.copy(onboardingCompleted = done)
    }

    override suspend fun setRemoteMode(mode: String) {
        _settings.value = _settings.value.copy(remoteMode = mode)
    }

    override suspend fun setLastPairedAt(timestamp: Long) {
        _settings.value = _settings.value.copy(lastPairedAt = timestamp)
    }

    override suspend fun setLastScanningAppOpenDate(dateStr: String) {
        _settings.value = _settings.value.copy(lastScanningAppOpenDate = dateStr)
    }

    override suspend fun setLastExitAt(timestamp: Long) {
        _settings.value = _settings.value.copy(lastExitAt = timestamp)
    }

    override suspend fun setScreenshotFormat(format: String) { _settings.value = _settings.value.copy(screenshotFormat = format) }
    override suspend fun setScreenshotJpegQuality(quality: String) { _settings.value = _settings.value.copy(screenshotJpegQuality = quality) }
    override suspend fun setScreenshotAfterCapture(mode: String) { _settings.value = _settings.value.copy(screenshotAfterCapture = mode) }
    override suspend fun setScreenshotFeedback(enabled: Boolean) { _settings.value = _settings.value.copy(screenshotFeedback = enabled) }

    override suspend fun setSlideshowImageSeconds(seconds: Int) { _settings.value = _settings.value.copy(slideshowImageSeconds = seconds) }

    override suspend fun setMuteState(deviceId: String, state: Int) {
        muteMap[deviceId] = state
    }

    override suspend fun getMuteState(deviceId: String): Int? {
        return muteMap[deviceId]
    }
}
