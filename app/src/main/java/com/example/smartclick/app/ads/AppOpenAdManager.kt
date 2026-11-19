package com.example.smartclick.app.ads

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import android.text.format.DateFormat
import com.example.smartclick.BuildConfig
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import com.google.android.gms.ads.*
import com.google.android.gms.ads.appopen.AppOpenAd
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.Calendar

object AppOpenAdManager {
    private val AD_UNIT_ID = AdUnitIds.APP_OPEN
    private val MIN_BACKGROUND_MS = if (BuildConfig.DEBUG) 10 * 1000L else 30 * 60 * 1000L

    private var appOpenAd: AppOpenAd? = null
    private var isLoading = false
    private var isShowing = false
    private var loadTime = 0L

    private var cachedIsPremium: Boolean = true
    private var cachedLastPairedAt: Long = 0L
    private var cachedLastAppOpenDate: String = ""

    private var backgroundTimestamp = 0L
    private var activityCount = 0
    private var currentActivity: Activity? = null

    var isInOnboardingOrPairing: Boolean = true

    fun init(
        application: Application,
        subscriptionRepository: ISubscriptionRepository,
        settingsRepository: ISettingsRepository
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            launch {
                subscriptionRepository.isPremium.collect { premium ->
                    cachedIsPremium = premium
                }
            }
            launch {
                settingsRepository.settings.collect { settings ->
                    cachedLastPairedAt = settings.lastPairedAt
                    cachedLastAppOpenDate = settings.lastAppOpenDate
                }
            }
        }

        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {
                if (isAdActivity(activity)) return
                activityCount++
                if (activityCount == 1) {
                    val bgDuration = SystemClock.elapsedRealtime() - backgroundTimestamp
                    if (backgroundTimestamp > 0 && bgDuration >= MIN_BACKGROUND_MS) {
                        currentActivity?.let { act ->
                            if (!isInOnboardingOrPairing) {
                                showIfEligible(act)
                            }
                        }
                    }
                    backgroundTimestamp = 0L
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
                    backgroundTimestamp = SystemClock.elapsedRealtime()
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
        loadTime = System.currentTimeMillis()
    }

    fun load(context: android.content.Context) {
        if (isLoading || isAdAvailable()) return
        isLoading = true
        val request = AdRequest.Builder().build()
        AppOpenAd.load(
            context.applicationContext,
            AD_UNIT_ID,
            request,
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    appOpenAd = ad
                    isLoading = false
                    loadTime = System.currentTimeMillis()
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    appOpenAd = null
                    isLoading = false
                }
            }
        )
    }

    private fun isAdAvailable(): Boolean {
        return appOpenAd != null && (System.currentTimeMillis() - loadTime < 4 * 3600 * 1000L)
    }

    fun showIfEligible(activity: Activity, onFinished: () -> Unit = {}) {
        if (cachedIsPremium) { onFinished(); return }
        if (isShowing) { onFinished(); return }
        if (AdGuard.shouldSuppress(cachedLastPairedAt)) { onFinished(); return }
        if (InterstitialAdManager.isRecentlyShownOrShowing()) { onFinished(); return }

        val ad = appOpenAd
        if (ad == null) {
            load(activity)
            onFinished()
            return
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isShowing = false
                appOpenAd = null
                load(activity)
                onFinished()
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                isShowing = false
                appOpenAd = null
                load(activity)
                onFinished()
            }
            override fun onAdShowedFullScreenContent() {
                isShowing = true
                InterstitialAdManager.recordShown()
            }
        }
        isShowing = true
        ad.show(activity)
    }

    suspend fun showOnSplashIfEligible(
        activity: Activity,
        settingsRepository: ISettingsRepository,
        subscriptionRepository: ISubscriptionRepository,
        maxWaitMs: Long = 2500L,
        onFinished: () -> Unit
    ) {
        val startTime = System.currentTimeMillis()

        val premium = withTimeoutOrNull(1000L) { subscriptionRepository.isPremium.first() } ?: true
        val settings = withTimeoutOrNull(1000L) { settingsRepository.settings.first() }
        val lastPaired = settings?.lastPairedAt ?: 0L
        val lastAppOpenDate = settings?.lastAppOpenDate ?: ""

        val todayStr = DateFormat.format("yyyyMMdd", Calendar.getInstance()).toString()

        if (premium) { onFinished(); return }
        if (AdGuard.shouldSuppress(lastPaired)) { onFinished(); return }
        if (InterstitialAdManager.isRecentlyShownOrShowing()) { onFinished(); return }
        if (lastAppOpenDate == todayStr) { onFinished(); return }

        while (!isAdAvailable() && System.currentTimeMillis() - startTime < maxWaitMs) {
            delay(100)
        }

        val ad = appOpenAd
        if (ad == null || !isAdAvailable()) {
            onFinished()
            return
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isShowing = false
                appOpenAd = null
                load(activity)
                onFinished()
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                isShowing = false
                appOpenAd = null
                load(activity)
                onFinished()
            }
            override fun onAdShowedFullScreenContent() {
                isShowing = true
                InterstitialAdManager.recordShown()
                CoroutineScope(Dispatchers.IO).launch {
                    settingsRepository.setLastAppOpenDate(todayStr)
                }
            }
        }
        isShowing = true
        ad.show(activity)
    }
}
