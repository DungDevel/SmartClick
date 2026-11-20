package com.example.smartclick.app.ads

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import com.google.android.gms.ads.*
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.ConcurrentHashMap

data class CachedNativeAd(
    val ad: NativeAd,
    val loadedAt: Long = System.currentTimeMillis()
) {
    val isExpired: Boolean
        get() = System.currentTimeMillis() - loadedAt > 60 * 60 * 1000L // 1 hour TTL
}

@OptIn(ExperimentalCoroutinesApi::class)
object AdPreloader {
    private const val TAG = "AdsDebug"
    const val APP_PRELOAD_MAX_WAIT_MS = 3000L
    private const val NATIVE_APPS_MAX = 3
    private const val NATIVE_CAST_MAX = 1

    private val nativeCache = ConcurrentHashMap<String, MutableList<CachedNativeAd>>()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    var isPreloadFinished = false
        private set

    fun getCachedNativeAd(unitId: String): NativeAd? {
        val list = nativeCache[unitId] ?: return null
        synchronized(list) {
            while (list.isNotEmpty()) {
                val cached = list.removeAt(0)
                if (!cached.isExpired) {
                    return cached.ad
                } else {
                    try {
                        cached.ad.destroy()
                    } catch (_: Exception) {}
                }
            }
        }
        return null
    }

    fun returnNativeAdToCache(unitId: String, ad: NativeAd) {
        val max = if (unitId == AdUnitIds.NATIVE_APPS) NATIVE_APPS_MAX else NATIVE_CAST_MAX
        val list = nativeCache.getOrPut(unitId) { mutableListOf() }
        synchronized(list) {
            if (list.size < max) {
                list.add(CachedNativeAd(ad))
            } else {
                try {
                    ad.destroy()
                } catch (_: Exception) {}
            }
        }
    }

    fun preload(context: Context, subscriptionRepository: ISubscriptionRepository, onFinished: () -> Unit = {}) {
        scope.launch {
            val startTime = SystemClock.elapsedRealtime()
            val isPremium = withTimeoutOrNull(1000L) {
                subscriptionRepository.isPremium.first()
            } ?: false

            if (isPremium) {
                Log.d(TAG, "Preload skipped: User is Premium")
                isPreloadFinished = true
                withContext(Dispatchers.Main) { onFinished() }
                return@launch
            }

            val appContext = context.applicationContext
            val jobs = listOf(
                async { preloadAppOpen(appContext) },
                async { preloadInterstitial(appContext) },
                async { preloadNativeBatch(appContext, AdUnitIds.NATIVE_APPS, NATIVE_APPS_MAX) },
                async { preloadNativeBatch(appContext, AdUnitIds.NATIVE_CAST, NATIVE_CAST_MAX) }
            )

            withTimeoutOrNull(APP_PRELOAD_MAX_WAIT_MS) {
                jobs.awaitAll()
            }
            isPreloadFinished = true
            val duration = SystemClock.elapsedRealtime() - startTime
            Log.d(TAG, "All ads preloaded in ${duration}ms")
            withContext(Dispatchers.Main) { onFinished() }
        }
    }

    private suspend fun preloadAppOpen(context: Context) {
        if (AppOpenAdManager.hasAd()) return
        val startTime = SystemClock.elapsedRealtime()
        Log.d(TAG, "AppOpen load started (AdPreloader)")
        val appContext = context.applicationContext
        suspendCancellableCoroutine { continuation ->
            val handler = Handler(Looper.getMainLooper())
            var timeoutRunnable: Runnable? = null
            val runnable = Runnable {
                val request = AdRequest.Builder().build()
                AppOpenAd.load(
                    appContext,
                    AdUnitIds.APP_OPEN,
                    request,
                    object : AppOpenAd.AppOpenAdLoadCallback() {
                        override fun onAdLoaded(ad: AppOpenAd) {
                            timeoutRunnable?.let { handler.removeCallbacks(it) }
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "AppOpen loaded in ${duration}ms")
                            AppOpenAdManager.setPreloadedAd(ad)
                            if (continuation.isActive) continuation.resume(Unit) {}
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            timeoutRunnable?.let { handler.removeCallbacks(it) }
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "AppOpen failed to load after ${duration}ms: code=${error.code}, msg=${error.message}")
                            if (continuation.isActive) continuation.resume(Unit) {}
                        }
                    }
                )
            }
            timeoutRunnable = Runnable {
                if (continuation.isActive) {
                    handler.removeCallbacks(runnable)
                    Log.w(TAG, "AppOpen load timeout (5s)")
                    continuation.resumeWith(Result.success(Unit))
                }
            }
            handler.postDelayed(timeoutRunnable!!, 5000L)
            continuation.invokeOnCancellation {
                handler.removeCallbacks(runnable)
                timeoutRunnable?.let { handler.removeCallbacks(it) }
            }
            val posted = handler.post(runnable)
            if (!posted && continuation.isActive) {
                timeoutRunnable?.let { handler.removeCallbacks(it) }
                continuation.resumeWith(Result.success(Unit))
            }
        }
    }

    private suspend fun preloadInterstitial(context: Context) {
        if (InterstitialAdManager.hasAd()) return
        val startTime = SystemClock.elapsedRealtime()
        Log.d(TAG, "Interstitial load started (AdPreloader)")
        val appContext = context.applicationContext
        suspendCancellableCoroutine { continuation ->
            val handler = Handler(Looper.getMainLooper())
            var timeoutRunnable: Runnable? = null
            val runnable = Runnable {
                InterstitialAd.load(
                    appContext,
                    AdUnitIds.INTERSTITIAL,
                    AdRequest.Builder().build(),
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(loaded: InterstitialAd) {
                            timeoutRunnable?.let { handler.removeCallbacks(it) }
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "Interstitial loaded in ${duration}ms")
                            InterstitialAdManager.setPreloadedAd(loaded)
                            if (continuation.isActive) continuation.resume(Unit) {}
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            timeoutRunnable?.let { handler.removeCallbacks(it) }
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "Interstitial failed to load after ${duration}ms: code=${error.code}, msg=${error.message}")
                            if (continuation.isActive) continuation.resume(Unit) {}
                        }
                    }
                )
            }
            timeoutRunnable = Runnable {
                if (continuation.isActive) {
                    handler.removeCallbacks(runnable)
                    Log.w(TAG, "Interstitial load timeout (5s)")
                    continuation.resumeWith(Result.success(Unit))
                }
            }
            handler.postDelayed(timeoutRunnable!!, 5000L)
            continuation.invokeOnCancellation {
                handler.removeCallbacks(runnable)
                timeoutRunnable?.let { handler.removeCallbacks(it) }
            }
            val posted = handler.post(runnable)
            if (!posted && continuation.isActive) {
                timeoutRunnable?.let { handler.removeCallbacks(it) }
                continuation.resumeWith(Result.success(Unit))
            }
        }
    }

    private suspend fun preloadNativeBatch(context: Context, unitId: String, targetCount: Int) {
        val list = nativeCache.getOrPut(unitId) { mutableListOf() }
        val needed = targetCount - list.size
        if (needed <= 0) return

        val jobs = (0 until needed).map {
            scope.async {
                loadSingleNative(context, unitId)
            }
        }
        jobs.awaitAll()
    }

    private suspend fun loadSingleNative(context: Context, unitId: String) {
        val startTime = SystemClock.elapsedRealtime()
        Log.d(TAG, "Native ($unitId) load started (AdPreloader)")
        val appContext = context.applicationContext
        suspendCancellableCoroutine { continuation ->
            val handler = Handler(Looper.getMainLooper())
            var timeoutRunnable: Runnable? = null
            val runnable = Runnable {
                val adLoader = AdLoader.Builder(appContext, unitId)
                    .forNativeAd { ad ->
                        timeoutRunnable?.let { handler.removeCallbacks(it) }
                        val duration = SystemClock.elapsedRealtime() - startTime
                        Log.d(TAG, "Native ($unitId) loaded in ${duration}ms")
                        returnNativeAdToCache(unitId, ad)
                        if (continuation.isActive) continuation.resume(Unit) {}
                    }
                    .withAdListener(object : AdListener() {
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            timeoutRunnable?.let { handler.removeCallbacks(it) }
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "Native ($unitId) failed to load after ${duration}ms: code=${error.code}, msg=${error.message}")
                            if (continuation.isActive) continuation.resume(Unit) {}
                        }
                    })
                    .build()
                adLoader.loadAd(AdRequest.Builder().build())
            }
            timeoutRunnable = Runnable {
                if (continuation.isActive) {
                    handler.removeCallbacks(runnable)
                    Log.w(TAG, "Native ($unitId) load timeout (5s)")
                    continuation.resumeWith(Result.success(Unit))
                }
            }
            handler.postDelayed(timeoutRunnable!!, 5000L)
            continuation.invokeOnCancellation {
                handler.removeCallbacks(runnable)
                timeoutRunnable?.let { handler.removeCallbacks(it) }
            }
            val posted = handler.post(runnable)
            if (!posted && continuation.isActive) {
                timeoutRunnable?.let { handler.removeCallbacks(it) }
                continuation.resumeWith(Result.success(Unit))
            }
        }
    }
}
