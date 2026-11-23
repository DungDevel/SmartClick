package com.example.smartclick.app.ads

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.smartclick.BuildConfig
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import com.google.android.gms.ads.*
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import kotlinx.coroutines.delay

private const val TAG = "AdsDebug"

@Composable
fun NativeAdCard(
    unitId: String,
    isPremium: Boolean,
    isCasting: Boolean,
    lastPairedAt: Long
) {
    if (isPremium) {
        LaunchedEffect(Unit) { Log.d(TAG, "Native ($unitId) hidden: Premium") }
        return
    }
    if (isCasting) {
        LaunchedEffect(Unit) { Log.d(TAG, "Native ($unitId) hidden: Casting active") }
        return
    }

    var clockTrigger by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lastPairedAt) {
        val diff = System.currentTimeMillis() - lastPairedAt
        if (diff >= 0 && diff < 60_000L) {
            delay(60_000L - diff)
            clockTrigger = System.currentTimeMillis()
        }
    }

    val skipLimits = AppOpenAdManager.debugSkipLimits
    val shouldSuppress = remember(lastPairedAt, clockTrigger, skipLimits) {
        if (BuildConfig.DEBUG && skipLimits) false
        else AdGuard.shouldSuppress(lastPairedAt)
    }

    if (shouldSuppress) {
        LaunchedEffect(Unit) { Log.d(TAG, "Native ($unitId) hidden: AdGuard grace period") }
        return
    }

    val context = LocalContext.current
    var nativeAd by remember { mutableStateOf<NativeAd?>(null) }
    var loadFailed by remember { mutableStateOf(false) }

    DisposableEffect(unitId) {
        val cached = AdPreloader.getCachedNativeAd(unitId)
        if (cached != null) {
            Log.d(TAG, "Native ($unitId) loaded from cache (Card)")
            nativeAd = cached
            loadFailed = false
        } else {
            Log.d(TAG, "Native ($unitId) load started (Card)")
            val startTime = SystemClock.elapsedRealtime()
            val appContext = context.applicationContext
            val runLoad = {
                val adLoader = AdLoader.Builder(appContext, unitId)
                    .forNativeAd { ad ->
                        val duration = SystemClock.elapsedRealtime() - startTime
                        Log.d(TAG, "Native ($unitId) loaded in ${duration}ms (Card)")
                        nativeAd?.let { AdPreloader.returnNativeAdToCache(unitId, it) }
                        nativeAd = ad
                        loadFailed = false
                    }
                    .withAdListener(object : AdListener() {
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            val duration = SystemClock.elapsedRealtime() - startTime
                            Log.d(TAG, "Native ($unitId) failed to load after ${duration}ms: code=${error.code}, msg=${error.message} (Card)")
                            loadFailed = true
                        }
                    })
                    .build()
                adLoader.loadAd(AdRequest.Builder().build())
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                runLoad()
            } else {
                Handler(Looper.getMainLooper()).post(runLoad)
            }
        }

        onDispose {
            nativeAd?.let { ad ->
                AdPreloader.returnNativeAdToCache(unitId, ad)
            }
            nativeAd = null
        }
    }

    val currentAd = nativeAd
    if (currentAd == null) {
        LaunchedEffect(unitId, loadFailed) {
            if (loadFailed) {
                Log.d(TAG, "Native ($unitId) hidden: load failed")
            } else {
                Log.d(TAG, "Native ($unitId) hidden: ad not loaded (cache/load pending)")
            }
        }
        return
    }
    val colors = SmartClickThemeTokens.colors
    val adLabel = stringResource(R.string.ad_label)

    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surf)
            .border(1.dp, colors.bord, RoundedCornerShape(16.dp))
            .padding(12.dp),
        factory = { ctx ->
            val view = android.view.LayoutInflater.from(ctx).inflate(R.layout.native_ad_layout, null) as NativeAdView
            setupNativeAdView(view, currentAd, adLabel)
            view
        },
        update = { view ->
            setupNativeAdView(view, currentAd, adLabel)
        }
    )
}

private fun setupNativeAdView(view: NativeAdView, ad: NativeAd, labelText: String) {
    val mediaView = view.findViewById<MediaView>(R.id.ad_media)
    val headlineView = view.findViewById<android.widget.TextView>(R.id.ad_headline)
    val bodyView = view.findViewById<android.widget.TextView>(R.id.ad_body)
    val ctaView = view.findViewById<android.widget.Button>(R.id.ad_call_to_action)
    val advertiserView = view.findViewById<android.widget.TextView>(R.id.ad_notification_view)

    view.mediaView = mediaView
    view.headlineView = headlineView
    view.bodyView = bodyView
    view.callToActionView = ctaView
    view.advertiserView = advertiserView

    advertiserView?.text = labelText
    (headlineView as? android.widget.TextView)?.text = ad.headline
    bodyView?.text = ad.body

    if (ad.callToAction != null) {
        ctaView?.visibility = android.view.View.VISIBLE
        (ctaView as? android.widget.Button)?.text = ad.callToAction
    } else {
        ctaView?.visibility = android.view.View.GONE
    }

    view.setNativeAd(ad)
}
