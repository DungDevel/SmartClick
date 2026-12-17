package com.example.smartclick.app.ads

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.smartclick.BuildConfig
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickColors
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
    lastPairedAt: Long,
    isCompact: Boolean = false,
    bottomSpacing: Dp = 0.dp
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

    val cardModifier = Modifier
        .fillMaxWidth()
        .let { if (bottomSpacing > 0.dp) it.padding(bottom = bottomSpacing) else it }
        .clip(RoundedCornerShape(18.dp))
        .background(colors.surf)
        .border(1.dp, colors.bord, RoundedCornerShape(18.dp))
        .padding(if (isCompact) 8.dp else 10.dp)

    AndroidView(
        modifier = cardModifier,
        factory = { ctx ->
            val layoutRes = if (isCompact) R.layout.native_ad_compact_layout else R.layout.native_ad_layout
            val view = android.view.LayoutInflater.from(ctx).inflate(layoutRes, null) as NativeAdView
            view.layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setupNativeAdView(view, currentAd, adLabel, colors, isCompact)
            view
        },
        update = { view ->
            setupNativeAdView(view, currentAd, adLabel, colors, isCompact)
        }
    )
}

private fun setupNativeAdView(
    view: NativeAdView,
    ad: NativeAd,
    labelText: String,
    colors: SmartClickColors,
    isCompact: Boolean
) {
    val mediaView = view.findViewById<MediaView>(R.id.ad_media)
    val mediaContainer = view.findViewById<android.view.View>(R.id.ad_media_container)
    val headlineView = view.findViewById<android.widget.TextView>(R.id.ad_headline)
    val bodyView = view.findViewById<android.widget.TextView>(R.id.ad_body)
    val ctaView = view.findViewById<android.widget.Button>(R.id.ad_call_to_action)
    val advertiserView = view.findViewById<android.widget.TextView>(R.id.ad_notification_view)
    val iconView = view.findViewById<android.widget.ImageView>(R.id.ad_app_icon)

    view.mediaView = mediaView
    view.headlineView = headlineView
    view.bodyView = bodyView
    view.callToActionView = ctaView
    // advertiserView is NOT registered as view.advertiserView so it acts as a static ad label
    view.iconView = iconView

    // Media container sizing & clipping (12dp rounded corners)
    if (!isCompact) {
        val sizePx = (120f * view.resources.displayMetrics.density).toInt()
        mediaContainer?.let { container ->
            val lp = container.layoutParams as? android.widget.LinearLayout.LayoutParams
            if (lp != null) {
                lp.width = sizePx
                lp.height = sizePx
                lp.marginEnd = (12f * view.resources.displayMetrics.density).toInt()
                container.layoutParams = lp
            }
        }
    } else {
        mediaContainer?.let { container ->
            val lp = container.layoutParams as? android.widget.LinearLayout.LayoutParams
            if (lp != null) {
                lp.marginEnd = (8f * view.resources.displayMetrics.density).toInt()
                container.layoutParams = lp
            }
        }
    }

    val mediaBg = android.graphics.drawable.GradientDrawable().apply {
        shape = android.graphics.drawable.GradientDrawable.RECTANGLE
        cornerRadius = 12f * view.resources.displayMetrics.density
        setColor(colors.surfEl.toArgb())
    }
    mediaContainer?.background = mediaBg
    mediaContainer?.clipToOutline = true

    // Ad label pill styling (always visible, using theme tokens)
    advertiserView?.visibility = android.view.View.VISIBLE
    advertiserView?.text = labelText
    val pillDrawable = android.graphics.drawable.GradientDrawable().apply {
        shape = android.graphics.drawable.GradientDrawable.RECTANGLE
        cornerRadius = 50f * view.resources.displayMetrics.density
        setColor(colors.adPillBg.toArgb())
    }
    advertiserView?.background = pillDrawable
    advertiserView?.setTextColor(colors.adPillText.toArgb())
    advertiserView?.let { adv ->
        val lp = adv.layoutParams as? android.widget.LinearLayout.LayoutParams
        if (lp != null) {
            lp.bottomMargin = ((if (isCompact) 2 else 4) * view.resources.displayMetrics.density).toInt()
            adv.layoutParams = lp
        }
    }

    // Headline styling
    headlineView?.text = ad.headline
    headlineView?.setTextColor(colors.tx1.toArgb())
    val headlineContainer = headlineView?.parent as? android.widget.LinearLayout
    headlineContainer?.let { hc ->
        val lp = hc.layoutParams as? android.widget.LinearLayout.LayoutParams
        if (lp != null) {
            lp.bottomMargin = ((if (isCompact) 1 else 3) * view.resources.displayMetrics.density).toInt()
            hc.layoutParams = lp
        }
    }

    // Icon handling
    if (ad.icon != null && ad.icon?.drawable != null) {
        iconView?.setImageDrawable(ad.icon?.drawable)
        iconView?.visibility = android.view.View.VISIBLE
    } else {
        iconView?.visibility = android.view.View.GONE
    }

    // Body styling & visibility
    if (isCompact) {
        bodyView?.visibility = android.view.View.GONE
    } else if (bodyView != null && !ad.body.isNullOrEmpty()) {
        bodyView.text = ad.body
        bodyView.setTextColor(colors.tx2.toArgb())
        bodyView.visibility = android.view.View.VISIBLE
    } else {
        bodyView?.visibility = android.view.View.GONE
    }

    // CTA Button styling & visibility
    if (!ad.callToAction.isNullOrEmpty() && ctaView != null) {
        ctaView.visibility = android.view.View.VISIBLE
        ctaView.text = ad.callToAction
        val ctaDrawable = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = (if (isCompact) 14f else 18f) * view.resources.displayMetrics.density
            setColor(colors.acc.toArgb())
        }
        ctaView.background = ctaDrawable
        ctaView.setTextColor(android.graphics.Color.WHITE)
        val ctaLp = ctaView.layoutParams as? android.widget.LinearLayout.LayoutParams
        if (!isCompact && ctaLp != null) {
            ctaLp.height = (36f * view.resources.displayMetrics.density).toInt()
            ctaView.layoutParams = ctaLp
        }
        if (!isCompact) {
            ctaView.textSize = 13f
            ctaView.setPadding(
                (16f * view.resources.displayMetrics.density).toInt(),
                0,
                (16f * view.resources.displayMetrics.density).toInt(),
                0
            )
        }
    } else {
        ctaView?.visibility = android.view.View.GONE
    }

    view.setNativeAd(ad)
}
