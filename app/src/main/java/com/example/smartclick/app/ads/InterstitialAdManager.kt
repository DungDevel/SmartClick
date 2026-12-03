package com.example.smartclick.app.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.example.smartclick.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

enum class InterstitialPlacement { CAST_STOP, VOICE_RESULT, DISCONNECT }

object InterstitialAdManager {
    private const val TAG = "AdsDebug"

    private const val CAST_COOLDOWN_MS = 10 * 60 * 1000L  // 1 lần / 10 phút
    private const val VOICE_EVERY_N = 5                    // 1 lần / 5 phiên voice
    private const val GLOBAL_GAP_MS = 60 * 1000L           // giãn cách chung (đề xuất của mình)
    private const val SHOWING_TIMEOUT_MS = 2 * 60 * 1000L

    private var ad: InterstitialAd? = null
    private var loading = false
    private val showingState = AdShowingState(SHOWING_TIMEOUT_MS)
    private val showingHandler by lazy { Handler(Looper.getMainLooper()) }
    private var showingGeneration = 0
    var lastError: LoadAdError? = null
        private set

    private var lastShownAt: Long? = null
    private var lastCastShownAt: Long? = null
    private var voiceCount = 0
    private var voicePendingAd = false
    private var disconnectShown = false   // 1 lần / phiên sử dụng (đến khi app bị tắt hẳn)

    var debugSkipLimits: Boolean = false

    fun resetDebugState() {
        debugSkipLimits = false
        voiceCount = 0
        voicePendingAd = false
        disconnectShown = false
        lastShownAt = null
        lastCastShownAt = null
        setShowing(false, "debug reset")
    }

    private fun setShowing(showing: Boolean, reason: String) {
        val wasShowing = showingState.isShowing(SystemClock.elapsedRealtime())
        if (showing) showingState.setShowing(SystemClock.elapsedRealtime()) else showingState.reset()
        val isNowShowing = showingState.isShowing(SystemClock.elapsedRealtime())
        if (wasShowing != isNowShowing) Log.d(TAG, "Interstitial showing=$isNowShowing at $reason")
        if (showing) {
            val generation = ++showingGeneration
            showingHandler.postDelayed({
                if (generation == showingGeneration && showingState.isShowing(SystemClock.elapsedRealtime())) {
                    Log.w(TAG, "Interstitial showing flag timed out after ${SHOWING_TIMEOUT_MS}ms; resetting")
                    setShowing(false, "2-minute timeout")
                }
            }, SHOWING_TIMEOUT_MS)
        } else {
            showingGeneration++
        }
    }

    internal var testVoiceCount: Int
        get() = voiceCount
        set(value) { voiceCount = value }

    internal var testVoicePendingAd: Boolean
        get() = voicePendingAd
        set(value) { voicePendingAd = value }

    fun hasAd(): Boolean = ad != null

    fun setPreloadedAd(loaded: InterstitialAd) {
        ad = loaded
        loading = false
        lastError = null
    }

    /** Gọi trên luồng chính. An toàn khi gọi nhiều lần. */
    fun load(context: Context) {
        val appContext = context.applicationContext
        val runLoad = {
            if (ad == null && !loading) {
                loading = true
                Log.d(TAG, "Interstitial load started")
                val startTime = SystemClock.elapsedRealtime()
                InterstitialAd.load(
                    appContext,
                    AdUnitIds.INTERSTITIAL,
                    AdRequest.Builder().build(),
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(loaded: InterstitialAd) {
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "Interstitial loaded in ${duration}ms")
                            ad = loaded
                            loading = false
                            lastError = null
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "Interstitial failed to load after ${duration}ms: code=${error.code}, msg=${error.message}")
                            ad = null
                            loading = false
                            lastError = error
                        }
                    }
                )
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runLoad()
        } else {
            Handler(Looper.getMainLooper()).post(runLoad)
        }
    }

    fun recordSuccessfulVoiceSession() {
        voiceCount++
        if (voiceCount % VOICE_EVERY_N == 0) {
            voicePendingAd = true
        }
    }

    /**
     * Hiện quảng cáo nếu đủ điều kiện. Luôn gọi onFinished đúng một lần
     * (dù có hiện hay không) để nơi gọi làm tiếp việc của mình.
     */
    fun showIfEligible(
        activity: Activity,
        placement: InterstitialPlacement,
        isPremium: Boolean,
        lastPairedAt: Long = 0L,
        onOutcome: (String) -> Unit = {},
        onFinished: () -> Unit = {}
    ) {
        if (isPremium) {
            Log.d(TAG, "Interstitial show blocked: Premium")
            onOutcome("BỊ CHẶN: Premium")
            onFinished()
            return
        }
        if (showingState.isShowing(SystemClock.elapsedRealtime())) {
            Log.d(TAG, "Interstitial show blocked: đang hiện")
            onOutcome("BỊ CHẶN: đang hiện")
            onFinished()
            return
        }
        if (!debugSkipLimits || !BuildConfig.DEBUG) {
            if (AdGuard.shouldSuppress(lastPairedAt)) {
                Log.d(TAG, "Interstitial show blocked: AdGuard")
                onOutcome("BỊ CHẶN: AdGuard")
                onFinished()
                return
            }
        }

        if (!debugSkipLimits || !BuildConfig.DEBUG) {
            val now = SystemClock.elapsedRealtime()
            lastShownAt?.let {
                val diff = now - it
                if (diff < GLOBAL_GAP_MS) {
                    val remaining = (GLOBAL_GAP_MS - diff) / 1000
                    Log.d(TAG, "Interstitial show blocked: Global gap 60s (remaining: ${remaining}s)")
                    onOutcome("BỊ CHẶN: Khoảng cách chung 60s (còn ${remaining}s)")
                    onFinished()
                    return
                }
            }
        }

        val now = SystemClock.elapsedRealtime()
        val eligible = when (placement) {
            InterstitialPlacement.CAST_STOP -> {
                val pass = lastCastShownAt?.let { now - it >= CAST_COOLDOWN_MS } ?: true
                if (!pass) {
                    val remaining = (CAST_COOLDOWN_MS - (now - (lastCastShownAt ?: 0L))) / 1000
                    Log.d(TAG, "Interstitial show blocked: Cast cooldown (remaining: ${remaining.coerceAtLeast(0)}s)")
                    onOutcome("BỊ CHẶN: Cast cooldown (còn ${remaining.coerceAtLeast(0)}s)")
                }
                pass
            }
            InterstitialPlacement.VOICE_RESULT -> {
                val pass = voicePendingAd
                if (!pass) {
                    Log.d(TAG, "Interstitial show blocked: Voice not ready (count=$voiceCount/5, pending=$voicePendingAd)")
                    onOutcome("BỊ CHẶN: Voice chưa đủ ($voiceCount/5 phiên)")
                }
                pass
            }
            InterstitialPlacement.DISCONNECT -> {
                val pass = !disconnectShown
                if (!pass) {
                    Log.d(TAG, "Interstitial show blocked: Disconnect already shown")
                    onOutcome("BỊ CHẶN: Disconnect đã hiện")
                }
                pass
            }
        }

        if (!eligible) {
            onFinished()
            return
        }

        val interstitial = ad
        if (interstitial == null) {
            Log.d(TAG, "Interstitial show blocked: ad not loaded (isLoading=$loading), triggering retry")
            onOutcome("KHÔNG CÓ AD (chưa tải)")
            AdPreloader.tryRetryMissingAds(activity)
            onFinished()
            return
        }

        interstitial.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "Interstitial dismissed")
                setShowing(false, "onAdDismissedFullScreenContent")
                AdPreloader.tryRetryMissingAds(activity)
                if (placement == InterstitialPlacement.VOICE_RESULT) {
                    voicePendingAd = false
                    voiceCount = 0
                }
                onFinished()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.d(TAG, "Interstitial failed to show: code=${error.code}, msg=${error.message}")
                setShowing(false, "onAdFailedToShowFullScreenContent code=${error.code}")
                AdPreloader.tryRetryMissingAds(activity)
                onFinished()
            }

            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "Interstitial showed")
                setShowing(true, "onAdShowedFullScreenContent")
                recordShown()
                onOutcome("ĐÃ HIỆN")
            }
            override fun onAdClicked() {
                Log.d(TAG, "Interstitial clicked")
            }
        }
        markShown(placement)
        setShowing(true, "show() requested")
        ad = null
        Log.d(TAG, "Interstitial show started")
        interstitial.show(activity)
    }

    private fun isEligible(placement: InterstitialPlacement): Boolean {
        if (debugSkipLimits && BuildConfig.DEBUG) return true
        val now = SystemClock.elapsedRealtime()
        lastShownAt?.let { if (now - it < GLOBAL_GAP_MS) return false }

        return when (placement) {
            InterstitialPlacement.CAST_STOP ->
                lastCastShownAt?.let { now - it >= CAST_COOLDOWN_MS } ?: true
            InterstitialPlacement.VOICE_RESULT -> voicePendingAd
            InterstitialPlacement.DISCONNECT -> !disconnectShown
        }
    }

    private fun markShown(placement: InterstitialPlacement) {
        val now = SystemClock.elapsedRealtime()
        lastShownAt = now
        when (placement) {
            InterstitialPlacement.CAST_STOP -> lastCastShownAt = now
            InterstitialPlacement.DISCONNECT -> disconnectShown = true
            InterstitialPlacement.VOICE_RESULT -> Unit
        }
    }

    fun isRecentlyShownOrShowing(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (showingState.isShowing(now)) return true
        lastShownAt?.let { if (now - it < GLOBAL_GAP_MS) return true }
        return false
    }

    fun recordShown() {
        val now = SystemClock.elapsedRealtime()
        lastShownAt = now
    }

    internal fun isShowingForTest(now: Long): Boolean = showingState.isShowing(now)
}

/** Lấy Activity từ Context trong Compose (LocalContext.current). */
fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
