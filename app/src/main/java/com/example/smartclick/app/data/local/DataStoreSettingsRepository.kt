package com.example.smartclick.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.smartclick.app.domain.model.AppSettings
import com.example.smartclick.app.domain.model.ThemeMode
import com.example.smartclick.app.domain.repository.ISettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : ISettingsRepository {

    private val muteStateStore = MuteStateStore(context.dataStore)

    private object PreferencesKeys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HAPTIC_ENABLED = booleanPreferencesKey("haptic_enabled")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val REMOTE_MODE = stringPreferencesKey("remote_mode")
        val LAST_PAIRED_AT = longPreferencesKey("last_paired_at")
        val LAST_SCANNING_APP_OPEN_DATE = stringPreferencesKey("last_scanning_app_open_date")
        val LAST_EXIT_AT = longPreferencesKey("last_exit_at")
        val SCREENSHOT_FORMAT = stringPreferencesKey("screenshot_format")
        val SCREENSHOT_JPEG_QUALITY = stringPreferencesKey("screenshot_jpeg_quality")
        val SCREENSHOT_AFTER_CAPTURE = stringPreferencesKey("screenshot_after_capture")
        val SCREENSHOT_FEEDBACK = booleanPreferencesKey("screenshot_feedback")
        val SLIDESHOW_IMAGE_SECONDS = intPreferencesKey("slideshow_image_seconds")
    }

    override val settings: Flow<AppSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val themeModeString = preferences[PreferencesKeys.THEME_MODE] ?: ThemeMode.SYSTEM.name
            val themeMode = try {
                ThemeMode.valueOf(themeModeString)
            } catch (e: Exception) {
                ThemeMode.SYSTEM
            }

            AppSettings(
                themeMode = themeMode,
                hapticEnabled = preferences[PreferencesKeys.HAPTIC_ENABLED] ?: true,
                languageTag = preferences[PreferencesKeys.LANGUAGE_TAG],
                onboardingCompleted = preferences[PreferencesKeys.ONBOARDING_COMPLETED] ?: false,
                remoteMode = preferences[PreferencesKeys.REMOTE_MODE] ?: "DPAD",
                lastPairedAt = preferences[PreferencesKeys.LAST_PAIRED_AT] ?: 0L,
                lastScanningAppOpenDate = preferences[PreferencesKeys.LAST_SCANNING_APP_OPEN_DATE] ?: "",
                lastExitAt = preferences[PreferencesKeys.LAST_EXIT_AT] ?: 0L,
                screenshotFormat = preferences[PreferencesKeys.SCREENSHOT_FORMAT] ?: "PNG",
                screenshotJpegQuality = preferences[PreferencesKeys.SCREENSHOT_JPEG_QUALITY] ?: "HIGH",
                screenshotAfterCapture = preferences[PreferencesKeys.SCREENSHOT_AFTER_CAPTURE] ?: "ASK",
                screenshotFeedback = preferences[PreferencesKeys.SCREENSHOT_FEEDBACK] ?: true,
                slideshowImageSeconds = preferences[PreferencesKeys.SLIDESHOW_IMAGE_SECONDS] ?: 5
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.THEME_MODE] = mode.name
        }
    }

    override suspend fun setHapticEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.HAPTIC_ENABLED] = enabled
        }
    }

    override suspend fun setLanguageTag(tag: String?) {
        context.dataStore.edit { preferences ->
            if (tag == null) {
                preferences.remove(PreferencesKeys.LANGUAGE_TAG)
            } else {
                preferences[PreferencesKeys.LANGUAGE_TAG] = tag
            }
        }
    }

    override suspend fun setOnboardingCompleted(done: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ONBOARDING_COMPLETED] = done
        }
    }

    override suspend fun setRemoteMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.REMOTE_MODE] = mode
        }
    }

    override suspend fun setLastPairedAt(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_PAIRED_AT] = timestamp
        }
    }

    override suspend fun setLastScanningAppOpenDate(dateStr: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_SCANNING_APP_OPEN_DATE] = dateStr
        }
    }

    override suspend fun setLastExitAt(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_EXIT_AT] = timestamp
        }
    }

    override suspend fun setScreenshotFormat(format: String) { context.dataStore.edit { it[PreferencesKeys.SCREENSHOT_FORMAT] = format } }
    override suspend fun setScreenshotJpegQuality(quality: String) { context.dataStore.edit { it[PreferencesKeys.SCREENSHOT_JPEG_QUALITY] = quality } }
    override suspend fun setScreenshotAfterCapture(mode: String) { context.dataStore.edit { it[PreferencesKeys.SCREENSHOT_AFTER_CAPTURE] = mode } }
    override suspend fun setScreenshotFeedback(enabled: Boolean) { context.dataStore.edit { it[PreferencesKeys.SCREENSHOT_FEEDBACK] = enabled } }

    override suspend fun setSlideshowImageSeconds(seconds: Int) { context.dataStore.edit { it[PreferencesKeys.SLIDESHOW_IMAGE_SECONDS] = seconds } }

    override suspend fun setMuteState(deviceId: String, state: Int) {
        muteStateStore.setMuteState(deviceId, state)
    }

    override suspend fun getMuteState(deviceId: String): Int? {
        return muteStateStore.getMuteState(deviceId)
    }
}
