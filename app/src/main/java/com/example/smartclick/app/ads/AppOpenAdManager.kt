package com.example.smartclick.app.ads

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.format.DateFormat
import android.util.Log
import com.example.smartclick.BuildConfig
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import com.google.android.gms.ads.*
import com.google.android.gms.ads.appopen.AppOpenAd
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
object AppOpenAdManager {
    private const val TAG = "AdsDebug"
    private val AD_UNIT_ID = AdUnitIds.APP_OPEN
    private val MIN_BACKGROUND_MS = if (BuildConfig.DEBUG) 10 * 1000L else 5 * 60 * 1000L

    private var appOpenAd: AppOpenAd? = null
    private var isLoading = false
    private var isShowing = false
    private var loadTime = 0L
    var lastError: LoadAdError? = null
        private set

    private var cachedIsPremium: Boolean = false
    private var cachedLastPairedAt: Long = 0L
    private var cachedLastExitAt: Long = 0L

    private var activityCount = 0
    private var currentActivity: Activity? = null

    var isInOnboardingOrPairing: Boolean = true
    var debugSkipLimits: Boolean = false

    fun resetDebugState() {
        debugSkipLimits = false
    }

    private val _isOverlayVisible = MutableStateFlow(false)
    val isOverlayVisible: StateFlow<Boolean> = _isOverlayVisible.asStateFlow()

    fun init(
        application: Application,
        subscriptionRepository: ISubscriptionRepository,
        settingsRepository: ISettingsRepository
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            launch {
                subscriptionRepository.isPremium.collect { premium ->
                    cachedIsPremium = premium
                    AdPreloader.setCachedPremium(premium)
                }
            }
            launch {
                settingsRepository.settings.collect { settings ->
                    cachedLastPairedAt = settings.lastPairedAt
                    cachedLastExitAt = settings.lastExitAt
                }
            }
        }

        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {
                if (isAdActivity(activity)) return
                activityCount++
                if (activityCount == 1) {
                    AdPreloader.tryRetryMissingAds(activity)
                    val exitTime = cachedLastExitAt
                    if (exitTime > 0L) {
                        val now = System.currentTimeMillis()
                        val bgDuration = now - exitTime
                        if (bgDuration < 0L) {
                            CoroutineScope(Dispatchers.IO).launch {
                                settingsRepository.setLastExitAt(0L)
                            }
                            cachedLastExitAt = 0L
                        } else if (bgDuration >= MIN_BACKGROUND_MS) {
                            // Warm resume (app already in memory)
                            CoroutineScope(Dispatchers.IO).launch {
                                settingsRepository.setLastExitAt(0L)
                            }
                            cachedLastExitAt = 0L
                            currentActivity?.let { act ->
                                if (!isInOnboardingOrPairing) {
                                    showReopenIfEligible(act)
                                }
                            }
                        }
                    }
                }
                currentActivity = activity
            }
            override fun onActivityResumed(activity: Activity) {
                if (!isAdActivity(activity)) {
                    currentActivity = activity
                }
            }
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {
                if (isAdActivity(activity)) return
                activityCount--
                if (activityCount == 0) {
                    val now = System.currentTimeMillis()
                    CoroutineScope(Dispatchers.IO).launch {
                        settingsRepository.setLastExitAt(now)
                    }
                    cachedLastExitAt = now
                }
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })

        load(application)
    }

    private fun isAdActivity(activity: Activity): Boolean {
        val name = activity.javaClass.name
        return name.contains("AdActivity") || name.contains("com.google.android.gms.ads")
    }

    fun hasAd(): Boolean = isAdAvailable()

    fun setPreloadedAd(ad: AppOpenAd) {
        appOpenAd = ad
        isLoading = false
        loadTime = System.currentTimeMillis()
        lastError = null
    }

    fun load(context: android.content.Context) {
        val appContext = context.applicationContext
        val runLoad = {
            if (!isLoading && !isAdAvailable()) {
                isLoading = true
                Log.d(TAG, "AppOpen load started (Manager)")
                val startTime = SystemClock.elapsedRealtime()
                val request = AdRequest.Builder().build()
                AppOpenAd.load(
                    appContext,
                    AD_UNIT_ID,
                    request,
                    object : AppOpenAd.AppOpenAdLoadCallback() {
                        override fun onAdLoaded(ad: AppOpenAd) {
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "AppOpen loaded in ${duration}ms (Manager)")
                            appOpenAd = ad
                            isLoading = false
                            loadTime = System.currentTimeMillis()
                            lastError = null
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "AppOpen failed to load after ${duration}ms: code=${error.code}, msg=${error.message} (Manager)")
                            appOpenAd = null
                            isLoading = false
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

    private fun isAdAvailable(): Boolean {
        return appOpenAd != null && (System.currentTimeMillis() - loadTime < 4 * 3600 * 1000L)
    }

    private fun showReopenIfEligible(activity: Activity) {
        if (cachedIsPremium) return
        if (isShowing) return
        if (AdGuard.shouldSuppress(cachedLastPairedAt)) return
        if (InterstitialAdManager.isRecentlyShownOrShowing()) return

        val ad = appOpenAd
        if (ad == null || !isAdAvailable()) {
            AdPreloader.tryRetryMissingAds(activity)
            return
        }

        _isOverlayVisible.value = true

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "AppOpen dismissed")
                isShowing = false
                appOpenAd = null
                _isOverlayVisible.value = false
                AdPreloader.tryRetryMissingAds(activity)
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.d(TAG, "AppOpen failed to show: code=${error.code}, msg=${error.message}")
                isShowing = false
                appOpenAd = null
                _isOverlayVisible.value = false
                AdPreloader.tryRetryMissingAds(activity)
            }
            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "AppOpen showed")
                isShowing = true
                InterstitialAdManager.recordShown()
                _isOverlayVisible.value = false
            }
        }
        isShowing = true
        Log.d(TAG, "AppOpen show started")
        ad.show(activity)
    }

    suspend fun tryShowColdStartReopen(
        activity: Activity,
        settingsRepository: ISettingsRepository,
        subscriptionRepository: ISubscriptionRepository,
        onOutcome: (String) -> Unit = {}
    ): Boolean {
        val premium = withTimeoutOrNull(1000L) { subscriptionRepository.isPremium.first() } ?: cachedIsPremium
        if (premium) {
            Log.d(TAG, "App Open (Cold Start) blocked: Premium")
            onOutcome("BỊ CHẶN: Premium")
            return false
        }
        if (!debugSkipLimits || !BuildConfig.DEBUG) {
            if (AdGuard.shouldSuppress(cachedLastPairedAt)) {
                Log.d(TAG, "App Open (Cold Start) blocked: AdGuard")
                onOutcome("BỊ CHẶN: AdGuard")
                return false
            }
            if (InterstitialAdManager.isRecentlyShownOrShowing()) {
                Log.d(TAG, "App Open (Cold Start) blocked: Khoảng cách chung 60s")
                onOutcome("BỊ CHẶN: Khoảng cách chung 60s")
                return false
            }
        }

        val settings = withTimeoutOrNull(1000L) { settingsRepository.settings.first() }
        val exitTime = settings?.lastExitAt ?: cachedLastExitAt
        if (exitTime <= 0L) {
            Log.d(TAG, "App Open (Cold Start) blocked: chưa có lastExitAt")
            onOutcome("BỊ CHẶN: chưa có lastExitAt")
            return false
        }

        val now = System.currentTimeMillis()
        val bgDuration = now - exitTime
        val requiredSec = MIN_BACKGROUND_MS / 1000
        val currentSec = bgDuration / 1000

        if (bgDuration < 0L || (!debugSkipLimits && bgDuration < MIN_BACKGROUND_MS)) {
            Log.d(TAG, "App Open (Cold Start) blocked: chưa đủ thời gian (${currentSec}s/${requiredSec}s)")
            onOutcome("BỊ CHẶN: chưa đủ thời gian (${currentSec}s/${requiredSec}s)")
            return false
        }

        val startTime = System.currentTimeMillis()
        while (!isAdAvailable() && System.currentTimeMillis() - startTime < AdPreloader.APP_PRELOAD_MAX_WAIT_MS) {
            delay(100)
        }

        val ad = appOpenAd
        if (ad == null || !isAdAvailable()) {
            Log.d(TAG, "App Open (Cold Start) blocked: ad chưa tải")
            onOutcome("KHÔNG CÓ AD (chưa tải)")
            AdPreloader.tryRetryMissingAds(activity)
            return false
        }

        // Final decision reached & ad ready: clear lastExitAt now before showing
        settingsRepository.setLastExitAt(0L)
        cachedLastExitAt = 0L

        return suspendCancellableCoroutine { continuation ->
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    Log.d(TAG, "AppOpen dismissed")
                    isShowing = false
                    appOpenAd = null
                    AdPreloader.tryRetryMissingAds(activity)
                    if (continuation.isActive) continuation.resume(true) {}
                }
                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    Log.d(TAG, "AppOpen failed to show: code=${error.code}, msg=${error.message}")
                    isShowing = false
                    appOpenAd = null
                    AdPreloader.tryRetryMissingAds(activity)
                    if (continuation.isActive) continuation.resume(false) {}
                }
                override fun onAdShowedFullScreenContent() {
                    Log.d(TAG, "AppOpen showed")
                    isShowing = true
                    InterstitialAdManager.recordShown()
                    onOutcome("ĐÃ HIỆN")
                }
            }
            isShowing = true
            Log.d(TAG, "App Open show started")
            ad.show(activity)
        }
    }

    suspend fun showOnScanningIfEligible(
        activity: Activity,
        settingsRepository: ISettingsRepository,
        subscriptionRepository: ISubscriptionRepository,
        onOutcome: (String) -> Unit = {}
    ): Boolean {
        val premium = withTimeoutOrNull(1000L) { subscriptionRepository.isPremium.first() } ?: false
        val settings = withTimeoutOrNull(1000L) { settingsRepository.settings.first() }
        val lastPaired = settings?.lastPairedAt ?: 0L
        val lastScanningDate = settings?.lastScanningAppOpenDate ?: ""

        val todayStr = DateFormat.format("yyyyMMdd", Calendar.getInstance()).toString()

        if (premium) {
            Log.d(TAG, "App Open (Scanning) blocked: Premium")
            onOutcome("BỊ CHẶN: Premium")
            return false
        }
        if (!debugSkipLimits || !BuildConfig.DEBUG) {
            if (AdGuard.shouldSuppress(lastPaired)) {
                Log.d(TAG, "App Open (Scanning) blocked: AdGuard")
                onOutcome("BỊ CHẶN: AdGuard")
                return false
            }
            if (InterstitialAdManager.isRecentlyShownOrShowing()) {
                Log.d(TAG, "App Open (Scanning) blocked: Khoảng cách chung 60s")
                onOutcome("BỊ CHẶN: Khoảng cách chung 60s")
                return false
            }
            if (lastScanningDate == todayStr) {
                Log.d(TAG, "App Open (Scanning) blocked: Đã hiện hôm nay")
                onOutcome("BỊ CHẶN: Đã hiện hôm nay")
                return false
            }
        }

        val ad = appOpenAd
        if (ad == null || !isAdAvailable()) {
            Log.d(TAG, "App Open (Scanning) blocked: ad chưa tải")
            onOutcome("KHÔNG CÓ AD (chưa tải)")
            AdPreloader.tryRetryMissingAds(activity)
            return false
        }

        return suspendCancellableCoroutine { continuation ->
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    Log.d(TAG, "AppOpen dismissed")
                    isShowing = false
                    appOpenAd = null
                    AdPreloader.tryRetryMissingAds(activity)
                    if (continuation.isActive) continuation.resume(true) {}
                }
                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    Log.d(TAG, "AppOpen failed to show: code=${error.code}, msg=${error.message}")
                    isShowing = false
                    appOpenAd = null
                    AdPreloader.tryRetryMissingAds(activity)
                    if (continuation.isActive) continuation.resume(false) {}
                }
                override fun onAdShowedFullScreenContent() {
                    Log.d(TAG, "AppOpen showed")
                    isShowing = true
                    InterstitialAdManager.recordShown()
                    onOutcome("ĐÃ HIỆN")
                    CoroutineScope(Dispatchers.IO).launch {
                        settingsRepository.setLastScanningAppOpenDate(todayStr)
                    }
                }
            }
            isShowing = true
            Log.d(TAG, "App Open show started")
            ad.show(activity)
        }
    }
}
