package com.example.smartclick.app.features.settings

import android.app.Activity
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import com.example.smartclick.BuildConfig
import com.example.smartclick.app.ads.AdPreloader
import com.example.smartclick.app.ads.AdUnitIds
import com.example.smartclick.app.ads.AppOpenAdManager
import com.example.smartclick.app.ads.InterstitialAdManager
import com.example.smartclick.app.ads.InterstitialPlacement
import com.example.smartclick.app.domain.model.AppLaunchConfig
import com.example.smartclick.app.domain.connection.AdbClient
import com.example.smartclick.app.domain.connection.DebugScreenCaptureOverride
import com.example.smartclick.app.domain.connection.SdkVersionProvider
import com.example.smartclick.app.tvconnection.adb.AdbCredentialFactory
import com.example.smartclick.app.domain.usecase.InstalledChannelsState
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import android.text.format.DateFormat
import java.util.Calendar
import javax.inject.Inject

data class AdsTestUiState(
    val isPremium: Boolean = false,
    val appOpenReady: Boolean = false,
    val interstitialReady: Boolean = false,
    val nativeAppsReady: Boolean = false,
    val nativeCastReady: Boolean = false,
    val previewAppCount: Int = 9,
    val voiceCount: Int = 0,
    val voicePendingAd: Boolean = false,
    val disconnectShown: Boolean = false,
    val lastPairedAt: Long = 0L,
    val lastScanningAppOpenDate: String = "",
    val lastExitAt: Long = 0L,
    val skipLimits: Boolean = false,
    val lastActionResult: String = "Chưa có hành động nào được kiểm thử.",
    val adbTestResult: String = ""
)

@HiltViewModel
class AdsTestViewModel @Inject constructor(
    private val settingsRepository: ISettingsRepository,
    private val subscriptionRepository: ISubscriptionRepository,
    private val adbClient: AdbClient,
    private val adbCredentialFactory: AdbCredentialFactory,
    private val sdkVersionProvider: SdkVersionProvider,
    private val fakeScreenshot: DebugScreenCaptureOverride
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdsTestUiState())
    val uiState: StateFlow<AdsTestUiState> = _uiState.asStateFlow()

    fun testAdbTarget(target: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(adbTestResult = "…") }
            try {
                if (sdkVersionProvider.sdkInt < 26) error("Unsupported Android API")
                val host = target.trim().substringBefore(':')
                val port = target.trim().substringAfter(':', "5555").toInt()
                val keyMaterial = adbCredentialFactory.keyMaterial(adbCredentialFactory.createCredentials())!!
                val png = adbClient.capturePng(host, port, keyMaterial)
                _uiState.update { it.copy(adbTestResult = "OK · ${png.size} bytes PNG") }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update { it.copy(adbTestResult = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    fun setFakeScreenshotBlack(enabled: Boolean) = fakeScreenshot.setBlackImage(enabled)
    val fakeScreenshotEnabled: Boolean get() = fakeScreenshot.enabled
    val fakeScreenshotBlack: Boolean get() = fakeScreenshot.blackImage

    init {
        viewModelScope.launch {
            launch {
                subscriptionRepository.isPremium.collect { premium ->
                    _uiState.update { it.copy(isPremium = premium) }
                }
            }
            launch {
                settingsRepository.settings.collect { settings ->
                    _uiState.update {
                        it.copy(
                            lastPairedAt = settings.lastPairedAt,
                            lastScanningAppOpenDate = settings.lastScanningAppOpenDate,
                            lastExitAt = settings.lastExitAt
                        )
                    }
                }
            }
            while (true) {
                _uiState.update {
                    it.copy(
                        appOpenReady = AppOpenAdManager.hasAd(),
                        interstitialReady = InterstitialAdManager.hasAd(),
                        nativeAppsReady = AdPreloader.hasNativeAd(AdUnitIds.NATIVE_APPS),
                        nativeCastReady = AdPreloader.hasNativeAd(AdUnitIds.NATIVE_CAST),
                        voiceCount = InterstitialAdManager.testVoiceCount,
                        voicePendingAd = InterstitialAdManager.testVoicePendingAd,
                        skipLimits = AppOpenAdManager.debugSkipLimits
                    )
                }
                kotlinx.coroutines.delay(500L)
            }
        }
    }

    fun toggleSkipLimits(skip: Boolean) {
        if (!BuildConfig.DEBUG) return
        AppOpenAdManager.debugSkipLimits = skip
        InterstitialAdManager.debugSkipLimits = skip
        _uiState.update { it.copy(skipLimits = skip) }
        Log.d("AdsDebug", "Skip limits toggled: $skip")
    }

    fun recordVoiceSession() {
        InterstitialAdManager.recordSuccessfulVoiceSession()
        val count = InterstitialAdManager.testVoiceCount
        val pending = InterstitialAdManager.testVoicePendingAd
        val msg = "Đã ghi nhận +1 phiên Voice hoàn tất. Tổng số phiên: $count/5, Pending ad: $pending"
        Log.d("AdsDebug", msg)
        _uiState.update { it.copy(lastActionResult = msg) }
    }

    fun testAppOpenScanningFound(activity: Activity) {
        viewModelScope.launch {
            AppOpenAdManager.showOnScanningIfEligible(
                activity,
                settingsRepository,
                subscriptionRepository,
                onOutcome = { outcome ->
                    val msg = "App Open (Scanning found): $outcome"
                    Log.d("AdsDebug", msg)
                    _uiState.update { it.copy(lastActionResult = msg) }
                }
            )
        }
    }

    fun testAppOpenScanningNotFound() {
        val msg = "App Open (Scanning NotFound): BỊ CHẶN: Không tìm thấy TV (đúng thiết kế)"
        Log.d("AdsDebug", msg)
        _uiState.update { it.copy(lastActionResult = msg) }
    }

    fun testInterstitialCastStop(activity: Activity) {
        val state = uiState.value
        InterstitialAdManager.showIfEligible(
            activity,
            InterstitialPlacement.CAST_STOP,
            state.isPremium,
            state.lastPairedAt,
            onOutcome = { outcome ->
                val msg = "Interstitial (Cast stop): $outcome"
                Log.d("AdsDebug", msg)
                _uiState.update { it.copy(lastActionResult = msg) }
            }
        )
    }

    fun testInterstitialVoiceResult(activity: Activity) {
        val state = uiState.value
        InterstitialAdManager.showIfEligible(
            activity,
            InterstitialPlacement.VOICE_RESULT,
            state.isPremium,
            state.lastPairedAt,
            onOutcome = { outcome ->
                val msg = "Interstitial (Voice result): $outcome"
                Log.d("AdsDebug", msg)
                _uiState.update { it.copy(lastActionResult = msg) }
            }
        )
    }

    fun testInterstitialDisconnect(activity: Activity) {
        val state = uiState.value
        InterstitialAdManager.showIfEligible(
            activity,
            InterstitialPlacement.DISCONNECT,
            state.isPremium,
            state.lastPairedAt,
            onOutcome = { outcome ->
                val msg = "Interstitial (Disconnect): $outcome"
                Log.d("AdsDebug", msg)
                _uiState.update { it.copy(lastActionResult = msg) }
            }
        )
    }

    fun testAppOpenColdStart(activity: Activity) {
        viewModelScope.launch {
            AppOpenAdManager.tryShowColdStartReopen(
                activity,
                settingsRepository,
                subscriptionRepository,
                onOutcome = { outcome ->
                    val msg = "App Open (Cold Start): $outcome"
                    Log.d("AdsDebug", msg)
                    _uiState.update { it.copy(lastActionResult = msg) }
                }
            )
        }
    }

    fun reloadAds(context: android.content.Context) {
        val appOpenReady = AppOpenAdManager.hasAd()
        val interstitialReady = InterstitialAdManager.hasAd()
        val appOpenError = AppOpenAdManager.lastError
        val interstitialError = InterstitialAdManager.lastError

        val msg = when {
            appOpenError != null -> "lỗi (${appOpenError.code}, ${appOpenError.message})"
            interstitialError != null -> "lỗi (${interstitialError.code}, ${interstitialError.message})"
            appOpenReady && interstitialReady -> "đang tải sẵn (không gửi trùng)"
            else -> {
                if (BuildConfig.DEBUG) {
                    com.example.smartclick.app.ads.AdPreloader.tryRetryMissingAds(context, force = true)
                } else {
                    com.example.smartclick.app.ads.AdPreloader.tryRetryMissingAds(context, false)
                }
                "bắt đầu tải"
            }
        }
        Log.d("AdsDebug", msg)
        _uiState.update { it.copy(lastActionResult = msg) }
    }

    fun reloadNativeAds(context: android.content.Context) {
        AdPreloader.tryRetryMissingAds(context, force = true)
        val msg = "Đã yêu cầu tải lại Native Ads ngay."
        Log.d("AdsDebug", msg)
        _uiState.update { it.copy(lastActionResult = msg) }
    }

    fun setPreviewAppCount(count: Int) {
        _uiState.update { it.copy(previewAppCount = count) }
    }

    fun getPreviewAppsState(): InstalledChannelsState {
        val count = _uiState.value.previewAppCount
        if (count == 0) return InstalledChannelsState.Empty
        val list = (1..count).map { i ->
            AppLaunchConfig(appId = "${(i % 6) + 1}", appName = "App $i", packageName = "com.app.$i")
        }
        return InstalledChannelsState.Success(list)
    }

    fun simulateExit15s() {
        viewModelScope.launch {
            val simulatedExit = System.currentTimeMillis() - 15_000L
            settingsRepository.setLastExitAt(simulatedExit)
            val msg = "Đã giả lập rời app 15s trước."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg, lastExitAt = simulatedExit) }
        }
    }

    fun resetAdsState() {
        viewModelScope.launch {
            InterstitialAdManager.resetDebugState()
            AppOpenAdManager.resetDebugState()
            settingsRepository.setLastScanningAppOpenDate("")
            // Do not reset lastExitAt to 0 per requirement 5c ("nút Reset KHÔNG được đặt lastExitAt về 0 trừ khi báo rõ")
            val msg = "Đã reset trạng thái quảng cáo và bộ đếm (debug) (giữ nguyên lastPairedAt và lastExitAt)."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg, skipLimits = false) }
        }
    }
}
