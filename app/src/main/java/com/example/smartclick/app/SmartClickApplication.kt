package com.example.smartclick.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.os.Handler
import android.os.Looper
import com.example.smartclick.app.ads.InterstitialAdManager

@HiltAndroidApp
class SmartClickApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(this@SmartClickApplication) {
                Handler(Looper.getMainLooper()).post {
                    InterstitialAdManager.load(this@SmartClickApplication)
                }
            }
        }
    }
}
