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

    private var cachedIsPremium: Boolean = true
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
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "AppOpen failed to load after ${duration}ms: code=${error.code}, msg=${error.message} (Manager)")
                            appOpenAd = null
                            isLoading = false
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
        subscriptionRepository: ISubscriptionRepository
    ): Boolean {
        val premium = withTimeoutOrNull(1000L) { subscriptionRepository.isPremium.first() } ?: cachedIsPremium
        if (premium) return false
        if (!debugSkipLimits || !BuildConfig.DEBUG) {
            if (AdGuard.shouldSuppress(cachedLastPairedAt)) return false
            if (InterstitialAdManager.isRecentlyShownOrShowing()) return false
        }

        val settings = withTimeoutOrNull(1000L) { settingsRepository.settings.first() }
        val exitTime = settings?.lastExitAt ?: cachedLastExitAt
        if (!debugSkipLimits || !BuildConfig.DEBUG) {
            if (exitTime <= 0L) return false
            val now = System.currentTimeMillis()
            val bgDuration = now - exitTime
            if (bgDuration < 0L || bgDuration < MIN_BACKGROUND_MS) return false
        }

        // Final decision reached: clear lastExitAt now before waiting/showing
        settingsRepository.setLastExitAt(0L)
        cachedLastExitAt = 0L

        val startTime = System.currentTimeMillis()
        while (!isAdAvailable() && System.currentTimeMillis() - startTime < AdPreloader.APP_PRELOAD_MAX_WAIT_MS) {
            delay(100)
        }

        val ad = appOpenAd
        if (ad == null || !isAdAvailable()) {
            AdPreloader.tryRetryMissingAds(activity)
            return false
        }

        return suspendCancellableCoroutine { continuation ->
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    isShowing = false
                    appOpenAd = null
                    AdPreloader.tryRetryMissingAds(activity)
                    if (continuation.isActive) continuation.resume(true) {}
                }
                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    isShowing = false
                    appOpenAd = null
                    AdPreloader.tryRetryMissingAds(activity)
                    if (continuation.isActive) continuation.resume(false) {}
                }
                override fun onAdShowedFullScreenContent() {
                    isShowing = true
                    InterstitialAdManager.recordShown()
                }
            }
            isShowing = true
            ad.show(activity)
        }
    }

    suspend fun showOnScanningIfEligible(
        activity: Activity,
        settingsRepository: ISettingsRepository,
        subscriptionRepository: ISubscriptionRepository
    ): Boolean {
        val premium = withTimeoutOrNull(1000L) { subscriptionRepository.isPremium.first() } ?: false
        val settings = withTimeoutOrNull(1000L) { settingsRepository.settings.first() }
        val lastPaired = settings?.lastPairedAt ?: 0L
        val lastScanningDate = settings?.lastScanningAppOpenDate ?: ""

        val todayStr = DateFormat.format("yyyyMMdd", Calendar.getInstance()).toString()

        if (premium) return false
        if (!debugSkipLimits || !BuildConfig.DEBUG) {
            if (AdGuard.shouldSuppress(lastPaired)) return false
            if (InterstitialAdManager.isRecentlyShownOrShowing()) return false
            if (lastScanningDate == todayStr) return false
        }

        val ad = appOpenAd
        if (ad == null || !isAdAvailable()) {
            AdPreloader.tryRetryMissingAds(activity)
            return false
        }

        return suspendCancellableCoroutine { continuation ->
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    isShowing = false
                    appOpenAd = null
                    AdPreloader.tryRetryMissingAds(activity)
                    if (continuation.isActive) continuation.resume(true) {}
                }
                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    isShowing = false
                    appOpenAd = null
                    AdPreloader.tryRetryMissingAds(activity)
                    if (continuation.isActive) continuation.resume(false) {}
                }
                override fun onAdShowedFullScreenContent() {
                    isShowing = true
                    InterstitialAdManager.recordShown()
                    CoroutineScope(Dispatchers.IO).launch {
                        settingsRepository.setLastScanningAppOpenDate(todayStr)
                    }
                }
            }
            isShowing = true
            ad.show(activity)
        }
    }
}
