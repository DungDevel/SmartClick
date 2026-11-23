package com.example.smartclick.app.features.settings

import android.app.Activity
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartclick.BuildConfig
import com.example.smartclick.app.ads.AppOpenAdManager
import com.example.smartclick.app.ads.InterstitialAdManager
import com.example.smartclick.app.ads.InterstitialPlacement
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
    val voiceCount: Int = 0,
    val voicePendingAd: Boolean = false,
    val disconnectShown: Boolean = false,
    val lastPairedAt: Long = 0L,
    val lastScanningAppOpenDate: String = "",
    val lastExitAt: Long = 0L,
    val skipLimits: Boolean = false,
    val lastActionResult: String = "Chưa có hành động nào được kiểm thử."
)

@HiltViewModel
class AdsTestViewModel @Inject constructor(
    private val settingsRepository: ISettingsRepository,
    private val subscriptionRepository: ISubscriptionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdsTestUiState())
    val uiState: StateFlow<AdsTestUiState> = _uiState.asStateFlow()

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
            val state = uiState.value
            if (state.isPremium) {
                val msg = "App Open (Scanning found): Bị chặn vì Premium đang bật."
                Log.d("AdsDebug", msg)
                _uiState.update { it.copy(lastActionResult = msg) }
                return@launch
            }
            if (!state.skipLimits) {
                val todayStr = DateFormat.format("yyyyMMdd", Calendar.getInstance()).toString()
                if (state.lastScanningAppOpenDate == todayStr) {
                    val msg = "App Open (Scanning found): Bị chặn vì giới hạn 1 lần/ngày (đã hiện hôm nay)."
                    Log.d("AdsDebug", msg)
                    _uiState.update { it.copy(lastActionResult = msg) }
                    return@launch
                }
                if (com.example.smartclick.app.ads.AdGuard.shouldSuppress(state.lastPairedAt)) {
                    val msg = "App Open (Scanning found): Bị chặn vì AdGuard grace period (trong vòng 60s sau ghép nối)."
                    Log.d("AdsDebug", msg)
                    _uiState.update { it.copy(lastActionResult = msg) }
                    return@launch
                }
                if (InterstitialAdManager.isRecentlyShownOrShowing()) {
                    val msg = "App Open (Scanning found): Bị chặn vì khoảng cách chung 60s (quảng cáo vừa hiện)."
                    Log.d("AdsDebug", msg)
                    _uiState.update { it.copy(lastActionResult = msg) }
                    return@launch
                }
            }
            if (!AppOpenAdManager.hasAd()) {
                val msg = "App Open (Scanning found): Bị chặn vì ad chưa tải xong (chưa sẵn sàng)."
                Log.d("AdsDebug", msg)
                com.example.smartclick.app.ads.AdPreloader.tryRetryMissingAds(activity)
                _uiState.update { it.copy(lastActionResult = msg) }
                return@launch
            }

            val shown = AppOpenAdManager.showOnScanningIfEligible(activity, settingsRepository, subscriptionRepository)
            val msg = if (shown) "App Open (Scanning found): Đã hiển thị thành công." else "App Open (Scanning found): Không hiển thị (điều kiện chưa thỏa hoặc ad lỗi)."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg) }
        }
    }

    fun testAppOpenScanningNotFound() {
        val msg = "Scanning (NotFound): Trạng thái không tìm thấy TV -> Gọi luồng không tìm thấy (onFail) -> App Open KHÔNG được kích hoạt / hiển thị (Đúng thiết kế)."
        Log.d("AdsDebug", msg)
        _uiState.update { it.copy(lastActionResult = msg) }
    }

    fun testInterstitialCastStop(activity: Activity) {
        val state = uiState.value
        if (state.isPremium) {
            val msg = "Interstitial (Cast stop): Bị chặn vì Premium đang bật."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg) }
            return
        }
        if (!state.skipLimits) {
            if (com.example.smartclick.app.ads.AdGuard.shouldSuppress(state.lastPairedAt)) {
                val msg = "Interstitial (Cast stop): Bị chặn vì AdGuard grace period."
                Log.d("AdsDebug", msg)
                _uiState.update { it.copy(lastActionResult = msg) }
                return
            }
            if (InterstitialAdManager.isRecentlyShownOrShowing()) {
                val msg = "Interstitial (Cast stop): Bị chặn vì khoảng cách chung 60s."
                Log.d("AdsDebug", msg)
                _uiState.update { it.copy(lastActionResult = msg) }
                return
            }
        }
        if (!InterstitialAdManager.hasAd()) {
            val msg = "Interstitial (Cast stop): Bị chặn vì ad chưa tải."
            Log.d("AdsDebug", msg)
            com.example.smartclick.app.ads.AdPreloader.tryRetryMissingAds(activity)
            _uiState.update { it.copy(lastActionResult = msg) }
            return
        }

        InterstitialAdManager.showIfEligible(activity, InterstitialPlacement.CAST_STOP, state.isPremium, state.lastPairedAt) {
            val msg = "Interstitial (Cast stop): Đã gọi / hoàn tất."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg) }
        }
    }

    fun testInterstitialVoiceResult(activity: Activity) {
        val state = uiState.value
        if (state.isPremium) {
            val msg = "Interstitial (Voice result): Bị chặn vì Premium."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg) }
            return
        }
        if (!state.skipLimits && !state.voicePendingAd) {
            val msg = "Interstitial (Voice result): Bị chặn vì chưa phải phiên thứ 5 (số phiên hiện tại: ${state.voiceCount}/5)."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg) }
            return
        }
        if (!InterstitialAdManager.hasAd()) {
            val msg = "Interstitial (Voice result): Bị chặn vì ad chưa tải."
            Log.d("AdsDebug", msg)
            com.example.smartclick.app.ads.AdPreloader.tryRetryMissingAds(activity)
            _uiState.update { it.copy(lastActionResult = msg) }
            return
        }

        InterstitialAdManager.showIfEligible(activity, InterstitialPlacement.VOICE_RESULT, state.isPremium, state.lastPairedAt) {
            val msg = "Interstitial (Voice result): Đã gọi / hoàn tất."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg) }
        }
    }

    fun testInterstitialDisconnect(activity: Activity) {
        val state = uiState.value
        if (state.isPremium) {
            val msg = "Interstitial (Disconnect): Bị chặn vì Premium."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg) }
            return
        }
        if (!InterstitialAdManager.hasAd()) {
            val msg = "Interstitial (Disconnect): Bị chặn vì ad chưa tải."
            Log.d("AdsDebug", msg)
            com.example.smartclick.app.ads.AdPreloader.tryRetryMissingAds(activity)
            _uiState.update { it.copy(lastActionResult = msg) }
            return
        }

        InterstitialAdManager.showIfEligible(activity, InterstitialPlacement.DISCONNECT, state.isPremium, state.lastPairedAt) {
            val msg = "Interstitial (Disconnect): Đã gọi / hoàn tất."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg) }
        }
    }

    fun testAppOpenColdStart(activity: Activity) {
        viewModelScope.launch {
            val state = uiState.value
            if (state.isPremium) {
                val msg = "App Open (Cold Start): Bị chặn vì Premium."
                Log.d("AdsDebug", msg)
                _uiState.update { it.copy(lastActionResult = msg) }
                return@launch
            }
            if (!state.skipLimits) {
                val bgDuration = System.currentTimeMillis() - state.lastExitAt
                if (state.lastExitAt <= 0L || bgDuration < 10000L) {
                    val msg = "App Open (Cold Start): Bị chặn vì thời gian background chưa đủ (cần >= 10s, hiện tại: ${bgDuration / 1000}s)."
                    Log.d("AdsDebug", msg)
                    _uiState.update { it.copy(lastActionResult = msg) }
                    return@launch
                }
            }
            val shown = AppOpenAdManager.tryShowColdStartReopen(activity, settingsRepository, subscriptionRepository)
            val msg = if (shown) "App Open (Cold Start): Đã hiển thị thành công." else "App Open (Cold Start): Không hiển thị (ad chưa sẵn sàng hoặc điều kiện không thỏa)."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg) }
        }
    }

    fun resetAdsState() {
        viewModelScope.launch {
            InterstitialAdManager.resetDebugState()
            AppOpenAdManager.resetDebugState()
            settingsRepository.setLastScanningAppOpenDate("")
            settingsRepository.setLastExitAt(0L)
            val msg = "Đã reset toàn bộ trạng thái quảng cáo và bộ đếm (debug) (giữ nguyên lastPairedAt cho chức năng ghép nối)."
            Log.d("AdsDebug", msg)
            _uiState.update { it.copy(lastActionResult = msg, skipLimits = false) }
        }
    }
}
