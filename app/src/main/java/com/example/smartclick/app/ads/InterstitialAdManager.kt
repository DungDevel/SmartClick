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

    private var ad: InterstitialAd? = null
    private var loading = false
    private var isShowing = false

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
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "Interstitial failed to load after ${duration}ms: code=${error.code}, msg=${error.message}")
                            ad = null
                            loading = false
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
        onFinished: () -> Unit = {}
    ) {
        if (isPremium || isShowing) { onFinished(); return }
        if (!debugSkipLimits || !BuildConfig.DEBUG) {
            if (AdGuard.shouldSuppress(lastPairedAt)) { onFinished(); return }
        }

        val eligible = isEligible(placement)
        val interstitial = ad
        if (!eligible) { onFinished(); return }
        if (interstitial == null) {
            AdPreloader.tryRetryMissingAds(activity)
            onFinished()
            return
        }

        interstitial.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "Interstitial dismissed")
                isShowing = false
                AdPreloader.tryRetryMissingAds(activity)
                if (placement == InterstitialPlacement.VOICE_RESULT) {
                    voicePendingAd = false
                    voiceCount = 0
                }
                onFinished()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.d(TAG, "Interstitial failed to show: code=${error.code}, msg=${error.message}")
                isShowing = false
                AdPreloader.tryRetryMissingAds(activity)
                onFinished()
            }

            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "Interstitial showed")
                isShowing = true
                recordShown()
            }
        }
        markShown(placement)
        isShowing = true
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
        if (isShowing) return true
        lastShownAt?.let { if (now - it < GLOBAL_GAP_MS) return true }
        return false
    }

    fun recordShown() {
        val now = SystemClock.elapsedRealtime()
        isShowing = true
        lastShownAt = now
    }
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
