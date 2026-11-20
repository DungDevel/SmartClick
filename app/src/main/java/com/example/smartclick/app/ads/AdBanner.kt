package com.example.smartclick.app.ads

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

private const val TAG = "AdsDebug"

@Composable
fun AdBanner(
    modifier: Modifier = Modifier,
    unitId: String = AdUnitIds.BANNER
) {
    val context = LocalContext.current
    val adView = remember(unitId) {
        AdView(context).apply {
            setAdSize(AdSize.BANNER)
            adUnitId = unitId
            val startTime = SystemClock.elapsedRealtime()
            Log.d(TAG, "Banner ($unitId) load started")
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    val duration = SystemClock.elapsedRealtime() - startTime
                    Log.d(TAG, "Banner ($unitId) loaded in ${duration}ms")
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    val duration = SystemClock.elapsedRealtime() - startTime
                    Log.d(TAG, "Banner ($unitId) failed to load after ${duration}ms: code=${error.code}, msg=${error.message}")
                }
            }
            loadAd(AdRequest.Builder().build())
        }
    }
    DisposableEffect(adView) {
        onDispose { adView.destroy() }
    }
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.clip(RoundedCornerShape(10.dp)),
            factory = { adView }
        )
    }
}
